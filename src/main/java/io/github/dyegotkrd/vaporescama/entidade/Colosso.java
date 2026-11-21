package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.Forma;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import io.github.dyegotkrd.vaporescama.combate.Regras;
import io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * O Colosso de fornalha, chefão opcional do tier 2 (PLAN-0033): autômato de 7 blocos cujo ponto fraco fica fora do alcance
 * de pé. Todo número vem de {@code monstro/colosso.json}; o de todo chefão está em {@link Chefe}. Aqui: o braço-pistão e a
 * porta da fornalha (partes no alto; a porta só se deixa atingir aberta, no sopro e no tombo), as pernas que acumulam tombo,
 * soco de pistão, varredura, pisão, sopro de vapor e a linha de montagem, que chama soldados autômatos com teto e os
 * dispensa quando ele morre ou volta ao centro.
 */
public class Colosso extends Chefe {
    public static final String ID = "colosso";
    public static final String BRACO = "braco_pistao", PORTA = "porta_da_fornalha", PERNAS = "pernas";
    public static final List<String> PARTES = List.of(BRACO, PORTA);
    public static final List<String> ATAQUES = List.of("soco_pistao", "varredura", "pisao", "sopro", "linha_de_montagem");
    public static final List<String> DISPARAVEIS;

    static {
        List<String> l = new ArrayList<>(animacoesDeLuta(ATAQUES, PARTES));
        l.add("stagger");
        DISPARAVEIS = List.copyOf(l);
    }

    private static final Map<String, EntityDataAccessor<Integer>> ESTAGIOS = new LinkedHashMap<>();

    static {
        for (String p : PARTES) {
            ESTAGIOS.put(p, SynchedEntityData.defineId(Colosso.class, EntityDataSerializers.INT));
        }
    }

    private final Map<String, ParteMonstro> caixas = new LinkedHashMap<>();
    /** Quantos limiares de vida já chamaram a linha de montagem. */
    private int reforcos;
    /** Os soldados que ele chamou e que ainda podem estar no mundo. */
    private final List<UUID> soldados = new ArrayList<>();
    private boolean socoQuebra; // soco contra alvo entocado: abre caminho

    public Colosso(EntityType<? extends Colosso> tipo, Level nivel) {
        super(tipo, nivel);
        // Medidas do modelo (tools/arte/modelos/colosso.py): as pernas até 2,6 de altura, um pouco além da caixa de 4 (o
        // golpe baixo pega nelas e não no corpo); o braço-pistão do lado direito, do punho (4,75) ao ombro (6,5); a porta
        // no peito, de 5,0 a 6,4, saindo da frente.
        caixas.put(PERNAS, new ParteMonstro(this, PERNAS, 4.4f, 2.6f));
        caixas.put(BRACO, new ParteMonstro(this, BRACO, 1.4f, 1.75f));
        caixas.put(PORTA, new ParteMonstro(this, PORTA, 1.6f, 1.4f));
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

    /** Degrau de um bloco e perseguição pela fábrica inteira, como a aranha. */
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

    // ------------------------------------------------------------------ partes

    private boolean emAtaque(MaquinaEstadosChefe.Estado estado, String ataque) {
        return maquina.estado() == estado && maquina.ataque() != null && maquina.ataque().nome().equals(ataque);
    }

    private boolean caido() {
        return maquina.estado() == MaquinaEstadosChefe.Estado.TOMBO;
    }

    /** A porta abre curvado no sopro (aviso e golpe) e de joelhos no tombo; fechada, ricocheteia. */
    public boolean portaAberta() {
        return caido() || emAtaque(MaquinaEstadosChefe.Estado.AVISO, "sopro") || emAtaque(MaquinaEstadosChefe.Estado.GOLPE, "sopro");
    }

    @Override
    protected boolean parteFechada(String nome) {
        return nome.equals(PORTA) && !portaAberta();
    }

    /**
     * Caixas medidas nas poses do modelo ({@code tools/arte/modelos/colosso_animacoes.py}, 16 px = 1 bloco). De pé, braço
     * e porta ficam acima de 4,62 (olho a 1,62 + alcance 3): fora do alcance do chão. No soco o punho fica cravado à
     * frente, no chão; no sopro e no tombo a porta aberta (o buraco da fornalha) desce a 2,3 e sai da frente da caixa.
     */
    @Override
    protected void posicionarPartes() {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw);
        colocar(caixas.get(PERNAS), fx, fz, 0, 0, 0);
        if (caido()) {
            colocar(caixas.get(BRACO), fx, fz, 1.8, 2.5, 1.4); // apoiado no chão ao lado
        } else if (emAtaque(MaquinaEstadosChefe.Estado.RECUPERACAO, "soco_pistao")) {
            colocar(caixas.get(BRACO), fx, fz, 3.1, 2.5, 0); // cravado no chão à frente: a janela do braço
        } else {
            colocar(caixas.get(BRACO), fx, fz, 0, 2.5, 4.75);
        }
        if (caido()) {
            colocar(caixas.get(PORTA), fx, fz, 3.1, 0, 2.3); // de joelhos, o peito desce
        } else if (portaAberta()) {
            colocar(caixas.get(PORTA), fx, fz, 3.5, 0, 2.3); // curvado no sopro
        } else {
            colocar(caixas.get(PORTA), fx, fz, 1.9, 0, 5.0);
        }
    }

    /** O braço do pistão e a porta saem da caixa de 4 × 7 quando ele se curva e soca: sem isto somem na borda da tela. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(4.5, 1.5, 4.5);
    }

    /**
     * Braço quebrado: o soco vira golpe de toco (curto, mais fraco, sem pesado) e a varredura fecha o arco. Porta quebrada:
     * o sopro perde pressão. Números absolutos do JSON: idempotente.
     */
    @Override
    protected RegistroAtaque efetivo(RegistroAtaque a, DadosMonstro.Criatura d) {
        Forma f = a.forma();
        double dano = a.dano();
        boolean pesado = a.pesado();
        if (a.nome().equals("soco_pistao") && quebrada(BRACO) && f instanceof Forma.Linha l) {
            f = new Forma.Linha(d.numero("soco_toco_comprimento"), l.largura(), l.altura());
            dano = d.numero("soco_toco_dano");
            pesado = false;
        } else if (a.nome().equals("varredura") && quebrada(BRACO) && f instanceof Forma.Arco arco) {
            f = new Forma.Arco(arco.raioInterno(), arco.raioExterno(), arco.direcao(), d.numero("varredura_abertura_sem_braco"), arco.altura());
        } else if (a.nome().equals("sopro") && quebrada(PORTA) && f instanceof Forma.Cone c) {
            f = new Forma.Cone(d.numero("sopro_alcance_sem_porta"), c.abertura(), c.alturaMin(), c.alturaMax());
        } else {
            return a;
        }
        return new RegistroAtaque(a.nome(), a.aviso(), a.golpe(), a.recuperacao(), a.janelaInicio(), a.janelaFim(), f, dano, pesado);
    }

    /** Golpe de jogador nas pernas acumula tombo ({@code tombo_dano_pernas}): de joelhos, braço e porta descem. */
    @Override
    protected void golpeEmCaixa(ParteMonstro parte, DamageSource fonte, float limitado, DadosMonstro.Criatura d) {
        if (parte.nome.equals(PERNAS) && fonte.getEntity() instanceof Player && acumulaTombo()
                && acumularTombo(fonte, limitado, d.numero("tombo_dano_pernas"))) {
            disparar(tombar((int) d.numero("tombo_duracao"), d));
        }
    }

    /** Com a porta quebrada, o núcleo fica exposto: golpe de jogador no peito vale {@code nucleo_exposto_fator}. */
    @Override
    public boolean hurtParte(ParteMonstro parte, DamageSource fonte, float dano) {
        if (parte.nome.equals(PORTA) && quebrada(PORTA) && fonte.getEntity() instanceof Player) {
            var d = DadosMonstro.de(ID);
            if (d.isPresent()) {
                return hurt(fonte, (float) (dano * d.get().numero("nucleo_exposto_fator")));
            }
        }
        return super.hurtParte(parte, fonte, dano);
    }

    @Override
    protected void aoQuebrar(ParteMonstro parte, DadosMonstro.Criatura d) {
        if (parte.nome.equals(BRACO)) {
            soltar(parte, new ItemStack(VaporEscama.BRACO_PISTAO.get(), (int) d.numero("bracos_quebra_braco")));
        } else {
            soltar(parte, new ItemStack(VaporEscama.PORTA_DA_FORNALHA.get(), (int) d.numero("portas_quebra_porta")));
        }
    }

    public static final String MARCA_NUCLEO = ID + "/nucleo";

    /** Primeira morte: o núcleo da fornalha vai ao vivo e cai no chão para o morto (como o coração da aranha). */
    @Override
    protected void entregarPrimeiraMorte(Player p, boolean vivo) {
        int n = DadosMonstro.de(ID).map(x -> (int) x.numero("nucleo_primeira_morte")).orElse(0);
        var nucleo = new ItemStack(VaporEscama.NUCLEO_DA_FORNALHA.get(), Math.max(0, n));
        if (vivo) {
            MarcaGlandula.entregarUmaVez(p, MARCA_NUCLEO, nucleo);
        } else if (p != null && !nucleo.isEmpty() && !MarcaGlandula.recebeu(p, MARCA_NUCLEO)) {
            spawnAtLocation(nucleo);
        }
    }

    // ------------------------------------------------------------------ luta

    @Override
    protected String ataqueAlvoNoAlto() {
        return "sopro";
    }

    @Override
    protected String ataqueAlvoEntocado() {
        return "soco_pistao";
    }

    /** O sopro erguido até quem está no alto: o cone sobe até dois blocos acima dele. */
    @Override
    protected RegistroAtaque paraAlvoNoAlto(RegistroAtaque a, double dy) {
        if (a.forma() instanceof Forma.Cone c) {
            Forma f = new Forma.Cone(c.alcance(), c.abertura(), c.alturaMin(), Math.max(c.alturaMax(), dy + 2));
            return new RegistroAtaque(a.nome(), a.aviso(), a.golpe(), a.recuperacao(), a.janelaInicio(), a.janelaFim(), f, a.dano(), a.pesado());
        }
        return a;
    }

    /** Começa um ataque já com os efeitos das partes quebradas (público para os testes). */
    @Override
    public void iniciar(RegistroAtaque a) {
        socoQuebra = false;
        super.iniciar(DadosMonstro.de(ID).map(d -> efetivo(a, d)).orElse(a));
    }

    /** Quantos limiares de vida ({@code reforco_vida_1} e {@code _2}) a vida de agora já passou. */
    public int reforcosDevidos(DadosMonstro.Criatura d) {
        double fracao = getHealth() / getMaxHealth();
        return (fracao < d.numero("reforco_vida_1") ? 1 : 0) + (fracao < d.numero("reforco_vida_2") ? 1 : 0);
    }

    @Override
    protected void ocioso(Player alvo, DadosMonstro.Criatura d) {
        if (alvo == null) {
            getNavigation().stop();
            return;
        }
        getLookControl().setLookAt(alvo, 30f, 30f);
        if (reforcos < reforcosDevidos(d)) {
            reforcos++;
            iniciar(d.ataques().get("linha_de_montagem"));
            return;
        }
        if (pausa > 0) {
            pausa--;
            perseguir(alvo, d);
            return;
        }
        RegistroAtaque resposta = respostaPara(alvo, d);
        if (resposta != null) {
            iniciar(resposta);
            socoQuebra = resposta.nome().equals(ataqueAlvoEntocado());
            return;
        }
        String escolhido = Regras.escolher(d.escolha(), distanceTo(alvo), List.copyOf(ultimos), acaso);
        if (escolhido == null) {
            escolhido = Regras.escolher(d.escolha(), distanceTo(alvo), List.of(), acaso);
        }
        if (escolhido == null) {
            perseguir(alvo, d);
        } else {
            iniciar(d.ataques().get(escolhido));
        }
    }

    /** Ticks antes do fim do aviso em que a mira trava: soco e sopro travam (passo lateral, flanquear), os outros seguem. */
    private double trava(String ataque, DadosMonstro.Criatura d) {
        return switch (ataque) {
            case "soco_pistao" -> d.numero("soco_travar_aviso");
            case "sopro" -> d.numero("sopro_travar_aviso");
            default -> 0;
        };
    }

    @Override
    protected void aviso(Player alvo, DadosMonstro.Criatura d) {
        getNavigation().stop();
        RegistroAtaque a = maquina.ataque();
        boolean travada = a.aviso() - maquina.ticksNoEstado() <= trava(a.nome(), d);
        if (alvo != null && !travada) {
            yawGolpe = direcao(alvo);
        }
        virar(yawGolpe);
        if (tickCount % 4 == 0 && level() instanceof ServerLevel s) {
            var porta = caixas.get(PORTA);
            if (a.nome().equals("sopro")) { // a porta abre e brilha
                s.sendParticles(ParticleTypes.SMALL_FLAME, porta.getX(), porta.getY() + 0.7, porta.getZ(), 4, 0.4, 0.3, 0.4, 0.01);
            } else if (a.nome().equals("soco_pistao")) { // o pistão chia
                var braco = caixas.get(BRACO);
                s.sendParticles(ParticleTypes.CLOUD, braco.getX(), braco.getY() + 0.8, braco.getZ(), 2, 0.2, 0.2, 0.2, 0.02);
            }
        }
    }

    @Override
    protected void golpe(DadosMonstro.Criatura d) {
        getNavigation().stop();
        virar(yawGolpe);
        RegistroAtaque a = maquina.ataque();
        if (a.nome().equals("linha_de_montagem")) {
            if (maquina.ticksNoEstado() == 0) {
                chamarReforco(d);
            }
            return; // não bate
        }
        if (a.nome().equals("soco_pistao") && socoQuebra) {
            quebrarAFrente(d);
        }
        if (maquina.janelaAtiva()) {
            RegistroAtaque ef = efetivo(a, d);
            if (a.nome().equals("sopro") && ef.forma() instanceof Forma.Cone cone) {
                vapor(cone);
            }
            aplicarGolpe(ef, d);
        }
    }

    /** O sopro visível: vapor saindo da porta na direção do golpe. */
    private void vapor(Forma.Cone cone) {
        if (!(level() instanceof ServerLevel s)) {
            return;
        }
        float r = yawGolpe * Mth.DEG_TO_RAD;
        var porta = caixas.get(PORTA);
        double subida = ((cone.alturaMin() + cone.alturaMax()) / 2 - 2.5) / cone.alcance();
        for (int i = 0; i < 6; i++) {
            double v = 0.6 + acaso.nextDouble() * 0.4, abre = (acaso.nextDouble() - 0.5) * Math.toRadians(cone.abertura());
            double dx = -Mth.sin((float) (r + abre)), dz = Mth.cos((float) (r + abre));
            s.sendParticles(ParticleTypes.CLOUD, porta.getX(), porta.getY() + 0.7, porta.getZ(), 0, dx * v, subida * v, dz * v, 1.0);
        }
    }

    /** Sopro é dano de vapor (a proteção térmica reduz); os outros golpes são ataque de mob. */
    @Override
    protected DamageSource fonteDano(RegistroAtaque a) {
        return a.nome().equals("sopro") ? damageSources().source(io.github.dyegotkrd.vaporescama.equipamento.Habilidades.VAPOR, this)
                : damageSources().mobAttack(this);
    }

    // ------------------------------------------------------------------ reforço

    /** Soldados dele vivos no mundo; os que sumiram saem da lista. */
    public List<SoldadoAutomato> soldados() {
        List<SoldadoAutomato> vivos = new ArrayList<>();
        if (level() instanceof ServerLevel s) {
            soldados.removeIf(id -> !(s.getEntity(id) instanceof SoldadoAutomato sa && sa.isAlive()));
            soldados.forEach(id -> vivos.add((SoldadoAutomato) s.getEntity(id)));
        }
        return vivos;
    }

    /**
     * A linha de montagem: {@code reforco_quantidade} soldados, mais {@code reforco_por_jogador} por jogador além do primeiro,
     * sem passar de {@code reforco_teto} vivos. Nascem nas esteiras, a {@code reforco_distancia} do centro (do covil, ou de
     * onde nasceu), um em cada lado; esteira sem lugar livre passa para a próxima. Público para os testes.
     */
    public List<SoldadoAutomato> chamarReforco(DadosMonstro.Criatura d) {
        List<SoldadoAutomato> novos = new ArrayList<>();
        if (!(level() instanceof ServerLevel s)) {
            return novos;
        }
        int pedidos = (int) d.numero("reforco_quantidade") + (int) d.numero("reforco_por_jogador") * Math.max(0, jogadoresNaLuta(d) - 1);
        int n = Math.min(pedidos, (int) d.numero("reforco_teto") - soldados().size());
        BlockPos base = covil() != null ? covil() : centro() != null ? centro() : blockPosition();
        int dist = (int) d.numero("reforco_distancia");
        int[][] lados = {{dist, 0}, {-dist, 0}, {0, dist}, {0, -dist}};
        for (int i = 0, tentativas = 0; novos.size() < n && tentativas < 8; i++, tentativas++) {
            int[] l = lados[i % lados.length];
            SoldadoAutomato soldado = Mobs.SOLDADO_AUTOMATO.get().create(s);
            if (soldado == null) {
                break;
            }
            boolean posto = false;
            for (int dy = 0; dy <= 3 && !posto; dy++) {
                BlockPos p = base.offset(l[0], dy, l[1]);
                soldado.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, getYRot(), 0);
                posto = s.isLoaded(p) && s.noCollision(soldado);
            }
            if (!posto) {
                continue;
            }
            soldado.finalizeSpawn(s, s.getCurrentDifficultyAt(soldado.blockPosition()), MobSpawnType.REINFORCEMENT, null);
            s.addFreshEntity(soldado);
            soldados.add(soldado.getUUID());
            novos.add(soldado);
        }
        return novos;
    }

    /** Dispensa os soldados que chamou (morte, remoção de vez e volta ao centro). */
    private void dispensarSoldados() {
        soldados().forEach(net.minecraft.world.entity.Entity::discard);
        soldados.clear();
    }

    @Override
    protected void aoVoltar() {
        dispensarSoldados();
    }

    @Override
    public void die(DamageSource fonte) {
        super.die(fonte);
        dispensarSoldados();
    }

    @Override
    public void remove(RemovalReason motivo) {
        if (motivo.shouldDestroy()) {
            dispensarSoldados();
        }
        super.remove(motivo);
    }

    // ------------------------------------------------------------------ salvar

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("reforcos", reforcos);
        ListTag lista = new ListTag();
        soldados.forEach(id -> lista.add(NbtUtils.createUUID(id)));
        tag.put("soldados", lista);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        reforcos = tag.getInt("reforcos");
        soldados.clear();
        tag.getList("soldados", Tag.TAG_INT_ARRAY).forEach(t -> soldados.add(NbtUtils.loadUUID(t)));
    }
}
