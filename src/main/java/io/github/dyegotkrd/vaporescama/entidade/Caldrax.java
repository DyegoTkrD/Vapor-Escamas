package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.ConfigServidor;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosChefe;
import io.github.dyegotkrd.vaporescama.combate.Forma;
import io.github.dyegotkrd.vaporescama.combate.Golpe;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.combate.Parte;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import io.github.dyegotkrd.vaporescama.combate.Regras;
import io.github.dyegotkrd.vaporescama.combate.Vetor;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.entity.PartEntity;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * O Caldrax lutável (PLAN-0003). O servidor decide tudo por tempo e forma ({@link MaquinaEstadosChefe}, {@link Forma});
 * a animação só acompanha (Arquitetura, invariante 1). Todo número vem de {@code data/vaporescama/chefe/caldrax.json}.
 */
public class Caldrax extends PathfinderMob implements GeoEntity {
    public static final String ID = "caldrax";
    public static final String CONTROLADOR = "principal";
    /** Toda animação além do idle e do walk: a luta dispara estas; o comando de depuração também. */
    public static final List<String> DISPARAVEIS = List.of(
            "telegraph.investida", "attack.investida", "recover.investida",
            "telegraph.cauda", "attack.cauda", "recover.cauda",
            "telegraph.jato", "attack.jato", "recover.jato",
            "telegraph.superaquecimento", "attack.superaquecimento",
            "stagger", "break.chifre", "break.cauda", "death");
    /** Estágio sincronizado que marca parte quebrada (o renderizador troca a parte pelo toco). */
    public static final int QUEBRADA = 99;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final EntityDataAccessor<Integer> ESTAGIO_CHIFRE = SynchedEntityData.defineId(Caldrax.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ESTAGIO_CAUDA = SynchedEntityData.defineId(Caldrax.class, EntityDataSerializers.INT);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final CaldraxParte cabeca = new CaldraxParte(this, "cabeca", 1.4f, 0.9f);
    private final CaldraxParte chifre = new CaldraxParte(this, "chifre", 0.9f, 0.9f);
    private final CaldraxParte cauda = new CaldraxParte(this, "cauda", 1.4f, 1.0f);
    private final CaldraxParte[] partesEntidade = {cabeca, chifre, cauda};

    private final MaquinaEstadosChefe maquina = new MaquinaEstadosChefe();
    private final Map<String, Parte> partes = new HashMap<>();
    private final Map<UUID, double[]> danoPor = new HashMap<>(); // jogador → {dano recente, tick}
    private final Deque<String> ultimos = new ArrayDeque<>();
    private final Set<UUID> atingidos = new HashSet<>();
    private final Random acaso = new Random();
    /** Dano que tirou vida de fato, por jogador, na luta inteira: decide quem contribuiu para o drop (PLAN-0014). */
    private final Map<UUID, Double> danoTotal = new HashMap<>();
    /** Tempo de jogo do primeiro golpe de jogador; −1: ninguém bateu. A vida reconta até {@code vida_janela_golpe} depois. */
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
    private int pausa;
    private float yawGolpe;
    private CompoundTag partesSalvas;
    private net.minecraft.core.BlockPos centro; // para onde volta quando o alvo foge (Fase 7); padrão: onde nasceu
    private net.minecraft.core.BlockPos covil; // centro do covil (PLAN-0007); nulo: nascido por ovo ou comando, não volta
    private int ticksFora;
    /** Barra de chefão: o servidor sempre manda; o cliente só desenha com a opção barraDeVida ligada (GDD, D4). */
    private final ServerBossEvent barra = new ServerBossEvent(Component.translatable("entity.vaporescama." + ID),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);

    public Caldrax(EntityType<? extends Caldrax> tipo, Level nivel) {
        super(tipo, nivel);
        setPersistenceRequired();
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

    public int estagio(String parte) {
        return entityData.get(parte.equals("chifre") ? ESTAGIO_CHIFRE : ESTAGIO_CAUDA);
    }

    public MaquinaEstadosChefe maquina() {
        return maquina;
    }

    public Parte parte(String nome) {
        return partes.get(nome);
    }

    public CaldraxParte parteEntidade(String nome) {
        for (CaldraxParte p : partesEntidade) {
            if (p.nome.equals(nome)) {
                return p;
            }
        }
        throw new IllegalArgumentException(nome);
    }

    // ------------------------------------------------------------------ multiparte

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return partesEntidade;
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        for (int i = 0; i < partesEntidade.length; i++) {
            partesEntidade[i].setId(id + i + 1);
        }
    }

    /** Caixas das partes posicionadas pelo estado: o servidor não sabe a pose da animação (decisão do plano). */
    private void posicionarPartes() {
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

    private void colocar(CaldraxParte p, double fx, double fz, double frente, double cima) {
        p.setOldPosAndRot();
        p.setPos(getX() + fx * frente, getY() + cima, getZ() + fz * frente);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        posicionarPartes();
    }

    // ------------------------------------------------------------------ luta

    private void aplicarDados(DadosChefe.Chefe d) {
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
        // Vida em grupo (PLAN-0014): reconta a cada vida_recontagem ticks enquanto ninguém bateu e até vida_janela_golpe
        // ticks depois do primeiro golpe de jogador; depois fixa. Depois do golpe só sobe: sair do raio não baixa a vida.
        long agora = level().getGameTime();
        boolean aberta = primeiroGolpe < 0 || agora - primeiroGolpe <= d.numero("vida_janela_golpe");
        if (vidaFator == 0 || (aberta && agora >= proximaContagem)) {
            proximaContagem = agora + (long) d.numero("vida_recontagem");
            if (aberta) {
                double vida = Regras.vidaParaJogadores(d.vida(), Math.max(1, jogadoresNaLuta(d)), d.numero("fator_por_jogador"));
                if (primeiroGolpe >= 0) {
                    vida = Math.max(vida, getMaxHealth());
                }
                float fracao = getHealth() / getMaxHealth(); // 1 ao nascer; mantém o dano levado
                getAttribute(Attributes.MAX_HEALTH).setBaseValue(vida);
                setHealth(getMaxHealth() * fracao);
            }
            vidaFator = getMaxHealth() / d.vida();
            partes.values().forEach(p -> p.escalar(vidaFator));
        }
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(d.numero("velocidade"));
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0); // chefão não é empurrado: mecânica, não balanceamento
    }

    /** Jogadores que contam para a vida: vivos, nem criativo nem espectador; no raio do covil, ou sem covil a 32 blocos (PLAN-0003). */
    private int jogadoresNaLuta(DadosChefe.Chefe d) {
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

    @Override
    protected void customServerAiStep() {
        var dados = DadosChefe.de(ID);
        if (dados.isEmpty()) {
            return; // o erro já está no log (DadosChefe)
        }
        DadosChefe.Chefe d = dados.get();
        aplicarDados(d);
        barra.setProgress(getHealth() / getMaxHealth());
        Player maisPerto = level().getNearestPlayer(this, -1);
        respostaLonge(d, maisPerto == null || maisPerto.isSpectator() ? Double.MAX_VALUE : distanceTo(maisPerto));
        if (covil != null) {
            respostaFora(d, position().distanceTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(covil)));
        }
        Player alvo = escolherAlvo(d);

        MaquinaEstadosChefe.Estado antes = maquina.estado();
        RegistroAtaque ataqueAntes = maquina.ataque();
        String anim = maquina.tick();
        if (anim != null) {
            aoMudar(anim, antes, ataqueAntes, d);
        }

        switch (maquina.estado()) {
            case OCIOSO -> ocioso(alvo, d);
            case AVISO -> {
                getNavigation().stop();
                if (maquina.ataque().nome().equals("jato") && tickCount % 4 == 0 && level() instanceof ServerLevel s) {
                    // as válvulas do dorso cospem fumaça enquanto a pressão sobe
                    s.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 2.4, getZ(), 3, 0.4, 0.1, 0.4, 0.02);
                }
                boolean cauda = maquina.ataque().nome().equals("cauda");
                // Nos últimos cauda_travar_aviso ticks do aviso a mira congela: quem sai do arco aí escapa (PLAN-0014, rodada 1).
                boolean travada = cauda && maquina.ataque().aviso() - maquina.ticksNoEstado() <= d.numero("cauda_travar_aviso");
                if (alvo != null && !travada) {
                    yawGolpe = (float) (Mth.atan2(alvo.getZ() - getZ(), alvo.getX() - getX()) * Mth.RAD_TO_DEG) - 90f;
                    if (cauda) {
                        // A varrida tem a fresta na frente: no aviso ele vira o flanco para o alvo, e quem provocou leva (PLAN-0014).
                        yawGolpe += (float) d.numero("cauda_desvio_aviso");
                    }
                }
                virar(yawGolpe);
            }
            case GOLPE -> {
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
            case RECUPERACAO, TOMBO -> getNavigation().stop();
        }
    }

    private void ocioso(Player alvo, DadosChefe.Chefe d) {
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
    public RegistroAtaque respostaPara(Player alvo, DadosChefe.Chefe d) {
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
    public int quebrarAFrente(DadosChefe.Chefe d) {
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
    public void respostaLonge(DadosChefe.Chefe d, double distanciaMaisPerto) {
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
    public void respostaFora(DadosChefe.Chefe d, double distanciaDoCentro) {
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
    public void iniciar(RegistroAtaque a) {
        investidaQuebra = false;
        String anim = maquina.iniciar(a);
        if (anim != null) {
            ultimos.addLast(a.nome());
            while (ultimos.size() > 2) {
                ultimos.removeFirst();
            }
            yawGolpe = getYRot();
            getNavigation().stop();
            disparar(anim);
        }
    }

    private void aoMudar(String anim, MaquinaEstadosChefe.Estado antes, RegistroAtaque ataqueAntes, DadosChefe.Chefe d) {
        if (maquina.estado() == MaquinaEstadosChefe.Estado.GOLPE) {
            atingidos.clear();
        }
        // Superaquecimento que não foi interrompido: explode e cai num tombo curto (resposta do Dyego, 2026-11-15).
        if (antes == MaquinaEstadosChefe.Estado.GOLPE && ataqueAntes != null && ataqueAntes.nome().equals("superaquecimento")) {
            disparar(tombar((int) d.numero("tombo_curto"), d));
            return;
        }
        if (maquina.estado() == MaquinaEstadosChefe.Estado.OCIOSO) {
            pausa = (int) d.numero("pausa_entre_ataques");
        }
        disparar(anim);
    }

    /** Tomba por {@code duracao} ticks; a cabeça só volta a acumular tombo {@code tombo_imunidade} ticks depois do fim. */
    private String tombar(int duracao, DadosChefe.Chefe d) {
        imuneTomboAte = level().getGameTime() + duracao + (long) d.numero("tombo_imunidade");
        return maquina.tombar(duracao);
    }

    private void disparar(String anim) {
        if (!anim.equals("idle")) {
            triggerAnim(CONTROLADOR, anim);
        }
    }

    private void virar(float yaw) {
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    /** Fixa para onde o golpe vai (testes). */
    public void mirar(float yaw) {
        yawGolpe = yaw;
        virar(yaw);
    }

    /** O ataque com os efeitos das partes quebradas (GDD, seção 7). */
    private RegistroAtaque efetivo(RegistroAtaque a, DadosChefe.Chefe d) {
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

    /** O ataque como está agora, com partes quebradas (testes). */
    public RegistroAtaque ataqueEfetivo(String nome) {
        var d = DadosChefe.de(ID).orElseThrow();
        aplicarDados(d);
        return efetivo(d.ataques().get(nome), d);
    }

    /** Dano a quem está na forma, uma vez por golpe. Golpe pesado desativa o escudo, como o Warden. */
    public void aplicarGolpe(RegistroAtaque a, DadosChefe.Chefe d) {
        Vetor origem = new Vetor(getX(), getY(), getZ());
        for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(12), Player::isAlive)) {
            if (p.isSpectator() || p.getAbilities().invulnerable || atingidos.contains(p.getUUID())
                    || io.github.dyegotkrd.vaporescama.jogador.Esquiva.ativa(p)) {
                continue; // quem esquiva não entra em atingidos: se a esquiva acaba dentro da janela, o golpe ainda pega
            }
            if (!a.forma().contem(origem, yawGolpe, new Vetor(p.getX(), p.getY() + 0.1, p.getZ()))) {
                continue;
            }
            atingidos.add(p.getUUID());
            if (a.pesado() && p.isBlocking()) {
                p.disableShield();
                p.getCooldowns().addCooldown(net.minecraft.world.item.Items.SHIELD, (int) d.numero("escudo_desativado"));
            }
            // Jato e superaquecimento são dano de vapor (PLAN-0009): a proteção térmica reduz; os outros golpes são ataque de mob.
            boolean vapor = a.nome().equals("jato") || a.nome().equals("superaquecimento");
            p.hurt(vapor ? damageSources().source(io.github.dyegotkrd.vaporescama.equipamento.Habilidades.VAPOR, this)
                    : damageSources().mobAttack(this), (float) a.dano());
        }
    }

    private Player escolherAlvo(DadosChefe.Chefe d) {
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
                if (primeiroGolpe < 0) {
                    primeiroGolpe = level().getGameTime();
                }
                double[] reg = danoPor.computeIfAbsent(p.getUUID(), k -> new double[2]);
                long agora = level().getGameTime();
                double janela = DadosChefe.de(ID).map(d -> d.numero("janela_alvo")).orElse(0.0);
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
        }
    }

    /** Dano total que o jogador tirou na luta (testes). */
    public double danoTotal(UUID id) {
        return danoTotal.getOrDefault(id, 0.0);
    }

    public long primeiroGolpe() {
        return primeiroGolpe;
    }

    public double vidaFator() {
        return vidaFator;
    }

    /** Golpe numa parte: decide parte, tombo e ricochete; o corpo leva o dano que sobra. */
    public boolean hurtParte(CaldraxParte parte, DamageSource fonte, float dano) {
        if (level().isClientSide() || isInvulnerableTo(fonte)) {
            return false;
        }
        var dados = DadosChefe.de(ID);
        if (dados.isEmpty()) {
            return hurt(fonte, dano);
        }
        DadosChefe.Chefe d = dados.get();
        aplicarDados(d);
        if (invulnerableTime > 10) {
            return hurt(fonte, dano); // dentro da invulnerabilidade do corpo, a parte também não sente o golpe
        }
        boolean jogador = fonte.getEntity() instanceof Player;
        float limitado = (float) Regras.comTeto(dano, getMaxHealth(), ConfigServidor.TETO_DANO_CHEFE.get());
        if (parte.nome.equals("cabeca")) {
            boolean superaquecendo = maquina.estado() == MaquinaEstadosChefe.Estado.AVISO
                    && maquina.ataque().nome().equals("superaquecimento");
            if (jogador && superaquecendo) {
                // A resposta ao superaquecimento derruba sempre, mesmo na imunidade: é a saída que o jogo ensina.
                acumuloCabeca = 0;
                disparar(tombar((int) d.numero("tombo_duracao"), d));
            } else if (jogador && maquina.estado() != MaquinaEstadosChefe.Estado.TOMBO && level().getGameTime() >= imuneTomboAte) {
                // atordoar (PLAN-0009): a arma com a habilidade acumula o dano vezes o fator, só no golpe direto (flecha não).
                double fator = fonte.getEntity() instanceof Player p && fonte.getDirectEntity() == p
                        ? Equipamento.de(p.getMainHandItem()).map(e -> e.habilidades().valor("atordoar", "fator")).orElse(1.0) : 1;
                acumuloCabeca += limitado * fator;
                if (acumuloCabeca >= d.numero("tombo_dano_cabeca")) {
                    acumuloCabeca = 0;
                    disparar(tombar((int) d.numero("tombo_duracao"), d));
                }
            }
            return hurt(fonte, dano);
        }
        Parte p = partes.get(parte.nome);
        if (p == null) {
            return hurt(fonte, dano);
        }
        // O teto vale também para a parte: netherite não arranca o chifre de um golpe só.
        Parte.Resultado r = p.receber(golpe(fonte, limitado));
        sincronizarEstagio(parte.nome, p);
        if (r == Parte.Resultado.RICOCHETE) {
            if (level() instanceof ServerLevel s) {
                s.sendParticles(ParticleTypes.CRIT, parte.getX(), parte.getY() + 0.5, parte.getZ(), 8, 0.2, 0.2, 0.2, 0.2);
            }
            // shortcut: som de metal provisório do jogo base; som próprio na TASK-0011
            level().playSound(null, parte.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.5f, 1.6f);
            return hurt(fonte, (float) Regras.ricochete(dano, d.numero("fracao_ricochete")));
        }
        if (r == Parte.Resultado.QUEBROU) {
            quebrar(parte, d);
        }
        return hurt(fonte, dano);
    }

    private void quebrar(CaldraxParte parte, DadosChefe.Chefe d) {
        disparar("break." + parte.nome);
        level().playSound(null, parte.blockPosition(), SoundEvents.ITEM_BREAK, SoundSource.HOSTILE, 1.5f, 0.6f);
        // A parte cai na hora da quebra: o chifre incandescente só existe quebrando o chifre (GDD, seção 7).
        // A cauda solta a ponta (cabeça do martelo, PLAN-0009) junto das escamas.
        List<ItemStack> drops = parte.nome.equals("chifre")
                ? List.of(new ItemStack(VaporEscama.CHIFRE_INCANDESCENTE.get()))
                : List.of(new ItemStack(VaporEscama.ESCAMA_TERMICA.get(), (int) d.numero("escamas_quebra_cauda")),
                        new ItemStack(VaporEscama.PONTA_DE_CAUDA.get(), (int) d.numero("pontas_quebra_cauda")));
        for (ItemStack drop : drops) {
            if (!drop.isEmpty()) {
                spawnAtLocation(drop, (float) (parte.getY() - getY()));
            }
        }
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

    public boolean quebrada(String nome) {
        Parte p = partes.get(nome);
        return p != null && p.quebrada();
    }

    private void sincronizarEstagio(String nome, Parte p) {
        entityData.set(nome.equals("chifre") ? ESTAGIO_CHIFRE : ESTAGIO_CAUDA, p.quebrada() ? QUEBRADA : p.estagio());
    }

    /** O golpe como a parte o recebe: tipo pelas tags vaporescama:laminas e martelos, corte pelo data map vaporescama:equipamento (público para os testes). */
    public static Golpe golpe(DamageSource fonte, float dano) {
        boolean jogador = fonte.getEntity() instanceof Player;
        if (fonte.getDirectEntity() instanceof Projectile) {
            return new Golpe(dano, jogador, Golpe.Tipo.BALA, 0);
        }
        if (!(fonte.getEntity() instanceof Player p)) {
            return new Golpe(dano, false, Golpe.Tipo.OUTRO, 0);
        }
        ItemStack arma = p.getMainHandItem();
        // Por tag (PLAN-0009): arma de outro mod entra por dado; fora das duas tags é OUTRO.
        Golpe.Tipo tipo = arma.is(Equipamento.LAMINAS) ? Golpe.Tipo.LAMINA
                : arma.is(Equipamento.MARTELOS) ? Golpe.Tipo.MARTELO : Golpe.Tipo.OUTRO;
        return new Golpe(dano, true, tipo, Equipamento.corte(arma));
    }

    @Override
    public void startSeenByPlayer(ServerPlayer jogador) {
        super.startSeenByPlayer(jogador);
        barra.addPlayer(jogador);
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
        int primeira = DadosChefe.de(ID).map(d -> (int) d.numero("glandula_primeira_morte")).orElse(0);
        int iscas = DadosChefe.de(ID).map(d -> (int) d.numero("isca_primeira_morte")).orElse(0);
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
    private static final int DURACAO_MORTE = 40;

    @Override
    public void die(DamageSource fonte) {
        super.die(fonte);
        liberarCovil();
        marcarCovilVisitado();
        if (!level().isClientSide()) {
            getNavigation().stop();
            triggerAnim(CONTROLADOR, "death");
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
        super.remove(motivo);
    }

    /** Marca o covil morto, se ele ainda aponta para este Caldrax (idempotente: a morte e a remoção chamam). */
    private void liberarCovil() {
        if (covil != null && level() instanceof ServerLevel s) {
            io.github.dyegotkrd.vaporescama.covil.RegistroCovis.de(s).morreu(covil, s.getGameTime(), getUUID());
        }
    }

    @Override
    protected void tickDeath() {
        if (++deathTime >= DURACAO_MORTE && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60); // fumaça de morte do jogo base
            remove(RemovalReason.KILLED);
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
        CompoundTag p = new CompoundTag();
        partes.forEach((nome, parte) -> p.putDouble(nome, parte.vida()));
        tag.put("partes", p);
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
        partesSalvas = tag.getCompound("partes");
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

    // ------------------------------------------------------------------ animação

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controladores) {
        var controlador = new AnimationController<>(this, CONTROLADOR, 4,
                estado -> estado.setAndContinue(estado.isMoving() ? WALK : IDLE));
        for (String nome : DISPARAVEIS) {
            // DEFAULT: vale o "loop" do .animation.json (death segura); fonte única do tipo de loop.
            controlador.triggerableAnim(nome, RawAnimation.begin().then(nome, Animation.LoopType.DEFAULT));
        }
        controladores.add(controlador);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
