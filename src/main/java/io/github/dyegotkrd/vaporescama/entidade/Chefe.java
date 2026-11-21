package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.ConfigServidor;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.Parte;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import io.github.dyegotkrd.vaporescama.combate.Regras;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * O que todo chefão tem (PLAN-0024; Arquitetura, invariante 8: saiu do Caldrax no chefão 2). Por cima de {@link Monstro}:
 * IA sem Goal de ataque, persistência, vida recontada com o grupo só para cima, teto de dano, alvo por dano recente,
 * barra de vida só a até {@code barra_distancia}, covil (volta e cura), as respostas "longe" e "fora do covil", a
 * detecção de alvo no alto e entocado, tombo com imunidade e drop por jogador só para quem contribuiu. Os números
 * comuns vêm da declaração {@code DadosMonstro.CHEFE}.
 *
 * <p>A subclasse diz que ataque responde a alvo no alto e entocado ({@link #ataqueAlvoNoAlto}, {@link #ataqueAlvoEntocado}),
 * chama {@link #respostaPara} no começo do seu {@code ocioso}, e entrega o que é dela na primeira morte
 * ({@link #entregarPrimeiraMorte}).
 */
public abstract class Chefe extends Monstro {
    /**
     * Teto da vida máxima do jogo, erguido na carga do mod (o do jogo é 1024): a vida em grupo passa disso (resposta do
     * Dyego, 2026-11-19). Limite técnico, não balanceamento; o {@code accesstransformer.cfg} abre o campo.
     */
    public static final double VIDA_MAXIMA = 1_000_000;

    /** Sobe o teto do atributo até {@link #VIDA_MAXIMA}, sem baixar o de outro mod que já o subiu mais (AttributeFix e afins). */
    public static void subirTetoDeVida(net.minecraft.world.entity.ai.attributes.RangedAttribute vida) {
        vida.maxValue = Math.max(vida.maxValue, VIDA_MAXIMA);
    }

    private final Map<UUID, double[]> danoPor = new HashMap<>(); // jogador → {dano recente, tick}
    /** Dano que tirou vida de fato, por jogador, na luta inteira: decide quem contribuiu para o drop (PLAN-0014). */
    private final Map<UUID, Double> danoTotal = new HashMap<>();
    /** Tempo de jogo do primeiro golpe de jogador que tirou vida; −1: ninguém bateu. Depois dele a vida só sobe. */
    private long primeiroGolpe = -1;
    private long proximaContagem;
    /** Vida máxima / vida do JSON na última contagem; as partes escalam por ele. 0: nunca contou. */
    private double vidaFator;
    private int ticksLonge;
    private int ticksFora;
    /** Até quando o tombo não acumula (revisão do PLAN-0009: o martelo encadeava tombos). Tempo de jogo. */
    protected long imuneTomboAte;
    private double acumuloTombo;
    /** {@code tombo_longo} de quem derrubou neste tick (PLAN-0038): o tombo disparado agora dura essa fração a mais. */
    private double tomboLongo;
    private long tomboLongoEm = -1;
    /** {@code bala_marcada} (PLAN-0038): até quando os golpes de corpo a corpo somam {@link #marca} a mais ao tombo. */
    private double marca;
    private long marcaAte = -1;
    private BlockPos centro; // para onde volta quando o alvo foge; padrão: onde nasceu
    private BlockPos covil; // centro do covil (PLAN-0007); nulo: nascido por ovo ou comando, não volta
    /**
     * Barra de chefão: o servidor manda a quem está a até {@code barra_distancia} ({@link #atualizarBarra}); o cliente só
     * desenha com a opção barraDeVida ligada (GDD, D4).
     */
    private final ServerBossEvent barra;

    protected Chefe(EntityType<? extends Chefe> tipo, Level nivel) {
        super(tipo, nivel);
        setPersistenceRequired();
        barra = new ServerBossEvent(Component.translatable(tipo.getDescriptionId()), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
        barra.setPlayBossMusic(true); // o sinal que o cliente lê para tocar a música da luta (PLAN-0019, MusicaLuta)
    }

    /** O ataque que responde a alvo no alto (GDD, seção 4): mirado até ele por {@link #paraAlvoNoAlto}. */
    protected abstract String ataqueAlvoNoAlto();

    /** O ataque que responde a alvo entocado (no chão, sem caminho): a subclasse o faz abrir caminho ({@link #quebrarAFrente}). */
    protected abstract String ataqueAlvoEntocado();

    /** O ataque contra alvo no alto, ajustado até ele ({@code dy} acima do chefão). Padrão: como está no JSON. */
    protected RegistroAtaque paraAlvoNoAlto(RegistroAtaque a, double dy) {
        return a;
    }

    /** O que o chefão entrega na primeira morte a quem contribuiu ({@code vivo}: no servidor e vivo). Padrão: nada. */
    protected void entregarPrimeiraMorte(Player p, boolean vivo) {}

    /** Sem metas de mob: a IA do chefão é toda própria (alvo por dano, respostas obrigatórias). */
    @Override
    protected void registerGoals() {}

    @Override
    public boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distancia) {
        return false;
    }

    /** Valores padrão do jogo; vida e velocidade de verdade vêm do JSON no primeiro tick ({@link #aplicarDados}). */
    public static AttributeSupplier.Builder atributos() {
        return Mob.createMobAttributes();
    }

    // ------------------------------------------------------------------ vida em grupo

    /** A velocidade do JSON; a subclasse a reduz pelo que perdeu (a aranha, por perna quebrada). */
    protected double velocidade(DadosMonstro.Criatura d) {
        return d.velocidade();
    }

    @Override
    protected void aplicarDados(DadosMonstro.Criatura d) {
        if (partes.isEmpty()) {
            d.partes().forEach((nome, p) -> partes.put(nome, new Parte(nome, p.vida(), p.dureza(), p.exigeLamina(), p.estagios())));
            if (partesSalvas != null) {
                partes.forEach((nome, p) -> {
                    if (vidaFator > 0) {
                        p.escalar(vidaFator); // a vida salva é absoluta, sobre a máxima do fator salvo
                    }
                    if (partesSalvas.contains(nome)) {
                        p.restaurar(partesSalvas.getDouble(nome));
                        sincronizarEstagio(nome, p);
                    }
                });
            }
        }
        if (centro == null) {
            centro = blockPosition();
        }
        // Vida em grupo (PLAN-0014): reconta a cada vida_recontagem ticks a luta inteira, mantendo a fração de vida.
        // Depois do primeiro golpe de jogador só sobe: sair do raio não baixa a vida, e quem chega no meio da luta conta
        // (rodada 1: a janela de 10 s depois do golpe deixava o chefão fraco para quem chegava depois).
        long agora = level().getGameTime();
        if (vidaFator == 0 || agora >= proximaContagem) {
            proximaContagem = agora + (long) d.numero("vida_recontagem");
            double vida = Regras.vidaParaJogadores(d.vida(), Math.max(1, jogadoresNaLuta(d)), d.numero("fator_por_jogador"));
            if (primeiroGolpe >= 0) {
                vida = Math.max(vida, getMaxHealth());
            }
            float fracao = getHealth() / getMaxHealth(); // 1 ao nascer; mantém o dano levado
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(vida);
            setHealth(getMaxHealth() * fracao);
            vidaFator = getMaxHealth() / d.vida();
            partes.values().forEach(p -> p.escalar(vidaFator));
        }
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(velocidade(d));
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0); // chefão não é empurrado: mecânica, não balanceamento
    }

    /** Jogadores que contam para a vida: vivos, nem criativo nem espectador; no raio do covil, ou sem covil a 32 blocos (PLAN-0003). */
    protected int jogadoresNaLuta(DadosMonstro.Criatura d) {
        if (covil == null) {
            return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(32), Chefe::contaNaVida).size();
        }
        double r = d.numero("raio_covil");
        return level().getEntitiesOfClass(Player.class, new AABB(covil).inflate(r),
                p -> contaNaVida(p) && p.distanceToSqr(Vec3.atBottomCenterOf(covil)) <= r * r).size();
    }

    private static boolean contaNaVida(Player p) {
        return p.isAlive() && !p.isSpectator() && !p.isCreative();
    }

    public long primeiroGolpe() {
        return primeiroGolpe;
    }

    public double vidaFator() {
        return vidaFator;
    }

    // ------------------------------------------------------------------ respostas de chefão

    /** Barra e as respostas de chefão "alvo longe" e "fora do covil", antes da máquina de estados. */
    @Override
    protected void antesDaLuta(DadosMonstro.Criatura d) {
        barra.setProgress(getHealth() / getMaxHealth());
        atualizarBarra(d);
        Player maisPerto = level().getNearestPlayer(this, -1);
        respostaLonge(d, maisPerto == null || maisPerto.isSpectator() ? Double.MAX_VALUE : distanciaLonge(maisPerto));
        if (covil != null) {
            respostaFora(d, position().distanceTo(Vec3.atBottomCenterOf(covil)));
        }
    }

    /** A distância que a resposta "longe" lê; a vespa (PLAN-0035), que voa, usa a horizontal. Público para os testes. */
    public double distanciaLonge(Player p) {
        return distanceTo(p);
    }

    /**
     * Alvo no alto ({@code alto_altura} acima, ao alcance do ataque): {@link #ataqueAlvoNoAlto} mirado até ele. Alvo
     * entocado (no chão, sem caminho): {@link #ataqueAlvoEntocado}. Os outros casos: null, e vale a tabela de escolha.
     */
    public RegistroAtaque respostaPara(Player alvo, DadosMonstro.Criatura d) {
        double dy = alvo.getY() - getY();
        double plano = Math.hypot(alvo.getX() - getX(), alvo.getZ() - getZ());
        RegistroAtaque alto = d.ataques().get(ataqueAlvoNoAlto());
        if (dy >= d.numero("alto_altura") && plano <= alto.forma().alcance()) { // mais longe, primeiro chega perto
            return paraAlvoNoAlto(alto, dy);
        }
        if (dy >= d.numero("alto_altura") || !alvo.onGround() || distanceTo(alvo) > getAttributeValue(Attributes.FOLLOW_RANGE)) {
            return null; // fora do alcance da busca de caminho, "sem caminho" não quer dizer entocado
        }
        var caminho = getNavigation().createPath(alvo, 1);
        if (caminho == null || !chega(caminho, alvo)) {
            return d.ataques().get(ataqueAlvoEntocado());
        }
        return null;
    }

    /**
     * O caminho leva ao alvo. {@code canReach} compara o nó com o bloco do alvo, e o nó de mob largo é o canto de menor x
     * e z da pegada (4×4 na aranha): com o alvo do lado de +x ou +z, ou numa galeria justa, dava falso com o chefão
     * encostado nele (revisão do PLAN-0025). Vale também o fim do caminho com a pegada a até 1 bloco do alvo.
     */
    private boolean chega(net.minecraft.world.level.pathfinder.Path caminho, Player alvo) {
        if (caminho.canReach()) {
            return true;
        }
        var fim = caminho.getEndNode();
        if (fim == null || Math.abs(fim.y - alvo.getY()) > 1) {
            return false;
        }
        double meio = getBbWidth() / 2;
        return Math.max(Math.abs(fim.x + meio - alvo.getX()), Math.abs(fim.z + meio - alvo.getZ())) <= meio + 1;
    }

    /** Quebra o que está logo à frente com dureza até {@code entocado_dureza_max} (pedra), se a regra mobGriefing deixar. */
    public int quebrarAFrente(DadosMonstro.Criatura d) {
        if (!(level() instanceof ServerLevel nivel) || !ConfigServidor.CHEFE_QUEBRA_BLOCOS.get()
                || !net.neoforged.neoforge.event.EventHooks.canEntityGrief(nivel, this)) {
            return 0;
        }
        float r = yawGolpe * Mth.DEG_TO_RAD;
        AABB frente = getBoundingBox().move(-Mth.sin(r), 0, Mth.cos(r));
        double max = d.numero("entocado_dureza_max");
        int quebrados = 0;
        for (var pos : BlockPos.betweenClosed(BlockPos.containing(frente.minX, frente.minY, frente.minZ),
                BlockPos.containing(frente.maxX, frente.maxY, frente.maxZ))) {
            var estado = nivel.getBlockState(pos);
            float dureza = estado.getDestroySpeed(nivel, pos);
            if (!estado.isAir() && dureza >= 0 && dureza <= max && nivel.destroyBlock(pos, true, this)) {
                quebrados++;
            }
        }
        return quebrados;
    }

    /**
     * Alvo longe por {@code longe_ticks}: cura {@code longe_cura} da vida e volta ao centro ({@link #voltarAoCentro}).
     * Teleporta em vez de andar: o caminho de volta pode não existir, e o centro é a arena dele.
     */
    public void respostaLonge(DadosMonstro.Criatura d, double distanciaMaisPerto) {
        if (distanciaMaisPerto <= d.numero("longe_distancia")) {
            ticksLonge = 0;
            return;
        }
        if (++ticksLonge < d.numero("longe_ticks")) {
            return;
        }
        ticksLonge = 0;
        heal((float) (getMaxHealth() * d.numero("longe_cura")));
        if (centro != null) {
            voltarAoCentro(centro);
            aoVoltar();
        }
    }

    /** Depois de voltar ao centro pelas respostas "longe" e "fora do covil" (o Colosso dispensa o reforço, PLAN-0033). */
    protected void aoVoltar() {}

    /** Como a resposta "longe" volta ao centro: teleporta. A Leviatã volta nadando (PLAN-0034, costura com a base). */
    protected void voltarAoCentro(BlockPos centro) {
        getNavigation().stop();
        teleportTo(centro.getX() + 0.5, centro.getY(), centro.getZ() + 0.5);
    }

    /**
     * Arrastado para fora do covil (GDD, seção 4): além de {@code raio_covil} por {@code fora_ticks} seguidos, volta ao
     * centro do covil e cura {@code fora_cura} da vida. Teleporta, como a resposta "alvo longe".
     */
    public void respostaFora(DadosMonstro.Criatura d, double distanciaDoCentro) {
        if (covil == null || distanciaDoCentro <= d.numero("raio_covil")) {
            ticksFora = 0;
            return;
        }
        if (!io.github.dyegotkrd.vaporescama.covil.RegraCovil.foraDemais(++ticksFora, d.numero("fora_ticks"))) {
            return;
        }
        ticksFora = 0;
        heal((float) (getMaxHealth() * d.numero("fora_cura")));
        getNavigation().stop();
        teleportTo(covil.getX() + 0.5, covil.getY(), covil.getZ() + 0.5);
        aoVoltar();
    }

    /**
     * Tomba por {@code duracao} ticks; só volta a acumular tombo {@code tombo_imunidade} ticks depois do fim. Tombo que
     * um jogador com {@code tombo_longo} disparou neste tick ({@link #acumularTombo}) dura essa fração a mais (PLAN-0038).
     */
    protected String tombar(int duracao, DadosMonstro.Criatura d) {
        if (tomboLongoEm == level().getGameTime()) {
            duracao = (int) Math.round(duracao * (1 + tomboLongo));
        }
        tomboLongoEm = -1;
        imuneTomboAte = level().getGameTime() + duracao + (long) d.numero("tombo_imunidade");
        return maquina.tombar(duracao);
    }

    /** Pode acumular tombo agora: nem caído nem na imunidade depois do último tombo. */
    protected boolean acumulaTombo() {
        return maquina.estado() != io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe.Estado.TOMBO
                && level().getGameTime() >= imuneTomboAte;
    }

    /**
     * Soma o golpe ao acúmulo de tombo e diz se passou de {@code limite} (zerando). Não derruba: quem chama dispara o
     * tombo. Bala (tiro e flecha) só prepara, nunca passa do limite ({@link Regras#tombo}, PLAN-0032). O tiro soma com o
     * {@code tombo} da arma que atirou ({@code tombo_bala} do Artilheiro); o resto com {@code atordoar} da arma (PLAN-0009),
     * só no golpe direto, vezes (1 + {@code tombo_extra}) do Caçador (PLAN-0011). PLAN-0038: o golpe direto também soma o
     * {@code contra_golpe} de quem acabou de atravessar um ataque na esquiva e a marca da {@code bala_marcada} em vigor; a
     * bala do Artilheiro com {@code bala_marcada} marca o chefão por {@code marca} ticks da arma.
     */
    protected boolean acumularTombo(DamageSource fonte, double dano, double limite) {
        var tipo = golpe(fonte, (float) dano).tipo();
        double fator;
        if (io.github.dyegotkrd.vaporescama.equipamento.ArmaDeFogo.ehBala(fonte)) {
            fator = io.github.dyegotkrd.vaporescama.equipamento.ArmaDeFogo.fatorTombo(fonte);
            double m = fonte.getEntity() instanceof Player p ? io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.perk(p, "bala_marcada") : 0;
            if (m > 0) {
                marca = m;
                marcaAte = level().getGameTime() + io.github.dyegotkrd.vaporescama.equipamento.ArmaDeFogo.marca(fonte);
            }
        } else {
            double atordoar = fonte.getEntity() instanceof Player p && fonte.getDirectEntity() == p
                    ? io.github.dyegotkrd.vaporescama.equipamento.Equipamento.de(p.getMainHandItem()).map(e -> e.habilidades().valor("atordoar", "fator")).orElse(1.0) : 1;
            double perk = fonte.getEntity() instanceof Player p ? io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.perk(p, "tombo_extra") : 0;
            fator = atordoar * (1 + perk);
            if (fonte.getEntity() instanceof Player p && fonte.getDirectEntity() == p) {
                fator *= 1 + io.github.dyegotkrd.vaporescama.jogador.Esquiva.gastarContraGolpe(p);
                if (level().getGameTime() <= marcaAte) {
                    fator *= 1 + marca;
                }
            }
        }
        var t = Regras.tombo(acumuloTombo, dano, tipo, fator, limite);
        acumuloTombo = t.acumulo();
        if (t.derruba()) {
            acumuloTombo = 0;
            tomboLongo = fonte.getEntity() instanceof Player p ? io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.perk(p, "tombo_longo") : 0;
            tomboLongoEm = level().getGameTime();
            return true;
        }
        return false;
    }

    /** Bala (tiro e flecha): não dá a resposta que derruba sempre (PLAN-0032). */
    protected boolean ehBala(DamageSource fonte) {
        return golpe(fonte, 0).tipo() == io.github.dyegotkrd.vaporescama.combate.Golpe.Tipo.BALA;
    }

    /** Dano acumulado para o próximo tombo (testes). */
    public double acumuloTombo() {
        return acumuloTombo;
    }

    protected void zerarTombo() {
        acumuloTombo = 0;
    }

    /**
     * Tiro de torreta (PLAN-0040): soma ao acúmulo de tombo sem disparar, fora do tombo e da imunidade; o próximo golpe
     * de jogador que acumula ({@link #acumularTombo}) é que derruba. A vida não muda ({@link #hurt}).
     */
    public void prepararTombo(double valor) {
        if (acumulaTombo()) {
            acumuloTombo += valor;
        }
    }

    @Override
    protected Player escolherAlvo(DadosMonstro.Criatura d) {
        long agora = level().getGameTime();
        Player melhor = null;
        double melhorDano = -1, melhorDist = Double.MAX_VALUE;
        for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(d.numero("distancia_pausa")), Player::isAlive)) {
            if (p.isSpectator() || p.getAbilities().invulnerable) {
                continue;
            }
            double[] reg = danoPor.get(p.getUUID());
            double dano = reg != null && agora - reg[1] <= d.numero("janela_alvo") ? reg[0] : 0;
            double dist = distanceToSqr(p);
            if (dano > melhorDano || (dano == melhorDano && dist < melhorDist)) {
                melhor = p;
                melhorDano = dano;
                melhorDist = dist;
            }
        }
        return melhor;
    }

    /** Todo golpe de chefão derruba o piloto da montaria: chefão dos tiers 1 e 2 se enfrenta a pé (PLAN-0037; GDD, seção 11). */
    @Override
    protected boolean derrubaMontaria(RegistroAtaque a) {
        return true;
    }

    /** Os testes do PLAN-0003 provam golpe sem linha de visão (o jato erguido até quem está no alto, o pesado no escudo): fica como era. */
    @Override
    protected boolean golpeExigeVisao() {
        return false;
    }

    // ------------------------------------------------------------------ dano

    @Override
    public boolean hurt(DamageSource fonte, float dano) {
        if (fonte.is(io.github.dyegotkrd.vaporescama.maquina.TorretaBE.DANO)) {
            return false; // PLAN-0040, Pilar 3: torreta não tira vida de chefão; o tombo vem por prepararTombo
        }
        if (!level().isClientSide()) {
            // Teto por golpe contra arma forte de outro mod (opção do servidor, não balanceamento do chefão).
            // /kill e o vazio passam: o teto é contra arma forte, não contra o dono do servidor.
            if (!fonte.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                dano = (float) Regras.comTeto(dano, getMaxHealth(), ConfigServidor.TETO_DANO_CHEFE.get());
            }
            if (fonte.getEntity() instanceof Player p) {
                double[] reg = danoPor.computeIfAbsent(p.getUUID(), k -> new double[2]);
                long agora = level().getGameTime();
                double janela = DadosMonstro.de(id()).map(d -> d.numero("janela_alvo")).orElse(0.0);
                reg[0] = agora - reg[1] <= janela ? reg[0] + dano : dano;
                reg[1] = agora;
            }
        }
        return super.hurt(fonte, dano);
    }

    /**
     * Conta o dano que tirou vida de fato (antes − depois), por jogador: clique na invulnerabilidade não conta. Aqui, e
     * não depois de {@code super.hurt}, porque o golpe que mata chama o drop antes de {@code hurt} voltar.
     */
    @Override
    protected void actuallyHurt(DamageSource fonte, float dano) {
        float antes = getHealth();
        super.actuallyHurt(fonte, dano);
        if (!level().isClientSide() && fonte.getEntity() instanceof Player p && antes > getHealth()) {
            danoTotal.merge(p.getUUID(), (double) (antes - getHealth()), Double::sum);
            if (primeiroGolpe < 0) {
                primeiroGolpe = level().getGameTime(); // só golpe que tirou vida: o clique na invulnerabilidade não conta
            }
        }
    }

    /** Dano total que o jogador tirou na luta (testes). */
    public double danoTotal(UUID id) {
        return danoTotal.getOrDefault(id, 0.0);
    }

    /** O teto de chefão vale também para a parte: netherite não arranca uma parte de um golpe só. */
    @Override
    protected float limitarParte(float dano) {
        return (float) Regras.comTeto(dano, getMaxHealth(), ConfigServidor.TETO_DANO_CHEFE.get());
    }

    // ------------------------------------------------------------------ covil e barra

    public void definirCentro(BlockPos pos) {
        centro = pos;
    }

    public BlockPos centro() {
        return centro;
    }

    /** Liga o chefão a um covil: o centro dele vira a casa (volta e cura) e a morte fica registrada. */
    public void definirCovil(BlockPos pos) {
        covil = pos.immutable();
        centro = covil;
    }

    public BlockPos covil() {
        return covil;
    }

    /**
     * A barra é de quem está na luta, decidido por jogador a cada tick (relato do Dyego, 2026-11-16: ela seguia o alcance
     * de rastreio e aparecia a muitos blocos). Aparece a até {@code barra_distancia}; some só passando de
     * {@code barra_distancia + barra_histerese}, para não piscar na borda. Público para os testes.
     */
    public void atualizarBarra(DadosMonstro.Criatura d) {
        double mostra = d.numero("barra_distancia"), esconde = mostra + d.numero("barra_histerese");
        for (ServerPlayer p : List.copyOf(barra.getPlayers())) {
            if (p.isRemoved() || p.level() != level() || distanceToSqr(p) > esconde * esconde) {
                barra.removePlayer(p);
            }
        }
        if (level() instanceof ServerLevel s) {
            for (ServerPlayer p : s.players()) {
                if (distanceToSqr(p) <= mostra * mostra) {
                    barra.addPlayer(p);
                }
            }
        }
    }

    public boolean barraVisivelPara(ServerPlayer jogador) {
        return barra.getPlayers().contains(jogador);
    }

    /** A barra pede música ao cliente (PLAN-0019)? Público para os testes. */
    public boolean barraTocaMusica() {
        return barra.shouldPlayBossMusic();
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer jogador) {
        super.stopSeenByPlayer(jogador);
        barra.removePlayer(jogador);
    }

    // ------------------------------------------------------------------ morte e drop

    /**
     * Drop individual (GDD seção 4): cada jogador que causou dano tem a própria rolagem. Vivo no servidor: vai para o
     * inventário dele. Morto na hora (inventário esvaziado, na tela de morte) ou fora do servidor: a rolagem cai no chão
     * onde o chefão morreu (revisão do PLAN-0007, rodada 1). O que é da primeira morte vai por
     * {@link #entregarPrimeiraMorte}. Sem jogador nenhum (morto por mob ou comando), ou sem ninguém que passou da
     * contribuição mínima (um tapa e a morte por lava ou lobo), uma rolagem no chão, como o jogo base.
     */
    @Override
    protected void dropFromLootTable(DamageSource fonte, boolean porJogador) {
        if (danoPor.isEmpty()) {
            super.dropFromLootTable(fonte, porJogador);
            return;
        }
        var tabela = level().getServer().reloadableRegistries().getLootTable(getLootTable());
        double minima = ConfigServidor.CONTRIBUICAO_MINIMA.get();
        boolean alguem = false;
        for (UUID id : danoPor.keySet()) {
            if (!Regras.contribuiu(danoTotal(id), getMaxHealth(), minima)) {
                continue; // o tapa de amigo não leva rolagem nem gasta a marca da primeira morte (PLAN-0014)
            }
            alguem = true;
            Player p = level().getPlayerByUUID(id);
            boolean vivo = p != null && p.isAlive();
            LootParams.Builder params = new LootParams.Builder((ServerLevel) level())
                    .withParameter(LootContextParams.THIS_ENTITY, this)
                    .withParameter(LootContextParams.ORIGIN, position())
                    .withParameter(LootContextParams.DAMAGE_SOURCE, fonte);
            if (p != null) {
                params.withParameter(LootContextParams.LAST_DAMAGE_PLAYER, p).withLuck(p.getLuck());
            }
            tabela.getRandomItems(params.create(LootContextParamSets.ENTITY), item -> entregar(vivo ? p : null, item));
            entregarPrimeiraMorte(p, vivo);
        }
        if (!alguem) {
            super.dropFromLootTable(fonte, porJogador);
        }
    }

    /** No inventário do jogador vivo (cheio: aos pés dele); sem ele, no chão onde o chefão morreu. */
    private void entregar(Player vivo, ItemStack item) {
        if (vivo == null) {
            spawnAtLocation(item);
        } else if (!vivo.getInventory().add(item)) {
            vivo.drop(item, false);
        }
    }

    /** Morte com a animação própria (2 s) em vez do 1 s do jogo base. */
    @Override
    protected int duracaoMorte() {
        return 40;
    }

    /** A base para a navegação e dispara {@code death}. */
    @Override
    public void die(DamageSource fonte) {
        super.die(fonte);
        barra.setPlayBossMusic(false); // a barra segue na animação de morte; a música já sai
        liberarCovil();
        marcarCovilVisitado();
        registrarChefe();
    }

    /**
     * A descoberta do chefão (PLAN-0011): quem contribuiu (a mesma regra do drop) e está no servidor. Na morte, não no
     * drop: com {@code doMobLoot} desligado não há drop, e a descoberta continua valendo.
     */
    private void registrarChefe() {
        if (level().isClientSide()) {
            return;
        }
        double minima = ConfigServidor.CONTRIBUICAO_MINIMA.get();
        for (UUID id : danoPor.keySet()) {
            if (Regras.contribuiu(danoTotal(id), getMaxHealth(), minima) && level().getPlayerByUUID(id) instanceof ServerPlayer p) {
                io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.ganhar(p, "chefe:" + id());
            }
        }
    }

    /**
     * Quem bateu e está no servidor passa a ter o covil como visitado (PLAN-0014, rodada 1): a bússola não aponta para o
     * covil já limpo, mesmo que a luta tenha sido longe do núcleo (o chefão arrastado para fora do raio).
     */
    private void marcarCovilVisitado() {
        if (covil == null || level().isClientSide()) {
            return;
        }
        for (UUID id : danoPor.keySet()) {
            Player p = level().getPlayerByUUID(id);
            if (p != null) {
                io.github.dyegotkrd.vaporescama.covil.BussolaItem.marcarVisitado(p, covil);
            }
        }
    }

    /**
     * Saiu do mundo de vez sem passar por {@code die} ({@code discard}, outro mod) ou foi para outra dimensão: o covil
     * fica livre para a isca e o retorno. Descarregar com o chunk não conta.
     */
    @Override
    public void remove(RemovalReason motivo) {
        if (motivo.shouldDestroy() || motivo == RemovalReason.CHANGED_DIMENSION) {
            liberarCovil();
        }
        barra.removeAllPlayers();
        super.remove(motivo);
    }

    /** Marca o covil morto, se ele ainda aponta para este chefão (idempotente: a morte e a remoção chamam). */
    private void liberarCovil() {
        if (covil != null && level() instanceof ServerLevel s) {
            io.github.dyegotkrd.vaporescama.covil.RegistroCovis.de(s).morreu(covil, s.getGameTime(), getUUID());
        }
    }

    // ------------------------------------------------------------------ salvar

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putLong("primeiroGolpe", primeiroGolpe);
        tag.putDouble("vidaFator", vidaFator);
        CompoundTag total = new CompoundTag();
        danoTotal.forEach((id, v) -> total.putDouble(id.toString(), v));
        tag.put("danoTotal", total);
        // Quem bateu tem direito à rolagem mesmo se o servidor reiniciar no meio da luta (revisão do PLAN-0007).
        var quem = new net.minecraft.nbt.ListTag();
        danoPor.keySet().forEach(id -> quem.add(net.minecraft.nbt.NbtUtils.createUUID(id)));
        tag.put("bateram", quem);
        if (centro != null) {
            tag.putLong("centro", centro.asLong());
        }
        if (covil != null) {
            tag.putLong("covil", covil.asLong());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        // Save de antes do PLAN-0014: vidaAplicada verdadeiro vira "a janela já passou"; quem bateu é elegível ao drop.
        primeiroGolpe = tag.contains("primeiroGolpe") ? tag.getLong("primeiroGolpe") : tag.getBoolean("vidaAplicada") ? 0 : -1;
        vidaFator = tag.getDouble("vidaFator");
        CompoundTag total = tag.getCompound("danoTotal");
        total.getAllKeys().forEach(k -> danoTotal.put(UUID.fromString(k), total.getDouble(k)));
        for (var t : tag.getList("bateram", net.minecraft.nbt.Tag.TAG_INT_ARRAY)) {
            UUID id = net.minecraft.nbt.NbtUtils.loadUUID(t);
            danoPor.computeIfAbsent(id, k -> new double[2]);
            if (!tag.contains("danoTotal")) {
                danoTotal.put(id, Double.MAX_VALUE);
            }
        }
        centro = tag.contains("centro") ? BlockPos.of(tag.getLong("centro")) : null;
        covil = tag.contains("covil") ? BlockPos.of(tag.getLong("covil")) : null;
    }

    /** O modelo passa da caixa: sem isto, asa, cauda e perna somem na borda da tela. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(2.0, 1.0, 2.0);
    }
}
