package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.Forma;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import io.github.dyegotkrd.vaporescama.combate.Regras;
import io.github.dyegotkrd.vaporescama.combate.Salto;
import io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula;
import io.github.dyegotkrd.vaporescama.jogador.Efeitos;
import io.github.dyegotkrd.vaporescama.som.Sons;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A Aranha-caldeira, chefão-chave do tier 2 (PLAN-0024). Todo número vem de {@code monstro/aranha_caldeira.json}; o que é
 * de todo chefão está em {@link Chefe}. Aqui: as quatro pernas (cada uma um par de pernas do modelo) e a válvula,
 * estocada, varrida, teia de cabos (prende; puxa do alto), bote (salto decidido no servidor, {@link Salto}) e
 * sobrepressão (abaixo de {@code sobrepressao_vida}; golpe na válvula interrompe). Pernas acumulam tombo e, quebradas,
 * derrubam e deixam a aranha mais lenta; a válvula quebrada acaba com a sobrepressão.
 */
public class AranhaCaldeira extends Chefe {
    public static final String ID = "aranha_caldeira";
    public static final List<String> DIANTEIRAS = List.of("perna_de", "perna_dd");
    public static final List<String> TRASEIRAS = List.of("perna_te", "perna_td");
    public static final List<String> PERNAS = List.of("perna_de", "perna_dd", "perna_te", "perna_td");
    public static final List<String> PARTES = List.of("perna_de", "perna_dd", "perna_te", "perna_td", "valvula");
    public static final List<String> ATAQUES = List.of("estocada", "varrida", "teia", "bote", "sobrepressao");
    /** Toda animação além do idle e do walk; a sobrepressão não tem recuperação (acaba em tombo curto). */
    public static final List<String> DISPARAVEIS;

    static {
        List<String> l = new ArrayList<>(animacoesDeLuta(ATAQUES, PARTES));
        l.remove("recover.sobrepressao");
        l.add("stagger");
        DISPARAVEIS = List.copyOf(l);
    }

    private static final Map<String, EntityDataAccessor<Integer>> ESTAGIOS = new LinkedHashMap<>();

    static {
        for (String p : PARTES) {
            ESTAGIOS.put(p, SynchedEntityData.defineId(AranhaCaldeira.class, EntityDataSerializers.INT));
        }
    }

    private final Map<String, ParteMonstro> caixas = new LinkedHashMap<>();
    private boolean sobrepressaoUsada;
    private boolean estocadaQuebra; // estocada contra alvo entocado: abre caminho
    private boolean teiaPuxa; // teia contra alvo no alto: puxa para o chão
    private Vec3 alvoBote; // onde o bote cai: o alvo até a trava

    public AranhaCaldeira(EntityType<? extends AranhaCaldeira> tipo, Level nivel) {
        super(tipo, nivel);
        // Medidas do modelo (tools/arte/modelos/aranha_caldeira.py): o par de pernas de cada grupo vai de ~1,4 a ~2,6
        // blocos para fora e de 0 a 2 de altura; a válvula fica no alto do abdômen.
        for (String p : PERNAS) {
            caixas.put(p, new ParteMonstro(this, p, 1.4f, 1.8f));
        }
        caixas.put("valvula", new ParteMonstro(this, "valvula", 0.9f, 0.7f));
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

    /** Degrau de um bloco e perseguição pela arena inteira: o corpo de 3,75 não pula, e o bote só cobre até 14. */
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

    /** A válvula fica baixa e atrás do abdômen (fora da caixa do corpo, ao alcance) no tombo e no aviso da sobrepressão. */
    public boolean valvulaBaixa() {
        return maquina.estado() == MaquinaEstadosChefe.Estado.TOMBO
                || maquina.estado() == MaquinaEstadosChefe.Estado.AVISO && maquina.ataque().nome().equals("sobrepressao");
    }

    @Override
    protected void posicionarPartes() {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw);
        double chao = maquina.estado() == MaquinaEstadosChefe.Estado.TOMBO ? 0 : 0.3;
        // Lado esquerdo do modelo (+X) é direita negativa. Dianteiras de ~1,8 a ~3,2 à frente, traseiras de −0,6 a 0,9.
        colocar(caixas.get("perna_de"), fx, fz, 2.4, -1.9, chao);
        colocar(caixas.get("perna_dd"), fx, fz, 2.4, 1.9, chao);
        colocar(caixas.get("perna_te"), fx, fz, 0.2, -2.1, chao);
        colocar(caixas.get("perna_td"), fx, fz, 0.2, 2.1, chao);
        // De pé: no alto do abdômen (2,75 a 3,45), atrás do centro; do chão, o corpo fica na frente do raio.
        if (valvulaBaixa()) {
            colocar(caixas.get("valvula"), fx, fz, -2.3, 1.2);
        } else {
            colocar(caixas.get("valvula"), fx, fz, -0.4, 2.75);
        }
    }

    private boolean algumaQuebrada(List<String> nomes) {
        return nomes.stream().anyMatch(this::quebrada);
    }

    /** Até onde o bote vai: {@code bote_alcance}, menos sem uma traseira. */
    public double alcanceBote(DadosMonstro.Criatura d) {
        return d.numero("bote_alcance") * (algumaQuebrada(TRASEIRAS) ? d.numero("bote_sem_perna") : 1);
    }

    @Override
    protected double velocidade(DadosMonstro.Criatura d) {
        long quebradas = PERNAS.stream().filter(this::quebrada).count();
        return d.velocidade() * Math.max(0, 1 - d.numero("perna_lentidao") * quebradas);
    }

    /** Sem dianteira, a estocada perde alcance; sem traseira, o bote demora mais a recuperar. Lido do JSON: idempotente. */
    @Override
    protected RegistroAtaque efetivo(RegistroAtaque a, DadosMonstro.Criatura d) {
        RegistroAtaque base = d.ataques().get(a.nome());
        if (a.nome().equals("estocada") && algumaQuebrada(DIANTEIRAS) && base.forma() instanceof Forma.Cone c) {
            Forma f = new Forma.Cone(c.alcance() * d.numero("estocada_sem_perna"), c.abertura(), c.alturaMin(), c.alturaMax());
            return new RegistroAtaque(a.nome(), a.aviso(), a.golpe(), a.recuperacao(), a.janelaInicio(), a.janelaFim(), f, a.dano(), a.pesado());
        }
        if (a.nome().equals("bote") && algumaQuebrada(TRASEIRAS)) {
            int rec = base.recuperacao() + (int) d.numero("bote_recuperacao_sem_perna");
            return new RegistroAtaque(a.nome(), a.aviso(), a.golpe(), rec, a.janelaInicio(), a.janelaFim(), a.forma(), a.dano(), a.pesado());
        }
        return a;
    }

    /** Golpe de jogador: na válvula, durante o aviso da sobrepressão, derruba; nas pernas, acumula tombo. */
    @Override
    protected void golpeEmCaixa(ParteMonstro parte, DamageSource fonte, float limitado, DadosMonstro.Criatura d) {
        if (!(fonte.getEntity() instanceof Player)) {
            return;
        }
        if (parte.nome.equals("valvula")) {
            if (maquina.estado() == MaquinaEstadosChefe.Estado.AVISO && maquina.ataque().nome().equals("sobrepressao")
                    && !ehBala(fonte)) { // bala não derruba nem aqui (PLAN-0032): o mosquete tem corte 2, a válvula dureza 2
                zerarTombo(); // a resposta à sobrepressão derruba sempre, mesmo na imunidade
                disparar(tombar((int) d.numero("tombo_duracao"), d));
            }
        } else if (acumulaTombo() && acumularTombo(fonte, limitado, d.numero("tombo_dano_pernas"))) {
            disparar(tombar((int) d.numero("tombo_duracao"), d));
        }
    }

    /**
     * Perna quebrada derruba na hora, mesmo na imunidade (a velocidade cai no próximo tick, por {@link #velocidade}), e
     * solta {@code garras_quebra_perna} garras; a válvula quebrada solta {@code valvulas_quebra_valvula} válvulas (PLAN-0025).
     */
    @Override
    protected void aoQuebrar(ParteMonstro parte, DadosMonstro.Criatura d) {
        if (PERNAS.contains(parte.nome)) {
            disparar(tombar((int) d.numero("tombo_quebra_perna"), d));
            soltar(parte, new ItemStack(VaporEscama.GARRA_DE_ARANHA.get(), (int) d.numero("garras_quebra_perna")));
        } else {
            soltar(parte, new ItemStack(VaporEscama.VALVULA_DE_SOBREPRESSAO.get(), (int) d.numero("valvulas_quebra_valvula")));
        }
    }

    /** As quatro pernas são uma descoberta só, {@code parte:aranha_caldeira/perna} (PLAN-0025). */
    @Override
    protected String chaveParte(String nome) {
        return PERNAS.contains(nome) ? "perna" : nome;
    }

    /**
     * Primeira morte (PLAN-0025, como a do Caldrax): o coração de pressão vai ao vivo e cai no chão para o morto, que volta
     * para pegar; para o ausente não cai. A isca só vai ao vivo. As marcas só se gastam com ele vivo.
     */
    @Override
    protected void entregarPrimeiraMorte(Player p, boolean vivo) {
        var d = DadosMonstro.de(ID);
        int coracoes = d.map(x -> (int) x.numero("coracao_primeira_morte")).orElse(0);
        int iscas = d.map(x -> (int) x.numero("isca_primeira_morte")).orElse(0);
        var coracao = new ItemStack(io.github.dyegotkrd.vaporescama.maquina.Maquinas.CORACAO_DE_PRESSAO.get(), Math.max(0, coracoes));
        if (vivo) {
            MarcaGlandula.entregarUmaVez(p, MARCA_CORACAO, coracao);
            MarcaGlandula.entregarUmaVez(p, MARCA_ISCA, new ItemStack(VaporEscama.ISCA_DE_ARANHA_CALDEIRA.get(), Math.max(0, iscas)));
        } else if (p != null && !coracao.isEmpty() && !MarcaGlandula.recebeu(p, MARCA_CORACAO)) {
            spawnAtLocation(coracao);
        }
    }

    public static final String MARCA_CORACAO = ID + "/coracao", MARCA_ISCA = ID + "/isca";

    // ------------------------------------------------------------------ luta

    @Override
    protected String ataqueAlvoNoAlto() {
        return "teia";
    }

    @Override
    protected String ataqueAlvoEntocado() {
        return "estocada";
    }

    /** A teia erguida até quem está no alto (a linha sobe até dois blocos acima dele). */
    @Override
    protected RegistroAtaque paraAlvoNoAlto(RegistroAtaque a, double dy) {
        if (a.forma() instanceof Forma.Linha l) {
            Forma f = new Forma.Linha(l.comprimento(), l.largura(), Math.max(l.altura(), dy + 2));
            return new RegistroAtaque(a.nome(), a.aviso(), a.golpe(), a.recuperacao(), a.janelaInicio(), a.janelaFim(), f, a.dano(), a.pesado());
        }
        return a;
    }

    /** Começa um ataque já com os efeitos das partes quebradas (público para os testes). */
    @Override
    public void iniciar(RegistroAtaque a) {
        estocadaQuebra = false;
        teiaPuxa = false;
        alvoBote = null;
        super.iniciar(DadosMonstro.de(ID).map(d -> efetivo(a, d)).orElse(a));
    }

    @Override
    protected void ocioso(Player alvo, DadosMonstro.Criatura d) {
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
        if (!sobrepressaoUsada && !quebrada("valvula") && getHealth() / getMaxHealth() < d.numero("sobrepressao_vida")) {
            iniciar(d.ataques().get("sobrepressao"));
            return;
        }
        RegistroAtaque resposta = respostaPara(alvo, d);
        if (resposta != null) {
            iniciar(resposta);
            teiaPuxa = resposta.nome().equals(ataqueAlvoNoAlto());
            estocadaQuebra = resposta.nome().equals(ataqueAlvoEntocado());
            return;
        }
        double alcanceBote = alcanceBote(d);
        List<Regras.Opcao> opcoes = d.escolha().stream()
                .map(o -> o.ataque().equals("bote") ? new Regras.Opcao(o.ataque(), o.distMin(), Math.min(o.distMax(), alcanceBote), o.peso()) : o)
                .toList();
        String escolhido = Regras.escolher(opcoes, distanceTo(alvo), List.copyOf(ultimos), acaso);
        if (escolhido == null) {
            escolhido = Regras.escolher(opcoes, distanceTo(alvo), List.of(), acaso);
        }
        if (escolhido == null) {
            perseguir(alvo, d);
        } else {
            iniciar(d.ataques().get(escolhido));
        }
    }

    /** Ticks que faltam para a mira deste ataque travar no aviso; varrida, teia e bote travam, os outros seguem o alvo. */
    private double trava(String ataque, DadosMonstro.Criatura d) {
        return switch (ataque) {
            case "varrida" -> d.numero("varrida_travar_aviso");
            case "teia" -> d.numero("teia_travar_aviso");
            case "bote" -> d.numero("bote_travar_aviso");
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
            if (a.nome().equals("bote")) {
                alvoBote = alvo.position();
            }
        }
        virar(yawGolpe);
        if (tickCount % 4 == 0 && level() instanceof ServerLevel s) {
            if (a.nome().equals("teia")) {
                // o cabo-guia: a linha da teia marcada no chão
                float r = yawGolpe * Mth.DEG_TO_RAD;
                for (double t = 2; t <= 12; t += 2) {
                    s.sendParticles(ParticleTypes.CRIT, getX() - Mth.sin(r) * t, getY() + 0.3, getZ() + Mth.cos(r) * t, 1, 0, 0, 0, 0);
                }
            } else if (a.nome().equals("sobrepressao")) {
                var v = caixas.get("valvula");
                s.sendParticles(ParticleTypes.CLOUD, v.getX(), v.getY() + 0.8, v.getZ(), 3, 0.2, 0.1, 0.2, 0.05);
            }
        }
    }

    @Override
    protected void golpe(DadosMonstro.Criatura d) {
        virar(yawGolpe);
        RegistroAtaque a = maquina.ataque();
        if (a.nome().equals("bote") && maquina.ticksNoEstado() == 0) {
            saltar(a, d);
        } else if (!a.nome().equals("bote")) {
            getNavigation().stop();
        }
        if (a.nome().equals("estocada") && estocadaQuebra) {
            quebrarAFrente(d);
        }
        if (maquina.janelaAtiva()) {
            aplicarGolpe(efetivo(a, d), d);
        }
    }

    /** O bote: velocidade que cai no ponto travado (até o alcance) no começo da janela de dano. */
    private void saltar(RegistroAtaque a, DadosMonstro.Criatura d) {
        getNavigation().stop();
        if (alvoBote == null) {
            return;
        }
        double dx = alvoBote.x - getX(), dz = alvoBote.z - getZ(), dist = Math.hypot(dx, dz);
        if (dist < 1e-3) {
            return;
        }
        double alcance = Math.min(dist, alcanceBote(d));
        double dy = Mth.clamp(alvoBote.y - getY(), -d.numero("alto_altura"), d.numero("alto_altura"));
        var abaixo = getBlockPosBelowThatAffectsMyMovement();
        double atrito = onGround() ? level().getBlockState(abaixo).getFriction(level(), abaixo, this) * Salto.ATRITO_AR : Salto.ATRITO_AR;
        double[] v = Salto.velocidade(alcance, dy, Math.max(1, a.janelaInicio()), getGravity(), atrito);
        setDeltaMovement(dx / dist * v[0], v[1], dz / dist * v[0]);
        hasImpulse = true;
    }

    /** Onde o bote vai cair (testes); nulo antes do aviso do bote. */
    public Vec3 alvoBote() {
        return alvoBote;
    }

    /** A teia prende quem pega e, erguida contra quem está no alto, puxa-o para o chão na direção dela. */
    @Override
    protected void aoAtingir(Player p, RegistroAtaque a, DadosMonstro.Criatura d) {
        if (!a.nome().equals("teia")) {
            return;
        }
        p.addEffect(new MobEffectInstance(Efeitos.PRESO, (int) d.numero("teia_preso")), this);
        tocar(Sons.de(ID + ".cabo"));
        if (teiaPuxa) {
            double forca = d.numero("teia_puxao");
            Vec3 dir = new Vec3(getX() - p.getX(), 0, getZ() - p.getZ()).normalize().scale(forca);
            p.setDeltaMovement(dir.x, -forca, dir.z);
            p.hurtMarked = true; // sem isto o cliente, que move o jogador, não recebe a velocidade
        }
    }

    /** Sobrepressão é dano de vapor (a proteção térmica reduz); os outros golpes são ataque de mob. */
    @Override
    protected DamageSource fonteDano(RegistroAtaque a) {
        return a.nome().equals("sobrepressao") ? damageSources().source(io.github.dyegotkrd.vaporescama.equipamento.Habilidades.VAPOR, this)
                : damageSources().mobAttack(this);
    }

    /** Sobrepressão que chegou ao fim: a caldeira descarrega e ela cai num tombo curto; não volta a usá-la. */
    @Override
    protected void aoMudar(String anim, MaquinaEstadosChefe.Estado antes, RegistroAtaque ataqueAntes, DadosMonstro.Criatura d) {
        if (antes == MaquinaEstadosChefe.Estado.GOLPE && ataqueAntes != null && ataqueAntes.nome().equals("sobrepressao")) {
            sobrepressaoUsada = true;
            disparar(tombar((int) d.numero("tombo_curto"), d));
            return;
        }
        super.aoMudar(anim, antes, ataqueAntes, d);
    }

    // ------------------------------------------------------------------ salvar

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("sobrepressaoUsada", sobrepressaoUsada);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        sobrepressaoUsada = tag.getBoolean("sobrepressaoUsada");
    }
}
