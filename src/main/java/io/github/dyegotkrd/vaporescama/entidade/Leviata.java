package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.Forma;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import io.github.dyegotkrd.vaporescama.combate.Regras;
import io.github.dyegotkrd.vaporescama.combate.Vetor;
import io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A Leviatã de rio, chefão 4 do tier 2 (PLAN-0034): serpente anfíbia dona de uma lagoa. Todo número vem de
 * {@code monstro/leviata.json}; o de todo chefão está em {@link Chefe}.
 *
 * <p>Corpo: a caixa da entidade é a cabeça com o pescoço; cinco segmentos de corpo são caixas que seguem a trilha que a
 * cabeça deixou ({@link #posicionarPartes}), e o modelo curva pelos mesmos pontos ({@link #curvas}). Ela nada como os
 * aquáticos do PLAN-0029 (navegação que não sai da água, nado do golfinho); não estende {@code MonstroAquatico} porque
 * é {@link Chefe}, e Java tem herança única: as quatro linhas do nado estão repetidas aqui.
 *
 * <p>Terra: sai da água só nos golpes (bote e mergulho) e a cabeça não passa de {@code terra_max} blocos do último ponto
 * em que o corpo tocou a água; parada em terra, volta de ré para a água. Em seco por {@code ticks_seco} (lagoa drenada)
 * some sem drop, e o covil fica morto até o retorno.
 *
 * <p>Golpes: bote (a cabeça vem à praia), chicote (puxa para a água), jato (empurra; atravessa cobertura), mergulho (some,
 * as bolhas correm até a beira mais perto do alvo e ela sai ali com meio corpo em terra) e nuvem de gás (área que fica
 * {@code nuvem_duracao} ticks na posição do alvo, fora das formas de golpe). Partes: barbatana (só com lâmina) e bolsa de
 * gás (só inflada, no aviso do jato e da nuvem, ou com a cabeça em terra).
 */
public class Leviata extends Chefe {
    public static final String ID = "leviata";
    public static final List<String> PARTES = List.of("barbatana", "bolsa_de_gas");
    public static final List<String> ATAQUES = List.of("bote", "chicote", "jato", "mergulho", "nuvem_de_gas");
    public static final List<String> DISPARAVEIS = animacoesDeLuta(ATAQUES, PARTES);
    public static final int SEGMENTOS = 5;
    /**
     * Medidas do modelo (tools/arte/modelos/leviata.py, 16 px = 1 bloco): o primeiro segmento começa 1,25 atrás do
     * centro da cabeça e cada um tem 2 de comprimento. Forma, não balanceamento.
     */
    public static final double CABECA_TRAS = 1.25, SEGMENTO = 2.0;
    public static final String MARCA_BEXIGA = ID + "/bexiga";

    private static final Map<String, EntityDataAccessor<Integer>> ESTAGIOS = new LinkedHashMap<>();

    static {
        for (String p : PARTES) {
            ESTAGIOS.put(p, SynchedEntityData.defineId(Leviata.class, EntityDataSerializers.INT));
        }
    }

    private final ParteMonstro barbatana = new ParteMonstro(this, "barbatana", 1.0f, 1.2f);
    private final ParteMonstro bolsa = new ParteMonstro(this, "bolsa_de_gas", 1.0f, 1.0f);
    private final ParteMonstro[] corpo = new ParteMonstro[SEGMENTOS];
    /** Posições da cabeça, a mais nova primeiro: os segmentos ficam sobre ela. Também no cliente, que curva o modelo. */
    private final ArrayDeque<Vec3> trilha = new ArrayDeque<>();
    private final List<Nuvem> nuvens = new ArrayList<>();
    private Vec3 ultimaAgua;
    private int seco;
    private BlockPos voltando; // resposta "longe": nadando ao centro
    private Player alvoAtual;
    private boolean boteQuebra; // bote contra alvo entocado com a bolsa quebrada: abre caminho
    private Vec3 alvoNuvem, saida, origemMergulho;

    /** Área de gás que fica: centro e o tempo de jogo em que some. */
    public record Nuvem(Vec3 centro, long fim) {}

    public Leviata(EntityType<? extends Leviata> tipo, Level nivel) {
        super(tipo, nivel);
        moveControl = new SmoothSwimmingMoveControl(this, 85, 10, 0.02f, 0.1f, true);
        lookControl = new SmoothSwimmingLookControl(this, 10);
        setPathfindingMalus(PathType.WATER, 0f);
        List<ParteMonstro> caixas = new ArrayList<>(List.of(barbatana, bolsa));
        for (int i = 0; i < SEGMENTOS; i++) {
            corpo[i] = new ParteMonstro(this, "corpo" + (i + 1), 2.0f, 1.5f); // sem vida própria: o golpe vai ao corpo
            caixas.add(corpo[i]);
        }
        definirPartes(caixas.toArray(ParteMonstro[]::new));
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<String> disparaveis() {
        return DISPARAVEIS;
    }

    /** Degrau de um bloco (a beira da praia) e perseguição pela lagoa inteira. */
    public static AttributeSupplier.Builder atributos() {
        return Chefe.atributos().add(Attributes.STEP_HEIGHT, 1.0).add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder dados) {
        super.defineSynchedData(dados);
        ESTAGIOS.values().forEach(e -> dados.define(e, 0));
    }

    @Override
    protected EntityDataAccessor<Integer> estagioDe(String parte) {
        var e = ESTAGIOS.get(parte);
        if (e == null) {
            throw new IllegalArgumentException("sem parte: " + parte);
        }
        return e;
    }

    // ------------------------------------------------------------------ nado (como MonstroAquatico, PLAN-0029)

    @Override
    protected PathNavigation createNavigation(Level nivel) {
        return new WaterBoundPathNavigation(this, nivel);
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean checkSpawnObstruction(LevelReader nivel) {
        return nivel.isUnobstructed(this);
    }

    @Override
    public void travel(Vec3 vetor) {
        if (isEffectiveAi() && isInWater()) {
            moveRelative(getSpeed(), vetor);
            move(MoverType.SELF, getDeltaMovement());
            setDeltaMovement(getDeltaMovement().scale(0.9));
            if (alvoAtual == null) {
                // Sem alvo afunda: o controle de nado soma 0,005 para cima por tick. Os -0,005 do golfinho (98e9ead no
                // MonstroAquatico) deixam -0,0005, que o aiStep zera (abaixo de 0,003) e ela ainda subia 0,1 bloco/s.
                setDeltaMovement(getDeltaMovement().add(0, -0.01, 0));
            }
        } else {
            super.travel(vetor);
        }
    }

    /** O modelo vai até a ponta da cauda, a ~13 blocos da cabeça. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(CABECA_TRAS + SEGMENTO * SEGMENTOS, 2.0, CABECA_TRAS + SEGMENTO * SEGMENTOS);
    }

    // ------------------------------------------------------------------ corpo e partes

    @Override
    protected void posicionarPartes() {
        if (!level().isClientSide()) {
            limitarTerra();
        }
        Vec3 cabeca = position();
        if (trilha.isEmpty() || plano(trilha.peekFirst(), cabeca) > 0.3) {
            trilha.addFirst(cabeca);
            while (trilha.size() > 80) {
                trilha.removeLast();
            }
        }
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw);
        for (int i = 0; i < SEGMENTOS; i++) {
            Vec3 p = naTrilha(CABECA_TRAS + SEGMENTO * i + SEGMENTO / 2, fx, fz);
            corpo[i].setOldPosAndRot();
            corpo[i].setPos(p.x, p.y, p.z);
        }
        // Barbatana no dorso, logo atrás da cabeça e acima dela; bolsa na garganta, à frente da cabeça quando inflada.
        colocar(barbatana, fx, fz, -1.0, 1.5);
        colocar(bolsa, fx, fz, bolsaExposta() ? 1.6 : 0.6, 0.2);
    }

    /**
     * O ponto a {@code dist} blocos da cabeça, medidos pela trilha no plano (o sobe e desce de quem boia na tona não gasta
     * corpo); trilha curta segue reto para trás.
     */
    private Vec3 naTrilha(double dist, double fx, double fz) {
        Vec3 ant = position();
        double resta = dist;
        for (Vec3 p : trilha) {
            double l = plano(ant, p);
            if (l >= resta && l > 1e-6) {
                return ant.add(p.subtract(ant).scale(resta / l));
            }
            resta -= l;
            ant = p;
        }
        return ant.add(-fx * resta, 0, -fz * resta);
    }

    private static double plano(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    /** A cabeça não passa de {@code terra_max} blocos do último ponto em que o corpo tocou a água. */
    private void limitarTerra() {
        if (!cabecaEmTerra()) {
            ultimaAgua = position();
            return;
        }
        if (ultimaAgua == null) {
            return;
        }
        double max = DadosMonstro.de(ID).map(d -> d.numero("terra_max")).orElse(Double.MAX_VALUE);
        double dx = getX() - ultimaAgua.x, dz = getZ() - ultimaAgua.z, h = Math.hypot(dx, dz);
        if (h > max) {
            setPos(ultimaAgua.x + dx / h * max, getY(), ultimaAgua.z + dz / h * max);
            setDeltaMovement(0, getDeltaMovement().y, 0);
        }
    }

    /** A caixa de cada segmento do corpo, da cabeça para a cauda (testes). */
    public ParteMonstro segmento(int i) {
        return corpo[i];
    }

    /**
     * Quanto cada segmento vira em relação ao da frente, em graus de yaw (positivo: para a direita de quem olha para a
     * frente). O renderizador curva os ossos {@code corpo1..5} por aqui.
     */
    public float[] curvas() {
        float[] c = new float[SEGMENTOS];
        float ant = yBodyRot;
        Vec3 frente = position();
        for (int i = 0; i < SEGMENTOS; i++) {
            Vec3 p = corpo[i].position();
            if (p.distanceToSqr(frente) < 1e-4) {
                break;
            }
            float yaw = (float) (Mth.atan2(frente.z - p.z, frente.x - p.x) * Mth.RAD_TO_DEG) - 90f;
            c[i] = Mth.wrapDegrees(yaw - ant);
            ant = yaw;
            frente = p;
        }
        return c;
    }

    /**
     * A cabeça está em terra: fora da água e sem água no bloco dela nem no de baixo. Só "fora da água" não serve: boiando
     * na tona, a caixa sai inteira da água a cada sobe e desce. É a janela da barbatana e da bolsa.
     */
    public boolean cabecaEmTerra() {
        BlockPos b = blockPosition();
        return !isInWaterOrBubble() && !level().getFluidState(b).is(FluidTags.WATER) && !level().getFluidState(b.below()).is(FluidTags.WATER);
    }

    /** Inflada (aviso do jato e da nuvem) ou com a cabeça em terra: só então a bolsa recebe golpe. */
    public boolean bolsaExposta() {
        boolean inflada = maquina.estado() == MaquinaEstadosChefe.Estado.AVISO
                && (maquina.ataque().nome().equals("jato") || maquina.ataque().nome().equals("nuvem_de_gas"));
        return inflada || cabecaEmTerra();
    }

    /** No aviso do mergulho ela some: nenhum golpe a alcança. */
    public boolean submersa() {
        return maquina.estado() == MaquinaEstadosChefe.Estado.AVISO && maquina.ataque().nome().equals("mergulho");
    }

    @Override
    public boolean isInvulnerableTo(DamageSource fonte) {
        return super.isInvulnerableTo(fonte) || submersa() && !fonte.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    /** Bolsa murcha e dentro d'água: o golpe vai ao corpo e a parte não sente. */
    @Override
    public boolean hurtParte(ParteMonstro parte, DamageSource fonte, float dano) {
        if (parte == bolsa && !bolsaExposta()) {
            return level().isClientSide() || isInvulnerableTo(fonte) ? false : hurt(fonte, dano);
        }
        return super.hurtParte(parte, fonte, dano);
    }

    @Override
    protected void aoQuebrar(ParteMonstro parte, DadosMonstro.Criatura d) {
        if (parte == barbatana) {
            soltar(parte, new ItemStack(Leviatas.BARBATANA_DE_LEVIATA.get(), (int) d.numero("barbatanas_quebra")));
        } else {
            soltar(parte, new ItemStack(Leviatas.BOLSA_DE_GAS.get(), (int) d.numero("bolsas_quebra")));
        }
    }

    /** A bexiga de pressão da primeira morte, como o coração da aranha: ao vivo, ou no chão para o morto na hora. */
    @Override
    protected void entregarPrimeiraMorte(Player p, boolean vivo) {
        int n = DadosMonstro.de(ID).map(x -> (int) x.numero("bexiga_primeira_morte")).orElse(0);
        var bexiga = new ItemStack(Leviatas.BEXIGA_DE_PRESSAO.get(), Math.max(0, n));
        if (vivo) {
            MarcaGlandula.entregarUmaVez(p, MARCA_BEXIGA, bexiga);
        } else if (p != null && !bexiga.isEmpty() && !MarcaGlandula.recebeu(p, MARCA_BEXIGA)) {
            spawnAtLocation(bexiga);
        }
    }

    // ------------------------------------------------------------------ escolha e respostas

    @Override
    protected String ataqueAlvoNoAlto() {
        return "jato";
    }

    @Override
    protected String ataqueAlvoEntocado() {
        return "nuvem_de_gas";
    }

    /** O jato erguido até quem está no alto (a linha sobe até dois blocos acima dele). */
    @Override
    protected RegistroAtaque paraAlvoNoAlto(RegistroAtaque a, double dy) {
        if (a.forma() instanceof Forma.Linha l) {
            return com(a, new Forma.Linha(l.comprimento(), l.largura(), Math.max(l.altura(), dy + 2)), a.recuperacao());
        }
        return a;
    }

    /**
     * Alto: o jato erguido. Entocado: para quem nada, todo alvo em terra é "sem caminho", então entocado é quem ela não
     * vê (num buraco, atrás de parede): a nuvem de gás, que entra sem quebrar nada; com a bolsa quebrada, o bote que
     * abre caminho. Fora isso, a tabela.
     */
    @Override
    public RegistroAtaque respostaPara(Player alvo, DadosMonstro.Criatura d) {
        double dy = alvo.getY() - getY();
        RegistroAtaque alto = d.ataques().get(ataqueAlvoNoAlto());
        if (dy >= d.numero("alto_altura") && Math.hypot(alvo.getX() - getX(), alvo.getZ() - getZ()) <= alto.forma().alcance()) {
            return paraAlvoNoAlto(alto, dy);
        }
        if (dy >= d.numero("alto_altura") || distanceTo(alvo) > getAttributeValue(Attributes.FOLLOW_RANGE) || hasLineOfSight(alvo)) {
            return null;
        }
        return d.ataques().get(quebrada("bolsa_de_gas") ? "bote" : ataqueAlvoEntocado());
    }

    /** Sem a bolsa: sem nuvem e sem mergulho (sem controle de flutuação, fica à tona). */
    @Override
    public List<Regras.Opcao> escolha(DadosMonstro.Criatura d) {
        return quebrada("bolsa_de_gas") ? sem(sem(d.escolha(), "nuvem_de_gas"), "mergulho") : d.escolha();
    }

    /** Mergulho e nuvem vão até o alvo; os outros só começam com o alvo já na forma (chega à beira antes). */
    @Override
    protected boolean alcanca(RegistroAtaque a, Player alvo) {
        return a.nome().equals("mergulho") || a.nome().equals("nuvem_de_gas")
                || a.forma().contem(new Vetor(getX(), getY(), getZ()), direcao(alvo), new Vetor(alvo.getX(), alvo.getY() + 0.1, alvo.getZ()));
    }

    /** Persegue pela água e sobe à tona quando o alvo está acima (a navegação de água fica no fundo). */
    @Override
    protected void perseguir(Player alvo, DadosMonstro.Criatura d) {
        super.perseguir(alvo, d);
        if (isInWater() && alvo.getY() > getY() + 0.5) {
            setDeltaMovement(getDeltaMovement().add(0, 0.04, 0));
        }
    }

    /** Quem está na água é o alvo, antes de quem bateu por último. */
    @Override
    protected Player escolherAlvo(DadosMonstro.Criatura d) {
        Player base = super.escolherAlvo(d);
        if (base != null && naAgua(base)) {
            return base;
        }
        Player nadador = null;
        for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(d.numero("distancia_pausa")),
                p -> p.isAlive() && !p.isSpectator() && !p.getAbilities().invulnerable && naAgua(p))) {
            if (nadador == null || distanceToSqr(p) < distanceToSqr(nadador)) {
                nadador = p;
            }
        }
        return nadador != null ? nadador : base;
    }

    /**
     * Nadando, ou num barco na lagoa: o jogo base diz "fora da água" a quem está num barco, e o barco boia com o fundo na
     * tona (água meio bloco abaixo dele). Pergunta 5 do plano.
     */
    private static boolean naAgua(Player p) {
        var v = p.getVehicle();
        return p.isInWater() || v != null && (v.isInWater() || v.level().getFluidState(BlockPos.containing(v.getX(), v.getY() - 0.5, v.getZ())).is(FluidTags.WATER));
    }

    /** O alvo que a luta escolheria agora (testes). */
    public Player alvoDaLuta() {
        return escolherAlvo(DadosMonstro.de(ID).orElseThrow());
    }

    /**
     * Partes quebradas e o alvo na água, lidos do JSON (idempotente). Sem a barbatana, o bote encolhe para
     * {@code bote_sem_barbatana} e a recuperação do chicote multiplica por {@code chicote_recuperacao_sem_barbatana}. Com o
     * alvo na água, a recuperação multiplica por {@code agua_recuperacao_fator}.
     */
    @Override
    protected RegistroAtaque efetivo(RegistroAtaque a, DadosMonstro.Criatura d) {
        RegistroAtaque base = d.ataques().get(a.nome());
        Forma f = a.forma();
        double rec = base.recuperacao();
        if (quebrada("barbatana") && a.nome().equals("bote") && base.forma() instanceof Forma.Linha l) {
            f = new Forma.Linha(d.numero("bote_sem_barbatana"), l.largura(), l.altura());
        }
        if (quebrada("barbatana") && a.nome().equals("chicote")) {
            rec *= d.numero("chicote_recuperacao_sem_barbatana");
        }
        if (alvoAtual != null && naAgua(alvoAtual)) {
            rec *= d.numero("agua_recuperacao_fator");
        }
        return f == a.forma() && (int) rec == a.recuperacao() ? a : com(a, f, (int) rec);
    }

    private static RegistroAtaque com(RegistroAtaque a, Forma f, int recuperacao) {
        return new RegistroAtaque(a.nome(), a.aviso(), a.golpe(), recuperacao, a.janelaInicio(), a.janelaFim(), f, a.dano(), a.pesado());
    }

    /** Começa um ataque já com partes quebradas e alvo na água (público para os testes). */
    @Override
    public void iniciar(RegistroAtaque a) {
        boteQuebra = false;
        saida = null;
        alvoNuvem = null;
        origemMergulho = null;
        super.iniciar(DadosMonstro.de(ID).map(d -> efetivo(a, d)).orElse(a));
    }

    /** Começa um ataque contra {@code alvo} (testes; a luta passa por {@link #ocioso}). */
    public void iniciarContra(RegistroAtaque a, Player alvo) {
        alvoAtual = alvo;
        iniciar(a);
    }

    // ------------------------------------------------------------------ laço

    @Override
    protected void antesDaLuta(DadosMonstro.Criatura d) {
        super.antesDaLuta(d);
        seco = cabecaEmTerra() ? seco + 1 : 0;
        if (seco >= d.numero("ticks_seco")) {
            // Lagoa drenada: some sem drop e o covil fica morto até o retorno (drenar não vira farm, como no PLAN-0029).
            if (level() instanceof ServerLevel s) {
                s.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 20, 1, 0.5, 1, 0.05);
            }
            discard();
            return;
        }
        tickNuvens(d);
    }

    @Override
    protected void ocioso(Player alvo, DadosMonstro.Criatura d) {
        alvoAtual = alvo;
        if (cabecaEmTerra() && ultimaAgua != null) {
            voltarParaAgua(d);
            return;
        }
        if (voltando != null) {
            if (Math.hypot(getX() - voltando.getX() - 0.5, getZ() - voltando.getZ() - 0.5) > 2) {
                if (getNavigation().isDone()) {
                    getNavigation().moveTo(voltando.getX() + 0.5, voltando.getY(), voltando.getZ() + 0.5, 1.0);
                }
                return;
            }
            voltando = null;
        }
        if (alvo == null) {
            getNavigation().stop();
            return;
        }
        if (pausa <= 0) {
            RegistroAtaque resposta = respostaPara(alvo, d);
            if (resposta != null) {
                getLookControl().setLookAt(alvo, 30f, 30f);
                iniciar(resposta);
                boteQuebra = resposta.nome().equals("bote");
                return;
            }
        }
        super.ocioso(alvo, d);
    }

    /** Parada em terra: volta de ré para onde o corpo tocou a água. */
    private void voltarParaAgua(DadosMonstro.Criatura d) {
        getNavigation().stop();
        Vec3 dir = new Vec3(ultimaAgua.x - getX(), 0, ultimaAgua.z - getZ());
        if (dir.lengthSqr() < 1e-4) {
            return;
        }
        dir = dir.normalize().scale(d.numero("velocidade_terra"));
        setDeltaMovement(dir.x, getDeltaMovement().y, dir.z);
    }

    /** A resposta "longe" volta nadando, não por teleporte: o caminho é a lagoa dela. */
    @Override
    protected void voltarAoCentro(BlockPos centro) {
        voltando = centro;
        getNavigation().moveTo(centro.getX() + 0.5, centro.getY(), centro.getZ() + 0.5, 1.0);
    }

    /** Para onde ela está nadando de volta na resposta "longe"; nulo: não está (testes). */
    public BlockPos voltando() {
        return voltando;
    }

    @Override
    protected void aviso(Player alvo, DadosMonstro.Criatura d) {
        getNavigation().stop();
        RegistroAtaque a = maquina.ataque();
        if (alvo != null) {
            alvoAtual = alvo;
            yawGolpe = direcao(alvo);
        }
        virar(yawGolpe);
        if (a.nome().equals("mergulho")) {
            mergulhar(alvo);
            return;
        }
        if (a.nome().equals("nuvem_de_gas") && alvo != null) {
            alvoNuvem = alvo.position();
        }
        if ((a.nome().equals("jato") || a.nome().equals("nuvem_de_gas")) && tickCount % 4 == 0 && level() instanceof ServerLevel s) {
            s.sendParticles(ParticleTypes.CLOUD, bolsa.getX(), bolsa.getY() + 0.5, bolsa.getZ(), 2, 0.2, 0.2, 0.2, 0.02);
        }
    }

    /** Aviso do mergulho: some e as bolhas correm até o ponto de saída, que acompanha o alvo. */
    private void mergulhar(Player alvo) {
        setInvisible(true);
        if (origemMergulho == null) {
            origemMergulho = position();
        }
        if (alvo != null) {
            saida = pontoDeSaida(alvo.position());
        }
        if (saida != null && level() instanceof ServerLevel s) {
            double t = Math.min(1, (maquina.ticksNoEstado() + 1) / (double) maquina.ataque().aviso());
            Vec3 bolhas = origemMergulho.lerp(saida, t);
            double y = superficie(bolhas);
            s.sendParticles(ParticleTypes.BUBBLE, bolhas.x, y - 0.5, bolhas.z, 6, 0.6, 0.2, 0.6, 0.05);
            s.sendParticles(ParticleTypes.SPLASH, bolhas.x, y, bolhas.z, 4, 0.6, 0, 0.6, 0.1);
        }
    }

    /**
     * Onde o mergulho sai: o último ponto com água na linha da Leviatã até {@code alvo}, ou seja a beira mais perto dele
     * nessa direção, com a cabeça na tona; alvo na água: o próprio alvo, na altura dela. Público para os testes.
     */
    public Vec3 pontoDeSaida(Vec3 alvo) {
        Vec3 de = position();
        Vec3 dir = new Vec3(alvo.x - de.x, 0, alvo.z - de.z);
        double dist = dir.length();
        if (dist < 1e-3) {
            return de;
        }
        dir = dir.scale(1 / dist);
        Vec3 ultima = de;
        for (double t = 0.5; t <= dist; t += 0.5) {
            Vec3 p = de.add(dir.scale(t));
            if (!temAgua(p)) {
                return new Vec3(ultima.x, superficie(ultima) - 1, ultima.z); // sai com a cabeça na tona
            }
            ultima = p;
        }
        return new Vec3(alvo.x, de.y, alvo.z);
    }

    private boolean temAgua(Vec3 p) {
        BlockPos b = BlockPos.containing(p.x, getY() + 0.5, p.z);
        return level().getFluidState(b).is(FluidTags.WATER) || level().getFluidState(b.above()).is(FluidTags.WATER);
    }

    /** Altura da superfície da água na coluna de {@code p} (a partir da altura dela). */
    private double superficie(Vec3 p) {
        BlockPos.MutableBlockPos b = BlockPos.containing(p.x, getY(), p.z).mutable();
        for (int i = 0; i < 16 && level().getFluidState(b.above()).is(FluidTags.WATER); i++) {
            b.move(0, 1, 0);
        }
        return b.getY() + 1;
    }

    @Override
    protected void golpe(DadosMonstro.Criatura d) {
        RegistroAtaque a = maquina.ataque();
        virar(yawGolpe);
        switch (a.nome()) {
            case "mergulho" -> {
                if (maquina.ticksNoEstado() == 0) {
                    emergir();
                }
                avancar(d);
            }
            case "bote" -> {
                avancar(d);
                if (boteQuebra) {
                    quebrarAFrente(d);
                }
            }
            default -> getNavigation().stop();
        }
        if (a.nome().equals("nuvem_de_gas")) {
            if (maquina.ticksNoEstado() == a.janelaInicio()) {
                soltarNuvem(a, d);
            }
            return; // a nuvem não é forma de golpe: o dano é dela, por segundo
        }
        if (maquina.janelaAtiva()) {
            if (a.nome().equals("jato")) {
                rastro(ParticleTypes.SPLASH, ((Forma.Linha) a.forma()).comprimento(), 1.0);
            }
            aplicarGolpe(efetivo(a, d), d);
        }
    }

    /** Fim do mergulho: aparece no ponto de saída, virada para o alvo, e a trilha recomeça ali. */
    private void emergir() {
        setInvisible(false);
        if (saida != null) {
            getNavigation().stop();
            teleportTo(saida.x, saida.y, saida.z);
            trilha.clear(); // o corpo sai da água atrás da cabeça, na direção de onde ela olha
        }
    }

    /** Bote e saída do mergulho: a cabeça avança rente ao chão; {@link #limitarTerra} segura o quanto sobe à praia. */
    private void avancar(DadosMonstro.Criatura d) {
        getNavigation().stop();
        float r = yawGolpe * Mth.DEG_TO_RAD;
        double v = d.numero("bote_velocidade");
        // Na água, sobe junto: a navegação de água a deixa no fundo, e a cabeça precisa passar da beira da praia.
        setDeltaMovement(-Mth.sin(r) * v, isInWater() ? Math.max(getDeltaMovement().y, 0.35) : getDeltaMovement().y, Mth.cos(r) * v);
    }

    /** Chicote puxa para a água (na direção dela); jato empurra para trás. */
    @Override
    protected void aoAtingir(Player p, RegistroAtaque a, DadosMonstro.Criatura d) {
        double forca = a.nome().equals("chicote") ? -d.numero("chicote_puxao") : a.nome().equals("jato") ? d.numero("jato_empurrao") : 0;
        if (forca == 0) {
            return;
        }
        Vec3 dir = new Vec3(p.getX() - getX(), 0, p.getZ() - getZ()).normalize().scale(forca);
        p.setDeltaMovement(dir.x, 0.3, dir.z);
        p.hurtMarked = true; // sem isto o cliente, que move o jogador, não recebe a velocidade
    }

    @Override
    protected void aoMudar(String anim, MaquinaEstadosChefe.Estado antes, RegistroAtaque ataqueAntes, DadosMonstro.Criatura d) {
        if (maquina.estado() != MaquinaEstadosChefe.Estado.AVISO && isInvisible()) {
            setInvisible(false); // o mergulho nunca deixa a Leviatã invisível fora do aviso
        }
        super.aoMudar(anim, antes, ataqueAntes, d);
    }

    // ------------------------------------------------------------------ nuvem de gás

    /** A nuvem: área parada na posição do alvo, com uma {@link AreaEffectCloud} sem efeito só para se ver. */
    private void soltarNuvem(RegistroAtaque a, DadosMonstro.Criatura d) {
        Vec3 c = alvoNuvem != null ? alvoNuvem : alvoAtual != null ? alvoAtual.position() : null;
        if (c == null) {
            return;
        }
        int duracao = (int) d.numero("nuvem_duracao");
        nuvens.add(new Nuvem(c, level().getGameTime() + duracao));
        AreaEffectCloud visivel = new AreaEffectCloud(level(), c.x, c.y, c.z);
        visivel.setRadius((float) d.numero("nuvem_raio"));
        visivel.setDuration(duracao);
        visivel.setWaitTime(0);
        visivel.setRadiusPerTick(0);
        visivel.setParticle(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0xFF8FA36B));
        visivel.setOwner(this);
        level().addFreshEntity(visivel);
    }

    /**
     * A cada segundo, quem está a até {@code nuvem_raio} do centro de uma nuvem leva o dano do ataque {@code nuvem_de_gas}
     * e lentidão. Dano mágico, sem causador: o gás não se bloqueia com escudo, atravessa armadura e entra em buraco (a
     * distância não olha parede). Não quebra bloco nem parte.
     */
    private void tickNuvens(DadosMonstro.Criatura d) {
        long agora = level().getGameTime();
        nuvens.removeIf(n -> agora >= n.fim());
        if (nuvens.isEmpty() || agora % 20 != 0) {
            return;
        }
        double r = d.numero("nuvem_raio");
        float dano = (float) d.ataques().get("nuvem_de_gas").dano();
        for (Nuvem n : nuvens) {
            for (Player p : level().getEntitiesOfClass(Player.class, new AABB(n.centro(), n.centro()).inflate(r),
                    p -> p.isAlive() && !p.isSpectator() && !p.getAbilities().invulnerable && p.position().distanceToSqr(n.centro()) <= r * r)) {
                p.hurt(damageSources().magic(), dano);
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, (int) d.numero("nuvem_lentidao_ticks"),
                        (int) d.numero("nuvem_lentidao_nivel")), this);
            }
        }
    }

    /** As nuvens de gás no ar agora (testes). */
    public List<Nuvem> nuvens() {
        return List.copyOf(nuvens);
    }
}
