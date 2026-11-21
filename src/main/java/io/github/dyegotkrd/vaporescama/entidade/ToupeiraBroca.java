package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.Forma;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import io.github.dyegotkrd.vaporescama.combate.Regras;
import io.github.dyegotkrd.vaporescama.combate.Vetor;
import io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula;
import io.github.dyegotkrd.vaporescama.som.Sons;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;

/**
 * A Toupeira-broca, chefão opcional do tier 2 (PLAN-0036). Todo número vem de {@code monstro/toupeira_broca.json}; o que é
 * de todo chefão está em {@link Chefe}.
 *
 * <p><b>Enterrada é estado, não edição do mundo</b> (decisão do plano): invisível, sem colisão ({@code noPhysics}), sem
 * gravidade, sem levar dano nem ser alvo, com as caixas das partes abaixo do piso; ela anda na altura do piso, atravessando
 * bloco, presa ao {@code raio_covil}, e o que se vê é o rastro (terra, brilho e tremor) na posição dela. A barra de vida
 * segue no ar. Nenhum bloco muda. Ela se enterra no aviso da emersão, do túnel (com a broca inteira) e do desabamento, e
 * quando o alvo passa de {@code enterrar_distancia}: aí anda enterrada até ele e emerge. Fica enterrada no máximo
 * {@code enterrada_max} ticks seguidos (menos sem as garras).
 *
 * <p>Golpes: emersão (sai no ponto travado, joga para cima), broca (linha à frente; a broca girando ricocheteia),
 * patada (arco frontal), túnel (linha longa sob o piso; sem a broca vira investida na superfície) e desabamento (uma caixa
 * por jogador, onde ele estava no começo do aviso). Partes: {@code broca} (só sente parada, na recuperação e no tombo) e
 * {@code garras}.
 */
public class ToupeiraBroca extends Chefe {
    public static final String ID = "toupeira_broca";
    public static final List<String> PARTES = List.of("broca", "garras");
    public static final List<String> ATAQUES = List.of("emersao", "broca", "patada", "tunel", "desabamento");
    private static final Set<String> ENTERRADOS = Set.of("emersao", "tunel", "desabamento");
    /** Toda animação além do idle e do walk: a investida é o túnel na superfície, sem a broca; {@code enterrar} é o mergulho. */
    public static final List<String> DISPARAVEIS;

    static {
        List<String> l = new ArrayList<>(animacoesDeLuta(ATAQUES, PARTES));
        l.addAll(List.of("telegraph.investida", "attack.investida", "recover.investida", "enterrar", "stagger"));
        DISPARAVEIS = List.copyOf(l);
    }

    /** Sincronizado: o cliente não desenha a toupeira enterrada (depois do mergulho). */
    private static final EntityDataAccessor<Boolean> OCULTA = SynchedEntityData.defineId(ToupeiraBroca.class, EntityDataSerializers.BOOLEAN);
    private static final Map<String, EntityDataAccessor<Integer>> ESTAGIOS = new LinkedHashMap<>();

    static {
        for (String p : PARTES) {
            ESTAGIOS.put(p, SynchedEntityData.defineId(ToupeiraBroca.class, EntityDataSerializers.INT));
        }
    }

    private final Map<String, ParteMonstro> caixas = new LinkedHashMap<>();
    private boolean enterrada;
    private int ticksEnterrada;
    private Vec3 pontoTravado; // onde a emersão sai: o rastro até a trava
    private final List<Vec3> pontosDesabamento = new ArrayList<>();

    public ToupeiraBroca(EntityType<? extends ToupeiraBroca> tipo, Level nivel) {
        super(tipo, nivel);
        // Medidas do modelo (tools/arte/modelos/toupeira_broca.py): a broca no focinho, de 3,4 a 4,9 à frente e de 1 a 2 de
        // altura; as garras (o par é uma parte) sob a cabeça, de 1,6 a 3,6 à frente, ±1,6 de lado e até 0,9 de altura.
        caixas.put("broca", new ParteMonstro(this, "broca", 1.2f, 1.0f));
        caixas.put("garras", new ParteMonstro(this, "garras", 3.2f, 1.0f));
        definirPartes(caixas.values().toArray(ParteMonstro[]::new));
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<String> disparaveis() {
        return DISPARAVEIS;
    }

    /** Degrau de um bloco e perseguição pela arena inteira, como a aranha. */
    public static AttributeSupplier.Builder atributos() {
        return Chefe.atributos().add(Attributes.STEP_HEIGHT, 1.0).add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder dados) {
        super.defineSynchedData(dados);
        dados.define(OCULTA, false);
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

    // ------------------------------------------------------------------ enterrada

    public boolean enterrada() {
        return enterrada;
    }

    /** Ticks seguidos enterrada (testes). */
    public int ticksEnterrada() {
        return ticksEnterrada;
    }

    /** Teto do tempo enterrada: menor sem as garras (ela fica mais tempo em cima). */
    public int enterradaMax(DadosMonstro.Criatura d) {
        return (int) d.numero(quebrada("garras") ? "enterrada_max_sem_garras" : "enterrada_max");
    }

    @Override
    public boolean isInvisible() {
        return super.isInvisible() || entityData.get(OCULTA);
    }

    /** Enterrada não leva dano (nem do golpe, nem da parte, nem do bloco); o /kill e o vazio passam. */
    @Override
    public boolean isInvulnerableTo(DamageSource fonte) {
        return enterrada && !fonte.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(fonte);
    }

    /** Antes do {@code Chefe.hurt}, que contaria o golpe para a escolha de alvo e a lista de quem bateu. */
    @Override
    public boolean hurt(DamageSource fonte, float dano) {
        return !(enterrada && !fonte.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) && super.hurt(fonte, dano);
    }

    @Override
    public boolean isAttackable() {
        return !enterrada && super.isAttackable();
    }

    @Override
    public boolean isPickable() {
        return !enterrada && super.isPickable();
    }

    /** Mob nenhum a escolhe como alvo enterrada. */
    @Override
    public boolean canBeSeenAsEnemy() {
        return !enterrada && super.canBeSeenAsEnemy();
    }

    @Override
    public boolean isPushable() {
        return !enterrada && super.isPushable();
    }

    /** Enterrada não empurra quem pisa em cima (o empurrão a denunciaria). */
    @Override
    protected void pushEntities() {
        if (!enterrada) {
            super.pushEntities();
        }
    }

    /** Toupeira não sufoca: a emersão contra quem se entoca a deixa com o corpo dentro do bloco. */
    @Override
    public boolean isInWall() {
        return false;
    }

    /** Some no chão: sem colisão nem gravidade, parada (ela anda por {@link #mover}). Público para os testes. */
    public void enterrar() {
        enterrada = true;
        ticksEnterrada = 0;
        noPhysics = true;
        setNoGravity(true);
        setDeltaMovement(Vec3.ZERO);
        getNavigation().stop();
    }

    /** Sai do chão no lugar livre mais perto de {@code ponto} ({@link #saida}). */
    private void sair(Vec3 ponto, DadosMonstro.Criatura d) {
        Vec3 s = saida(ponto, d);
        setPos(s.x, s.y, s.z);
        enterrada = false;
        ticksEnterrada = 0;
        entityData.set(OCULTA, false);
        noPhysics = false;
        setNoGravity(false);
        if (level() instanceof ServerLevel nivel) {
            var bloco = level().getBlockState(BlockPos.containing(s.x, s.y - 0.5, s.z));
            if (!bloco.isAir()) {
                nivel.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, bloco), s.x, s.y + 0.2, s.z, 40, 1.4, 0.3, 1.4, 0.2);
            }
        }
    }

    /**
     * Piso válido em (x, z) perto da altura {@code y}: bloco firme embaixo e dois livres em cima. Procura a partir de
     * {@code y} para os dois lados, até 4 abaixo e 3 acima; vazio se não há.
     */
    private OptionalDouble piso(double x, double z, double y) {
        int base = Mth.floor(y);
        var pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 8; i++) {
            int dy = i % 2 == 0 ? -i / 2 : (i + 1) / 2; // 0, 1, -1, 2, -2, 3, -3, -4
            if (dy > 3) {
                dy = -4;
            }
            pos.set(Mth.floor(x), base + dy, Mth.floor(z));
            BlockPos abaixo = pos.below();
            if (level().getBlockState(pos).getCollisionShape(level(), pos).isEmpty()
                    && level().getBlockState(pos.above()).getCollisionShape(level(), pos.above()).isEmpty()
                    && level().getBlockState(abaixo).isFaceSturdy(level(), abaixo, Direction.UP)) {
                return OptionalDouble.of(base + dy);
            }
        }
        return OptionalDouble.empty();
    }

    /**
     * Onde ela sai: o lugar com piso mais perto de {@code ponto} (em anéis de até {@code emersao_busca} blocos) em que o
     * corpo cabe sem colidir. Sem nenhum (entocado num buraco estreito), o próprio ponto: ela fica com o corpo no bloco,
     * sem sufocar ({@link #isInWall}) e sem quebrar nada. Público para os testes.
     */
    public Vec3 saida(Vec3 ponto, DadosMonstro.Criatura d) {
        int raio = (int) d.numero("emersao_busca");
        for (int r = 0; r <= raio; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    double x = ponto.x + dx, z = ponto.z + dz;
                    OptionalDouble y = piso(x, z, ponto.y);
                    if (y.isPresent() && level().noCollision(this, getDimensions(getPose()).makeBoundingBox(x, y.getAsDouble(), z))) {
                        return new Vec3(x, y.getAsDouble(), z);
                    }
                }
            }
        }
        return ponto;
    }

    /**
     * Anda enterrada até {@code passo} blocos em direção a {@code destino}, sem caminho, atravessando bloco, na altura do
     * piso; não passa do {@code raio_covil} em volta do centro (o covil, ou onde nasceu).
     */
    private void mover(Vec3 destino, double passo, DadosMonstro.Criatura d) {
        double dx = destino.x - getX(), dz = destino.z - getZ(), dist = Math.hypot(dx, dz);
        double x = getX(), z = getZ();
        if (dist > 1e-3) {
            double k = Math.min(1, passo / dist);
            x += dx * k;
            z += dz * k;
            virar((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f);
        }
        if (centro() != null) {
            Vec3 c = Vec3.atBottomCenterOf(centro());
            double r = d.numero("raio_covil"), cx = x - c.x, cz = z - c.z, rc = Math.hypot(cx, cz);
            if (rc > r) {
                x = c.x + cx * r / rc;
                z = c.z + cz * r / rc;
            }
        }
        setPos(x, piso(x, z, getY()).orElse(getY()), z);
    }

    /** O rastro: terra do piso subindo, brilho que se vê no escuro e o tremor, na posição dela. */
    private void rastro() {
        if (!(level() instanceof ServerLevel s)) {
            return;
        }
        if (tickCount % 2 == 0) {
            var piso = level().getBlockState(blockPosition().below());
            if (!piso.isAir()) { // a mesma terra do aviso do verme-broca (PLAN-0028)
                s.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, piso), getX(), getY() + 0.1, getZ(), 8, 1.2, 0.05, 1.2, 0.1);
            }
        }
        if (tickCount % 4 == 0) {
            s.sendParticles(ParticleTypes.WAX_ON, getX(), getY() + 0.2, getZ(), 3, 0.8, 0.05, 0.8, 0.5); // brilho próprio: lê no escuro
        }
        // Ritmo do tremor em ticks: apresentação, como o apito da válvula (Sons.APITO_VALVULA).
        if (tickCount % 10 == 0) {
            tocar(Sons.de(ID + ".aviso.tremor")); // "aviso": alcance fixo de 32, como os avisos dos ataques
        }
    }

    // ------------------------------------------------------------------ partes

    @Override
    protected void posicionarPartes() {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw);
        double fundo = entityData.get(OCULTA) ? -6 : 0; // enterrada, as partes ficam sob o piso: não existem para o golpe
        colocar(caixas.get("broca"), fx, fz, 4.0, 1.0 + fundo);
        colocar(caixas.get("garras"), fx, fz, 2.3, fundo);
    }

    /** A broca só sente o golpe parada (recuperação e tombo); girando, ricocheteia. */
    @Override
    protected boolean ricocheteiaAgora(String parte) {
        var e = maquina.estado();
        return parte.equals("broca") && e != MaquinaEstadosChefe.Estado.RECUPERACAO && e != MaquinaEstadosChefe.Estado.TOMBO;
    }

    /** Parte quebrada derruba e cai: a broca de toupeira, as garras escavadoras. */
    @Override
    protected void aoQuebrar(ParteMonstro parte, DadosMonstro.Criatura d) {
        disparar(tombar((int) d.numero("tombo_quebra_parte"), d));
        soltar(parte, parte.nome.equals("broca")
                ? new ItemStack(RegistroToupeira.BROCA_DE_TOUPEIRA.get(), (int) d.numero("brocas_quebra_broca"))
                : new ItemStack(RegistroToupeira.GARRA_ESCAVADORA.get(), (int) d.numero("garras_quebra_garras")));
    }

    /**
     * Sem a broca, ela cava devagar (emersão com aviso maior) e a broca bate menos; sem as garras, a patada fecha. Lido do
     * JSON: idempotente.
     */
    @Override
    protected RegistroAtaque efetivo(RegistroAtaque a, DadosMonstro.Criatura d) {
        RegistroAtaque b = d.ataques().get(a.nome());
        if (a.nome().equals("emersao") && quebrada("broca")) {
            return new RegistroAtaque(b.nome(), (int) d.numero("emersao_aviso_sem_broca"), b.golpe(), b.recuperacao(), b.janelaInicio(),
                    b.janelaFim(), b.forma(), b.dano(), b.pesado());
        }
        if (a.nome().equals("broca") && quebrada("broca")) {
            return new RegistroAtaque(b.nome(), b.aviso(), b.golpe(), b.recuperacao(), b.janelaInicio(), b.janelaFim(), b.forma(),
                    Math.max(0, b.dano() - d.numero("broca_dano_sem_broca")), b.pesado());
        }
        if (a.nome().equals("patada") && quebrada("garras") && b.forma() instanceof Forma.Arco arco) {
            Forma f = new Forma.Arco(arco.raioInterno(), arco.raioExterno(), arco.direcao(), d.numero("patada_abertura_sem_garras"), arco.altura());
            return new RegistroAtaque(b.nome(), b.aviso(), b.golpe(), b.recuperacao(), b.janelaInicio(), b.janelaFim(), f, b.dano(), b.pesado());
        }
        return a;
    }

    /**
     * Primeira morte (molde da aranha, PLAN-0025): o couro blindado vai ao vivo e cai no chão para o morto; para o ausente
     * não cai. A marca só se gasta com ele vivo.
     */
    @Override
    protected void entregarPrimeiraMorte(Player p, boolean vivo) {
        int n = DadosMonstro.de(ID).map(x -> (int) x.numero("couro_primeira_morte")).orElse(0);
        var couro = new ItemStack(RegistroToupeira.COURO_BLINDADO.get(), Math.max(0, n));
        if (vivo) {
            MarcaGlandula.entregarUmaVez(p, MARCA_COURO, couro);
        } else if (p != null && !couro.isEmpty() && !MarcaGlandula.recebeu(p, MARCA_COURO)) {
            spawnAtLocation(couro);
        }
    }

    public static final String MARCA_COURO = ID + "/couro";

    // ------------------------------------------------------------------ luta

    @Override
    protected String ataqueAlvoNoAlto() {
        return "desabamento";
    }

    @Override
    protected String ataqueAlvoEntocado() {
        return "emersao";
    }

    /**
     * No alto, o desabamento até {@code raio_covil}, o alcance de quem ele marca: ele cai onde o alvo está, não sai dela.
     * Mais longe, a base (nada): ela vai por baixo e a emersão pega quem subiu (revisão: o alvo a 25 blocos num ressalto
     * a prendia em desabamentos que não marcavam ninguém).
     */
    @Override
    public RegistroAtaque respostaPara(Player alvo, DadosMonstro.Criatura d) {
        if (alvo.getY() - getY() >= d.numero("alto_altura") && distanceTo(alvo) <= d.numero("raio_covil")) {
            return d.ataques().get(ataqueAlvoNoAlto());
        }
        return super.respostaPara(alvo, d);
    }

    private boolean subterraneo(String ataque) {
        return ENTERRADOS.contains(ataque) && !(ataque.equals("tunel") && quebrada("broca"));
    }

    /**
     * Começa um ataque já com as partes quebradas; os subterrâneos começam com ela se enterrando. O desabamento marca, no
     * começo do aviso, onde está cada jogador perto (até {@code raio_covil}). Público para os testes.
     */
    @Override
    public void iniciar(RegistroAtaque a) {
        var dados = DadosMonstro.de(ID);
        boolean livre = maquina.estado() == MaquinaEstadosChefe.Estado.OCIOSO;
        super.iniciar(dados.map(d -> efetivo(a, d)).orElse(a));
        if (!livre || dados.isEmpty()) {
            return;
        }
        if (subterraneo(a.nome()) && !enterrada) {
            enterrar();
        }
        pontoTravado = position();
        pontosDesabamento.clear();
        if (a.nome().equals("desabamento")) {
            double r = dados.get().numero("raio_covil");
            for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(r),
                    p -> p.isAlive() && !p.isSpectator() && !p.getAbilities().invulnerable && distanceTo(p) <= r)) {
                pontosDesabamento.add(p.position());
            }
        }
    }

    /** Onde vai cair o entulho do desabamento (testes). */
    public List<Vec3> pontosDesabamento() {
        return List.copyOf(pontosDesabamento);
    }

    /** Onde a emersão vai sair (testes). */
    public Vec3 pontoTravado() {
        return pontoTravado;
    }

    @Override
    protected void ocioso(Player alvo, DadosMonstro.Criatura d) {
        if (enterrada) {
            viajar(alvo, d);
            return;
        }
        if (alvo == null) {
            getNavigation().stop();
            return;
        }
        getLookControl().setLookAt(alvo, 30f, 30f);
        if (pausa > 0) {
            pausa--;
            perseguir(alvo, d);
            return;
        }
        RegistroAtaque resposta = respostaPara(alvo, d);
        if (resposta != null) {
            iniciar(resposta);
            return;
        }
        double dist = distanceTo(alvo);
        if (dist > d.numero("enterrar_distancia")) { // longe: vai por baixo, mais rápido que por cima
            enterrar();
            disparar("enterrar");
            return;
        }
        String escolhido = Regras.escolher(d.escolha(), dist, List.copyOf(ultimos), acaso);
        if (escolhido == null) {
            escolhido = Regras.escolher(d.escolha(), dist, List.of(), acaso);
        }
        if (escolhido == null) {
            perseguir(alvo, d);
        } else {
            iniciar(d.ataques().get(escolhido));
        }
    }

    /** Enterrada sem ataque: segue o alvo e emerge perto dele, ou quando o tempo enterrada acabaria no aviso da emersão. */
    private void viajar(Player alvo, DadosMonstro.Criatura d) {
        if (alvo == null) {
            sair(position(), d);
            return;
        }
        RegistroAtaque emersao = efetivo(d.ataques().get("emersao"), d);
        double plano = Math.hypot(alvo.getX() - getX(), alvo.getZ() - getZ());
        if (plano <= d.numero("emersao_distancia") || ticksEnterrada + emersao.aviso() >= enterradaMax(d)) {
            iniciar(emersao);
            return;
        }
        mover(alvo.position(), d.numero("velocidade_enterrada"), d);
    }

    private boolean travada(RegistroAtaque a, String campo, DadosMonstro.Criatura d) {
        return a.aviso() - maquina.ticksNoEstado() <= d.numero(campo);
    }

    @Override
    protected void aviso(Player alvo, DadosMonstro.Criatura d) {
        RegistroAtaque a = maquina.ataque();
        switch (a.nome()) {
            case "emersao" -> {
                if (alvo != null && !travada(a, "emersao_travar_aviso", d)) {
                    mover(alvo.position(), d.numero("emersao_seguir"), d); // o rastro persegue, mais devagar que a corrida
                }
                pontoTravado = position();
            }
            case "tunel" -> {
                getNavigation().stop();
                if (alvo != null && !travada(a, "tunel_travar_aviso", d)) {
                    yawGolpe = direcao(alvo);
                }
                virar(yawGolpe);
                if (enterrada && tickCount % 4 == 0 && level() instanceof ServerLevel s) {
                    linhaDeTerra(s, a);
                }
            }
            case "desabamento" -> {
                getNavigation().stop();
                if (tickCount % 3 == 0 && level() instanceof ServerLevel s) {
                    var cascalho = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.GRAVEL.defaultBlockState());
                    for (Vec3 p : pontosDesabamento) { // poeira caindo onde vai cair o entulho
                        s.sendParticles(cascalho, p.x, p.y + 4, p.z, 6, 1.5, 0.5, 1.5, 0);
                    }
                }
            }
            default -> {
                super.aviso(alvo, d);
                if (a.nome().equals("broca") && tickCount % 3 == 0 && level() instanceof ServerLevel s) {
                    var b = caixas.get("broca"); // a broca girando solta faísca
                    s.sendParticles(ParticleTypes.WAX_ON, b.getX(), b.getY() + 0.5, b.getZ(), 4, 0.3, 0.3, 0.3, 0.6);
                }
            }
        }
    }

    /** A linha de terra levantada que cruza a arena no aviso do túnel. */
    private void linhaDeTerra(ServerLevel s, RegistroAtaque a) {
        if (!(a.forma() instanceof Forma.Linha l)) {
            return;
        }
        float r = yawGolpe * Mth.DEG_TO_RAD;
        for (double t = 1; t <= l.comprimento(); t += 1.5) {
            double x = getX() - Mth.sin(r) * t, z = getZ() + Mth.cos(r) * t;
            var piso = level().getBlockState(BlockPos.containing(x, getY() - 0.5, z));
            if (!piso.isAir()) {
                s.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, piso), x, getY() + 0.1, z, 3, 0.4, 0.05, 0.4, 0.05);
            }
        }
    }

    @Override
    protected void golpe(DadosMonstro.Criatura d) {
        RegistroAtaque a = efetivo(maquina.ataque(), d);
        switch (a.nome()) {
            case "emersao" -> {
                getNavigation().stop();
                if (enterrada) {
                    sair(pontoTravado, d);
                }
                if (maquina.janelaAtiva()) {
                    aplicarGolpe(a, d, new Vetor(pontoTravado.x, pontoTravado.y, pontoTravado.z), yawGolpe);
                }
            }
            case "desabamento" -> {
                getNavigation().stop();
                if (maquina.janelaAtiva()) {
                    for (Vec3 p : pontosDesabamento) {
                        aplicarGolpe(a, d, new Vetor(p.x, p.y, p.z), 0);
                    }
                }
            }
            case "tunel" -> {
                getNavigation().stop();
                virar(yawGolpe);
                if (!enterrada) { // sem a broca: investida na superfície
                    double v = d.numero("velocidade_investida");
                    float r = yawGolpe * Mth.DEG_TO_RAD;
                    setDeltaMovement(-Mth.sin(r) * v, getDeltaMovement().y, Mth.cos(r) * v);
                }
                if (maquina.janelaAtiva()) {
                    aplicarGolpe(a, d);
                }
            }
            default -> super.golpe(d);
        }
    }

    /** A emersão joga para cima; o túnel derruba (um tranco menor). */
    @Override
    protected void aoAtingir(Player p, RegistroAtaque a, DadosMonstro.Criatura d) {
        double v = switch (a.nome()) {
            case "emersao" -> d.numero("emersao_impulso");
            case "tunel" -> d.numero("tunel_impulso");
            default -> 0;
        };
        if (v > 0) {
            p.setDeltaMovement(p.getDeltaMovement().x, v, p.getDeltaMovement().z);
            p.hurtMarked = true; // sem isto o cliente, que move o jogador, não recebe a velocidade
        }
    }

    /** Túnel e desabamento: ela sai do chão quando o golpe acaba (a emersão já saiu no começo do golpe). */
    @Override
    protected void aoMudar(String anim, MaquinaEstadosChefe.Estado antes, RegistroAtaque ataqueAntes, DadosMonstro.Criatura d) {
        super.aoMudar(anim, antes, ataqueAntes, d);
        if (enterrada && antes == MaquinaEstadosChefe.Estado.GOLPE) {
            sair(position(), d);
        }
    }

    /** O túnel na superfície (sem a broca) toca as animações da investida: o mergulho não aparece. */
    @Override
    protected void disparar(String anim) {
        if (anim.endsWith(".tunel") && quebrada("broca")) {
            anim = anim.substring(0, anim.length() - "tunel".length()) + "investida";
        }
        super.disparar(anim);
    }

    /** Contagem e rastro enterrada, depois das respostas da base (barra, longe, fora do covil). */
    @Override
    protected void antesDaLuta(DadosMonstro.Criatura d) {
        super.antesDaLuta(d);
        if (!enterrada) {
            return;
        }
        ticksEnterrada++;
        boolean oculta = ticksEnterrada >= d.numero("mergulho");
        entityData.set(OCULTA, oculta);
        setDeltaMovement(Vec3.ZERO);
        if (oculta) {
            rastro();
        }
    }

    @Override
    public void die(DamageSource fonte) {
        if (enterrada) {
            DadosMonstro.de(ID).ifPresent(d -> sair(position(), d)); // o /kill a pega enterrada: a morte se vê
        }
        super.die(fonte);
    }

    /** A broca passa 4,9 blocos do centro, além dos 2 que a base acrescentaria à caixa de 1,75. */
    @Override
    public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(3.5, 1.0, 3.5);
    }

    // ------------------------------------------------------------------ salvar

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("enterrada", enterrada);
        tag.putInt("ticksEnterrada", ticksEnterrada);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.getBoolean("enterrada")) {
            enterrar();
            ticksEnterrada = tag.getInt("ticksEnterrada");
        }
    }
}
