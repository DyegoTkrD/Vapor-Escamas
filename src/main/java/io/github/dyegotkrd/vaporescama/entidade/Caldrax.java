package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.ConfigServidor;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.Forma;
import io.github.dyegotkrd.vaporescama.combate.Golpe;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.combate.Parte;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import io.github.dyegotkrd.vaporescama.combate.Regras;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamento;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * O Caldrax lutável (PLAN-0003). O servidor decide tudo por tempo e forma ({@link MaquinaEstadosChefe}, {@link Forma});
 * a animação só acompanha (Arquitetura, invariante 1). Todo número vem de {@code data/vaporescama/monstro/caldrax.json}.
 * O comum a todo monstro está em {@link Monstro} (PLAN-0010); aqui fica o que é de chefão: teto de dano, vida por
 * jogadores, alvo por dano recente, superaquecimento, respostas obrigatórias, covil e persistência.
 */
public class Caldrax extends Monstro {
    public static final String ID = "caldrax";
    /** Toda animação além do idle e do walk: a luta dispara estas; o comando de depuração também. */
    public static final List<String> DISPARAVEIS = List.of(
            "telegraph.investida", "attack.investida", "recover.investida",
            "telegraph.cauda", "attack.cauda", "recover.cauda",
            "telegraph.jato", "attack.jato", "recover.jato",
            "telegraph.superaquecimento", "attack.superaquecimento",
            "stagger", "break.chifre", "break.cauda", "death");
    private static final EntityDataAccessor<Integer> ESTAGIO_CHIFRE = SynchedEntityData.defineId(Caldrax.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ESTAGIO_CAUDA = SynchedEntityData.defineId(Caldrax.class, EntityDataSerializers.INT);

    private final ParteMonstro cabeca = new ParteMonstro(this, "cabeca", 1.4f, 0.9f);
    private final ParteMonstro chifre = new ParteMonstro(this, "chifre", 0.9f, 0.9f);
    private final ParteMonstro cauda = new ParteMonstro(this, "cauda", 1.4f, 1.0f);

    private final Map<UUID, double[]> danoPor = new HashMap<>(); // jogador → {dano recente, tick}
    /** Dano que tirou vida de fato, por jogador, na luta inteira: decide quem contribuiu para o drop (PLAN-0014). */
    private final Map<UUID, Double> danoTotal = new HashMap<>();
    /** Tempo de jogo do primeiro golpe de jogador que tirou vida; −1: ninguém bateu. Depois dele a vida só sobe. */
    private long primeiroGolpe = -1;
    private long proximaContagem;
    /** Vida máxima / vida do JSON na última contagem (já com o teto de 1024 do jogo); as partes escalam por ele. 0: nunca contou. */
    private double vidaFator;
    private boolean superaquecimentoUsado;
    private boolean investidaQuebra; // investida contra alvo entocado: abre caminho (Fase 7)
    private int ticksLonge;
    private double acumuloCabeca;
    /** Até quando a cabeça não acumula tombo (revisão do PLAN-0009: o martelo encadeava tombos). Tempo de jogo. */
    private long imuneTomboAte;
    private net.minecraft.core.BlockPos centro; // para onde volta quando o alvo foge (Fase 7); padrão: onde nasceu
    private net.minecraft.core.BlockPos covil; // centro do covil (PLAN-0007); nulo: nascido por ovo ou comando, não volta
    private int ticksFora;
    /**
     * Barra de chefão: o servidor manda a quem está a até {@code barra_distancia} ({@link #atualizarBarra}); o cliente só
     * desenha com a opção barraDeVida ligada (GDD, D4).
     */
    private final ServerBossEvent barra = new ServerBossEvent(Component.translatable("entity.vaporescama." + ID),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);

    public Caldrax(EntityType<? extends Caldrax> tipo, Level nivel) {
        super(tipo, nivel);
        setPersistenceRequired();
        definirPartes(cabeca, chifre, cauda);
        barra.setPlayBossMusic(true); // o sinal que o cliente lê para tocar a música da luta (PLAN-0019, MusicaLuta)
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<String> disparaveis() {
        return DISPARAVEIS;
    }

    /** Sem metas de mob: a IA do chefão é toda própria (alvo por dano, respostas obrigatórias). */
    @Override
    protected void registerGoals() {}

    @Override
    public boolean shouldDespawnInPeaceful() {
        return false;
    }

    /** Valores padrão do jogo; vida e velocidade de verdade vêm do JSON no primeiro tick ({@link #aplicarDados}). */
    public static AttributeSupplier.Builder atributos() {
        return Mob.createMobAttributes();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder dados) {
        super.defineSynchedData(dados);
        dados.define(ESTAGIO_CHIFRE, 0);
        dados.define(ESTAGIO_CAUDA, 0);
    }

    @Override
    protected EntityDataAccessor<Integer> estagioDe(String parte) {
        return parte.equals("chifre") ? ESTAGIO_CHIFRE : ESTAGIO_CAUDA;
    }

    // ------------------------------------------------------------------ multiparte

    /** Caixas das partes posicionadas pelo estado: o servidor não sabe a pose da animação (decisão do plano). */
    @Override
    protected void posicionarPartes() {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw);
        boolean caido = maquina.estado() == MaquinaEstadosChefe.Estado.TOMBO;
        // Medidas do modelo (tools/arte/modelos/caldrax.py, 16 px = 1 bloco): crânio e focinho de 1,2 a 2,4 à frente,
        // chifre a 1,7 à frente e de 1,9 a 2,6 de altura, cauda de 0,75 a 2,6 atrás. A cabeça para abaixo do chifre,
        // para quem mira o chifre do chão não acertar a cabeça antes (relato do Dyego: chifre e cauda não quebravam).
        colocar(cabeca, fx, fz, 1.8, caido ? 0.2 : 1.1);
        colocar(chifre, fx, fz, 1.7, caido ? 1.0 : 2.0);
        colocar(cauda, fx, fz, -2.1, caido ? 0.3 : 0.9);
    }

    // ------------------------------------------------------------------ luta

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
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(d.velocidade());
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0); // chefão não é empurrado: mecânica, não balanceamento
    }

    /** Jogadores que contam para a vida: vivos, nem criativo nem espectador; no raio do covil, ou sem covil a 32 blocos (PLAN-0003). */
    private int jogadoresNaLuta(DadosMonstro.Criatura d) {
        if (covil == null) {
            return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(32), Caldrax::contaNaVida).size();
        }
        double r = d.numero("raio_covil");
        return level().getEntitiesOfClass(Player.class, new AABB(covil).inflate(r),
                p -> contaNaVida(p) && p.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(covil)) <= r * r).size();
    }

    private static boolean contaNaVida(Player p) {
        return p.isAlive() && !p.isSpectator() && !p.isCreative();
    }

    /** Barra e as respostas de chefão "alvo longe" e "fora do covil", antes da máquina de estados. */
    @Override
    protected void antesDaLuta(DadosMonstro.Criatura d) {
        barra.setProgress(getHealth() / getMaxHealth());
        atualizarBarra(d);
        Player maisPerto = level().getNearestPlayer(this, -1);
        respostaLonge(d, maisPerto == null || maisPerto.isSpectator() ? Double.MAX_VALUE : distanceTo(maisPerto));
        if (covil != null) {
            respostaFora(d, position().distanceTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(covil)));
        }
    }

    @Override
    protected void aviso(Player alvo, DadosMonstro.Criatura d) {
        getNavigation().stop();
        if (maquina.ataque().nome().equals("jato") && tickCount % 4 == 0 && level() instanceof ServerLevel s) {
            // as válvulas do dorso cospem fumaça enquanto a pressão sobe
            s.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 2.4, getZ(), 3, 0.4, 0.1, 0.4, 0.02);
        }
        boolean cauda = maquina.ataque().nome().equals("cauda");
        // Nos últimos cauda_travar_aviso ticks do aviso a mira congela: quem sai do arco aí escapa (PLAN-0014, rodada 1).
        boolean travada = cauda && maquina.ataque().aviso() - maquina.ticksNoEstado() <= d.numero("cauda_travar_aviso");
        if (alvo != null && !travada) {
            yawGolpe = direcao(alvo);
            if (cauda) {
                // A varrida tem a fresta na frente: no aviso ele vira o flanco para o alvo, e quem provocou leva (PLAN-0014).
                yawGolpe += (float) d.numero("cauda_desvio_aviso");
            }
        }
        virar(yawGolpe);
    }

    @Override
    protected void golpe(DadosMonstro.Criatura d) {
        virar(yawGolpe);
        RegistroAtaque a = maquina.ataque();
        if (a.nome().equals("investida")) {
            double v = d.numero("velocidade_investida");
            float r = yawGolpe * Mth.DEG_TO_RAD;
            setDeltaMovement(-Mth.sin(r) * v, getDeltaMovement().y, Mth.cos(r) * v);
            if (investidaQuebra) {
                quebrarAFrente(d);
            }
        }
        if (maquina.janelaAtiva()) {
            RegistroAtaque ef = efetivo(a, d);
            if (a.nome().equals("jato") && ef.forma() instanceof Forma.Cone cone) {
                vapor(cone);
            }
            aplicarGolpe(ef, d);
        }
    }

    /** Os testes do PLAN-0003 provam golpe sem linha de visão (o jato erguido até quem está no alto, o pesado no escudo): fica como era. */
    @Override
    protected boolean golpeExigeVisao() {
        return false;
    }

    @Override
    protected void ocioso(Player alvo, DadosMonstro.Criatura d) {
        if (alvo == null) {
            getNavigation().stop();
            return;
        }
        getLookControl().setLookAt(alvo, 30f, 30f);
        if (!superaquecimentoUsado && getHealth() / getMaxHealth() < d.numero("superaquecimento_vida")) {
            superaquecimentoUsado = true;
            iniciar(d.ataques().get("superaquecimento"));
            return;
        }
        if (pausa > 0) {
            pausa--;
            getNavigation().moveTo(alvo, 1.0);
            return;
        }
        RegistroAtaque resposta = respostaPara(alvo, d);
        if (resposta != null) {
            iniciar(resposta);
            investidaQuebra = resposta.nome().equals("investida");
            return;
        }
        String escolhido = Regras.escolher(d.escolha(), distanceTo(alvo), List.copyOf(ultimos), acaso);
        if (escolhido == null) {
            getNavigation().moveTo(alvo, 1.0);
        } else {
            iniciar(d.ataques().get(escolhido));
        }
    }

    // ------------------------------------------------------------------ respostas obrigatórias (GDD seção 4, Fase 7)

    /**
     * Alvo no alto: jato com o cone erguido até ele. Alvo entocado (no chão, sem caminho): investida que quebra
     * blocos fracos. Os outros casos: null, e vale a tabela de escolha.
     */
    public RegistroAtaque respostaPara(Player alvo, DadosMonstro.Criatura d) {
        double dy = alvo.getY() - getY();
        double plano = Math.hypot(alvo.getX() - getX(), alvo.getZ() - getZ());
        RegistroAtaque j = d.ataques().get("jato");
        double alcanceJato = j.forma() instanceof Forma.Cone c ? c.alcance() : 0;
        if (dy >= d.numero("alto_altura") && plano <= alcanceJato) { // mais longe, primeiro chega perto
            if (j.forma() instanceof Forma.Cone c) {
                Forma erguido = new Forma.Cone(c.alcance(), c.abertura(), c.alturaMin(), Math.max(c.alturaMax(), dy + 2));
                return new RegistroAtaque(j.nome(), j.aviso(), j.golpe(), j.recuperacao(), j.janelaInicio(), j.janelaFim(),
                        erguido, j.dano(), j.pesado());
            }
            return j;
        }
        if (dy >= d.numero("alto_altura") || !alvo.onGround() || distanceTo(alvo) > getAttributeValue(Attributes.FOLLOW_RANGE)) {
            return null; // fora do alcance da busca de caminho, "sem caminho" não quer dizer entocado
        }
        var caminho = getNavigation().createPath(alvo, 1);
        if (caminho == null || !caminho.canReach()) {
            return d.ataques().get("investida");
        }
        return null;
    }

    /** O jato visível: vapor saindo da boca na direção do golpe, até o alcance e a altura do cone. */
    private void vapor(Forma.Cone cone) {
        if (!(level() instanceof ServerLevel s)) {
            return;
        }
        float r = yawGolpe * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(r), fz = Mth.cos(r);
        double bocaX = getX() + fx * 2.8, bocaY = getY() + 1.4, bocaZ = getZ() + fz * 2.8;
        double subida = ((cone.alturaMin() + cone.alturaMax()) / 2 - 1.4) / cone.alcance(); // o cone erguido sobe
        for (int i = 0; i < 6; i++) {
            double v = 0.6 + acaso.nextDouble() * 0.4, abre = (acaso.nextDouble() - 0.5) * Math.toRadians(cone.abertura());
            double dx = -Mth.sin((float) (r + abre)), dz = Mth.cos((float) (r + abre));
            // contagem 0: os três números seguintes são a velocidade da partícula
            s.sendParticles(ParticleTypes.CLOUD, bocaX, bocaY, bocaZ, 0, dx * v, subida * v, dz * v, 1.0);
        }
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
        for (var pos : net.minecraft.core.BlockPos.betweenClosed(net.minecraft.core.BlockPos.containing(frente.minX, frente.minY, frente.minZ),
                net.minecraft.core.BlockPos.containing(frente.maxX, frente.maxY, frente.maxZ))) {
            var estado = nivel.getBlockState(pos);
            float dureza = estado.getDestroySpeed(nivel, pos);
            if (!estado.isAir() && dureza >= 0 && dureza <= max && nivel.destroyBlock(pos, true, this)) {
                quebrados++;
            }
        }
        return quebrados;
    }

    /**
     * Alvo longe por {@code longe_ticks}: cura {@code longe_cura} da vida e volta ao centro. Teleporta em vez de andar:
     * o caminho de volta pode não existir, e o centro é a arena dele.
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
            getNavigation().stop();
            teleportTo(centro.getX() + 0.5, centro.getY(), centro.getZ() + 0.5);
        }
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
    }

    /** Começa um ataque (público para os testes). */
    @Override
    public void iniciar(RegistroAtaque a) {
        investidaQuebra = false;
        super.iniciar(a);
    }

    @Override
    protected void aoMudar(String anim, MaquinaEstadosChefe.Estado antes, RegistroAtaque ataqueAntes, DadosMonstro.Criatura d) {
        // Superaquecimento que não foi interrompido: explode e cai num tombo curto (resposta do Dyego, 2026-11-15).
        // Sai do golpe para o ocioso: o "limpar atingidos" da base (entrada no golpe) não se aplica aqui.
        if (antes == MaquinaEstadosChefe.Estado.GOLPE && ataqueAntes != null && ataqueAntes.nome().equals("superaquecimento")) {
            disparar(tombar((int) d.numero("tombo_curto"), d));
            return;
        }
        super.aoMudar(anim, antes, ataqueAntes, d);
    }

    /** Tomba por {@code duracao} ticks; a cabeça só volta a acumular tombo {@code tombo_imunidade} ticks depois do fim. */
    private String tombar(int duracao, DadosMonstro.Criatura d) {
        imuneTomboAte = level().getGameTime() + duracao + (long) d.numero("tombo_imunidade");
        return maquina.tombar(duracao);
    }

    /** O ataque com os efeitos das partes quebradas (GDD, seção 7). */
    @Override
    protected RegistroAtaque efetivo(RegistroAtaque a, DadosMonstro.Criatura d) {
        Forma f = a.forma();
        if (a.nome().equals("jato") && quebrada("chifre") && f instanceof Forma.Cone c) {
            f = new Forma.Cone(c.alcance() * d.numero("jato_sem_chifre"), c.abertura(), c.alturaMin(), c.alturaMax());
        } else if (a.nome().equals("cauda") && quebrada("cauda") && f instanceof Forma.Arco arco) {
            f = new Forma.Arco(arco.raioInterno(), arco.raioExterno() * d.numero("cauda_sem_cauda"), arco.direcao(), arco.abertura(), arco.altura());
        } else {
            return a;
        }
        return new RegistroAtaque(a.nome(), a.aviso(), a.golpe(), a.recuperacao(), a.janelaInicio(), a.janelaFim(), f, a.dano(), a.pesado());
    }

    /** Jato e superaquecimento são dano de vapor (PLAN-0009): a proteção térmica reduz; os outros golpes são ataque de mob. */
    @Override
    protected DamageSource fonteDano(RegistroAtaque a) {
        boolean vapor = a.nome().equals("jato") || a.nome().equals("superaquecimento");
        return vapor ? damageSources().source(io.github.dyegotkrd.vaporescama.equipamento.Habilidades.VAPOR, this)
                : damageSources().mobAttack(this);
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

    // ------------------------------------------------------------------ dano

    @Override
    public boolean hurt(DamageSource fonte, float dano) {
        if (!level().isClientSide()) {
            // Teto por golpe contra arma forte de outro mod (opção do servidor, não balanceamento do chefão).
            // /kill e o vazio passam: o teto é contra arma forte, não contra o dono do servidor.
            if (!fonte.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                dano = (float) Regras.comTeto(dano, getMaxHealth(), ConfigServidor.TETO_DANO_CHEFE.get());
            }
            if (fonte.getEntity() instanceof Player p) {
                double[] reg = danoPor.computeIfAbsent(p.getUUID(), k -> new double[2]);
                long agora = level().getGameTime();
                double janela = DadosMonstro.de(ID).map(d -> d.numero("janela_alvo")).orElse(0.0);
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

    public long primeiroGolpe() {
        return primeiroGolpe;
    }

    /** Dano acumulado na cabeça para o próximo tombo (testes). */
    public double acumuloCabeca() {
        return acumuloCabeca;
    }

    public double vidaFator() {
        return vidaFator;
    }

    /** O teto de chefão vale também para a parte: netherite não arranca o chifre de um golpe só. */
    @Override
    protected float limitarParte(float dano) {
        return (float) Regras.comTeto(dano, getMaxHealth(), ConfigServidor.TETO_DANO_CHEFE.get());
    }

    /** Golpe na cabeça: acumula tombo; no aviso do superaquecimento, derruba. */
    @Override
    protected void golpeEmCaixa(ParteMonstro parte, DamageSource fonte, float limitado, DadosMonstro.Criatura d) {
        if (!parte.nome.equals("cabeca")) {
            return;
        }
        boolean jogador = fonte.getEntity() instanceof Player;
        // Bala (tiro e flecha) só prepara o tombo, nunca o dispara, nem no superaquecimento (PLAN-0032)
        var tipo = golpe(fonte, limitado).tipo();
        boolean bala = tipo == io.github.dyegotkrd.vaporescama.combate.Golpe.Tipo.BALA;
        boolean superaquecendo = maquina.estado() == MaquinaEstadosChefe.Estado.AVISO
                && maquina.ataque().nome().equals("superaquecimento");
        if (jogador && superaquecendo && !bala) {
            // A resposta ao superaquecimento derruba sempre, mesmo na imunidade: é a saída que o jogo ensina.
            acumuloCabeca = 0;
            disparar(tombar((int) d.numero("tombo_duracao"), d));
        } else if (jogador && maquina.estado() != MaquinaEstadosChefe.Estado.TOMBO && level().getGameTime() >= imuneTomboAte) {
            Player p = (Player) fonte.getEntity();
            double fator;
            if (io.github.dyegotkrd.vaporescama.equipamento.ArmaDeFogo.ehBala(fonte)) {
                // tiro: tombo da arma × (1 + tombo_bala do Artilheiro)
                fator = io.github.dyegotkrd.vaporescama.equipamento.ArmaDeFogo.fatorTombo(fonte);
            } else {
                // atordoar (PLAN-0009): a arma com a habilidade acumula o dano vezes o fator, só no golpe direto (flecha não).
                double atordoar = fonte.getDirectEntity() == p
                        ? Equipamento.de(p.getMainHandItem()).map(e -> e.habilidades().valor("atordoar", "fator")).orElse(1.0) : 1;
                // tombo_extra do Caçador (PLAN-0011) multiplica junto do atordoar; a imunidade de tombo continua valendo
                fator = atordoar * (1 + io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.perk(p, "tombo_extra"));
            }
            var t = Regras.tombo(acumuloCabeca, limitado, tipo, fator, d.numero("tombo_dano_cabeca"));
            acumuloCabeca = t.acumulo();
            if (t.derruba()) {
                acumuloCabeca = 0;
                disparar(tombar((int) d.numero("tombo_duracao"), d));
            }
        }
    }

    /**
     * A parte cai na hora da quebra: o chifre incandescente só existe quebrando o chifre (GDD, seção 7).
     * A cauda solta a ponta (cabeça do martelo, PLAN-0009) junto das escamas.
     */
    @Override
    protected void aoQuebrar(ParteMonstro parte, DadosMonstro.Criatura d) {
        List<ItemStack> drops = parte.nome.equals("chifre")
                ? List.of(new ItemStack(VaporEscama.CHIFRE_INCANDESCENTE.get()))
                : List.of(new ItemStack(VaporEscama.ESCAMA_TERMICA.get(), (int) d.numero("escamas_quebra_cauda")),
                        new ItemStack(VaporEscama.PONTA_DE_CAUDA.get(), (int) d.numero("pontas_quebra_cauda")));
        drops.forEach(drop -> soltar(parte, drop));
    }

    public void definirCentro(net.minecraft.core.BlockPos pos) {
        centro = pos;
    }

    public net.minecraft.core.BlockPos centro() {
        return centro;
    }

    /** Liga o Caldrax a um covil: o centro dele vira a casa (volta e cura) e a morte fica registrada. */
    public void definirCovil(net.minecraft.core.BlockPos pos) {
        covil = pos.immutable();
        centro = covil;
    }

    public net.minecraft.core.BlockPos covil() {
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

    /**
     * Drop individual (GDD seção 4): cada jogador que causou dano tem a própria rolagem. Vivo no servidor: vai para o
     * inventário dele, com a primeira glândula se ainda não a recebeu. Morto na hora (inventário esvaziado, na tela de
     * morte) ou fora do servidor: a rolagem cai no chão onde o Caldrax morreu (revisão do PLAN-0007, rodada 1). A
     * glândula garantida cai junto para o morto, que está ali e volta para pegar; para o ausente não cai (outro a
     * pegaria). Nos dois casos a marca não é gasta: a próxima morte com ele vivo entrega. A isca grátis só vai ao vivo
     * (PLAN-0014, rodada 1: no chão, qualquer um a pegava e a marca seguia livre, num ciclo sem fim).
     * Sem jogador nenhum (morto por mob ou comando), ou sem ninguém que passou da contribuição mínima (um tapa e a morte
     * por lava ou lobo), uma rolagem no chão, como o jogo base.
     */
    @Override
    protected void dropFromLootTable(DamageSource fonte, boolean porJogador) {
        if (danoPor.isEmpty()) {
            super.dropFromLootTable(fonte, porJogador);
            return;
        }
        var tabela = level().getServer().reloadableRegistries().getLootTable(getLootTable());
        int primeira = DadosMonstro.de(ID).map(d -> (int) d.numero("glandula_primeira_morte")).orElse(0);
        int iscas = DadosMonstro.de(ID).map(d -> (int) d.numero("isca_primeira_morte")).orElse(0);
        double minima = ConfigServidor.CONTRIBUICAO_MINIMA.get();
        boolean alguem = false;
        for (UUID id : danoPor.keySet()) {
            if (!Regras.contribuiu(danoTotal(id), getMaxHealth(), minima)) {
                continue; // o tapa de amigo não leva rolagem nem gasta a marca da glândula (PLAN-0014)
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
            if (vivo) {
                io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula.entregar(p, primeira);
            } else if (p != null && primeira > 0 && !io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula.recebeu(p)) {
                spawnAtLocation(new ItemStack(io.github.dyegotkrd.vaporescama.maquina.Maquinas.GLANDULA_DE_PRESSAO.get(), primeira));
            }
            // Isca grátis da primeira morte (PLAN-0014): só ao vivo; o morto e o ausente recebem na próxima vitória viva.
            if (vivo) {
                io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula.entregarUmaVez(p,
                        io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula.ISCA_RECEBIDA.get(),
                        new ItemStack(VaporEscama.ISCA_DE_CALDRAX.get(), Math.max(0, iscas)));
            }
        }
        if (!alguem) {
            super.dropFromLootTable(fonte, porJogador);
        }
    }

    /** No inventário do jogador vivo (cheio: aos pés dele); sem ele, no chão onde o Caldrax morreu. */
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
            if (Regras.contribuiu(danoTotal(id), getMaxHealth(), minima)
                    && level().getPlayerByUUID(id) instanceof net.minecraft.server.level.ServerPlayer p) {
                io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.ganhar(p, "chefe:" + ID);
            }
        }
    }

    /**
     * Quem bateu e está no servidor passa a ter o covil como visitado (PLAN-0014, rodada 1): a bússola não aponta para o
     * covil já limpo, mesmo que a luta tenha sido longe do núcleo (o Caldrax arrastado para fora do raio).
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

    /** Marca o covil morto, se ele ainda aponta para este Caldrax (idempotente: a morte e a remoção chamam). */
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
        tag.putBoolean("superaquecimentoUsado", superaquecimentoUsado);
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
        superaquecimentoUsado = tag.getBoolean("superaquecimentoUsado");
        centro = tag.contains("centro") ? net.minecraft.core.BlockPos.of(tag.getLong("centro")) : null;
        covil = tag.contains("covil") ? net.minecraft.core.BlockPos.of(tag.getLong("covil")) : null;
    }

    @Override
    public boolean removeWhenFarAway(double distancia) {
        return false;
    }

    /** O modelo (cerca de 5 blocos de comprimento e de envergadura) passa da caixa de 3: sem isto, asa e cauda somem na borda da tela. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(2.0, 1.0, 2.0);
    }
}
