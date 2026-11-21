package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.ConfigServidor;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.Feixe;
import io.github.dyegotkrd.vaporescama.combate.Forma;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import io.github.dyegotkrd.vaporescama.combate.Regras;
import io.github.dyegotkrd.vaporescama.combate.Vetor;
import io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * A Vespa-rainha de latão, chefão 5 (PLAN-0035): o primeiro que voa. Todo número vem de {@code monstro/vespa_rainha.json};
 * o que é de todo chefão está em {@link Chefe}. Voa como a {@link AveDeFole} ({@link FlyingMoveControl}), pairando
 * {@code altura_voo} acima do alvo e {@code distancia_voo} de lado; o servidor move o corpo nos golpes que viajam.
 *
 * <ul>
 *   <li>{@code mergulho}: trava o ponto no fim do aviso e desce em diagonal até ele. Acertou: recupera no ar. Errou:
 *       crava o ferrão e fica {@code ferrao_cravado} ticks no chão (a janela da espada); sem o ferrão, cai tonta.</li>
 *   <li>{@code rajada}: feixe até o alvo travado ({@link Feixe}); exige linha de visão (a cobertura segura).</li>
 *   <li>{@code rasante}: recua e baixa a {@code rasante_altura} do chão, e atravessa a linha; sem as asas, curta.</li>
 *   <li>{@code zumbido}: pousada ou cravada, em volta, através de parede; empurra. Contra alvo entocado ela pousa em cima
 *       do abrigo e cada pulso quebra o que está sob ela até {@code entocado_dureza_max}.</li>
 *   <li>{@code ferroadas}: abaixo de {@code ferroadas_vida}, {@code ferroadas_quantidade} mergulhos seguidos; só o último crava.</li>
 * </ul>
 * Asas quebradas: voa a {@code altura_voo_ferida} e o mergulho perde o pesado. Ferrão quebrado: sem veneno e o mergulho
 * vira pancada de corpo ({@code mergulho_sem_ferrao_dano}).
 */
public class VespaRainha extends Chefe {
    public static final String ID = "vespa_rainha";
    public static final List<String> PARTES = List.of("asas", "ferrao");
    public static final List<String> ATAQUES = List.of("mergulho", "rajada", "rasante", "zumbido", "ferroadas");
    /** Toda animação além do idle e do walk: as ferroadas não têm recuperação (encadeiam); o mergulho errado crava. */
    public static final List<String> DISPARAVEIS;

    static {
        List<String> l = new ArrayList<>(animacoesDeLuta(ATAQUES, PARTES));
        l.remove("recover.ferroadas");
        l.add("stagger");
        l.add("cravada");
        DISPARAVEIS = List.copyOf(l);
    }

    public static final String MARCA_GIROSCOPIO = ID + "/giroscopio";

    private static final EntityDataAccessor<Integer> ESTAGIO_ASAS = SynchedEntityData.defineId(VespaRainha.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ESTAGIO_FERRAO = SynchedEntityData.defineId(VespaRainha.class, EntityDataSerializers.INT);
    /** Cravada no chão: o cliente põe a caixa do ferrão no mesmo lugar que o servidor (senão o golpe é recusado). */
    private static final EntityDataAccessor<Boolean> CRAVADA = SynchedEntityData.defineId(VespaRainha.class, EntityDataSerializers.BOOLEAN);

    private final ParteMonstro asaEsq, asaDir, ferrao;
    /** No chão (cravada, tonta, pousada no abrigo ou no zumbido que vem depois): a gravidade age. */
    private boolean pousada;
    /** Pousada em cima do abrigo de quem está entocado: o zumbido quebra o que está embaixo. */
    private boolean entocada;
    /** O ponto do mergulho e do rasante: o alvo até a trava. */
    private Vec3 ponto;
    /** Para onde a rajada sopra (do corpo até o alvo travado). */
    private Vec3 eixoRajada;
    /** Começo do rasante, no chão do ponto travado, e quanto da linha ela já percorreu. */
    private Vec3 origemRasante;
    private double percorrido;
    private boolean acertou;
    private int ferroadasFeitas;

    public VespaRainha(EntityType<? extends VespaRainha> tipo, Level nivel) {
        super(tipo, nivel);
        moveControl = new FlyingMoveControl(this, 20, true);
        setNoGravity(true); // nasce pairando (no núcleo, no alto da colmeia), antes do primeiro tick da IA
        // As duas asas são uma parte só ("o par é uma parte"): duas caixas com o mesmo nome (posições em posicionarPartes).
        asaEsq = new ParteMonstro(this, "asas", 2.5f, 0.6f);
        asaDir = new ParteMonstro(this, "asas", 2.5f, 0.6f);
        ferrao = new ParteMonstro(this, "ferrao", 0.8f, 0.7f);
        definirPartes(asaEsq, asaDir, ferrao);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<String> disparaveis() {
        return DISPARAVEIS;
    }

    /** O voo exige o atributo; o valor vem do JSON no primeiro tick. Perseguição pela arena inteira, como a aranha. */
    public static AttributeSupplier.Builder atributos() {
        return Chefe.atributos().add(Attributes.FLYING_SPEED).add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected PathNavigation createNavigation(Level nivel) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, nivel);
        nav.setCanOpenDoors(false);
        nav.setCanFloat(true);
        nav.setCanPassDoors(true);
        return nav;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder dados) {
        super.defineSynchedData(dados);
        dados.define(ESTAGIO_ASAS, 0);
        dados.define(ESTAGIO_FERRAO, 0);
        dados.define(CRAVADA, false);
    }

    @Override
    protected EntityDataAccessor<Integer> estagioDe(String parte) {
        return switch (parte) {
            case "asas" -> ESTAGIO_ASAS;
            case "ferrao" -> ESTAGIO_FERRAO;
            default -> throw new IllegalArgumentException("sem parte: " + parte);
        };
    }

    @Override
    protected void aplicarDados(DadosMonstro.Criatura d) {
        super.aplicarDados(d);
        getAttribute(Attributes.FLYING_SPEED).setBaseValue(d.velocidade());
    }

    // ------------------------------------------------------------------ estado (públicos para os testes)

    public boolean pousada() {
        return pousada;
    }

    public boolean cravada() {
        return entityData.get(CRAVADA);
    }

    public boolean entocada() {
        return entocada;
    }

    /** A altura em que voa acima do alvo: mais baixa sem as asas, ao alcance da espada. */
    public double alturaVoo(DadosMonstro.Criatura d) {
        return d.numero(quebrada("asas") ? "altura_voo_ferida" : "altura_voo");
    }

    /** Segura os ataques por {@code ticks} (os testes de voo veem o pairar sem um mergulho no meio). */
    public void pausar(int ticks) {
        pausa = ticks;
    }

    // ------------------------------------------------------------------ partes

    @Override
    protected void posicionarPartes() {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw);
        // Medidas do modelo na prévia (scratchpad do PLAN-0035, medir.py): asas de 0,2 a 1,6 à frente, de 0,6 a 3,5 de lado e
        // de 1,8 a 2,3 de altura; ferrão de 2,1 a 2,8 atrás, de 0,4 a 0,7 de altura; cravada, de 1,8 a 2,2 à frente, no chão.
        colocar(asaEsq, fx, fz, 0.9, -2.05, 1.75); // lado esquerdo do modelo (+X) é direita negativa
        colocar(asaDir, fx, fz, 0.9, 2.05, 1.75);
        if (cravada()) {
            colocar(ferrao, fx, fz, 2.0, 0, 0); // dobrado para a frente por baixo e enterrado: à frente da caixa do corpo
        } else {
            colocar(ferrao, fx, fz, -2.5, 0, 0.25); // ponta do abdômen, atrás e embaixo
        }
    }

    /** Asa quebrada solta {@code asas_quebra_asas} asas de latão; ferrão, {@code ferroes_quebra_ferrao} ferrões. */
    @Override
    protected void aoQuebrar(ParteMonstro parte, DadosMonstro.Criatura d) {
        if (parte.nome.equals("asas")) {
            soltar(parte, new ItemStack(VaporEscama.ASA_DE_LATAO.get(), (int) d.numero("asas_quebra_asas")));
        } else {
            soltar(parte, new ItemStack(VaporEscama.FERRAO_DE_LATAO.get(), (int) d.numero("ferroes_quebra_ferrao")));
        }
    }

    /** Sem asas, o mergulho perde o pesado e o rasante vira salto curto; sem ferrão, o mergulho é pancada de corpo. */
    @Override
    protected RegistroAtaque efetivo(RegistroAtaque a, DadosMonstro.Criatura d) {
        if (a.nome().equals("mergulho")) {
            double dano = quebrada("ferrao") ? d.numero("mergulho_sem_ferrao_dano") : a.dano();
            boolean pesado = a.pesado() && !quebrada("asas");
            return new RegistroAtaque(a.nome(), a.aviso(), a.golpe(), a.recuperacao(), a.janelaInicio(), a.janelaFim(), a.forma(), dano, pesado);
        }
        if (a.nome().equals("rasante") && quebrada("asas") && a.forma() instanceof Forma.Linha l) {
            Forma f = new Forma.Linha(Math.min(l.comprimento(), d.numero("rasante_ferida")), l.largura(), l.altura());
            return new RegistroAtaque(a.nome(), a.aviso(), a.golpe(), a.recuperacao(), a.janelaInicio(), a.janelaFim(), f, a.dano(), a.pesado());
        }
        return a;
    }

    /** O par de asas e o ferrão: uma descoberta cada (padrão). Primeira morte: o giroscópio, como o coração da aranha. */
    @Override
    protected void entregarPrimeiraMorte(Player p, boolean vivo) {
        int n = DadosMonstro.de(ID).map(x -> (int) x.numero("giroscopio_primeira_morte")).orElse(0);
        var giroscopio = new ItemStack(VaporEscama.GIROSCOPIO_DA_RAINHA.get(), Math.max(0, n));
        if (vivo) {
            MarcaGlandula.entregarUmaVez(p, MARCA_GIROSCOPIO, giroscopio);
        } else if (p != null && !giroscopio.isEmpty() && !MarcaGlandula.recebeu(p, MARCA_GIROSCOPIO)) {
            spawnAtLocation(giroscopio);
        }
    }

    // ------------------------------------------------------------------ respostas

    /** No alto não há resposta própria: mergulho e rasante miram em três dimensões e a pegam igual. */
    @Override
    protected String ataqueAlvoNoAlto() {
        return "mergulho";
    }

    @Override
    protected String ataqueAlvoEntocado() {
        return "zumbido";
    }

    /** Só "entocado" (teto sobre quem ela persegue): o zumbido, pousada em cima. Sem caminho não diz nada a quem voa. */
    @Override
    public RegistroAtaque respostaPara(Player alvo, DadosMonstro.Criatura d) {
        return pouso(alvo, d) != null ? d.ataques().get(ataqueAlvoEntocado()) : null;
    }

    /**
     * Onde pousar em cima do abrigo de quem está entocado: bloco sólido até {@code entocado_teto} acima da cabeça dele, e
     * o primeiro ar acima desse bloco. Nulo: céu aberto sobre ele. (GameTest não vê o céu, por isso não é {@code canSeeSky}.)
     */
    public BlockPos pouso(Player alvo, DadosMonstro.Criatura d) {
        BlockPos.MutableBlockPos p = BlockPos.containing(alvo.getX(), alvo.getEyeY(), alvo.getZ()).mutable();
        int teto = (int) d.numero("entocado_teto");
        for (int i = 1; i <= teto; i++) {
            p.move(0, 1, 0);
            if (!level().getBlockState(p).getCollisionShape(level(), p).isEmpty()) {
                while (!level().getBlockState(p).getCollisionShape(level(), p).isEmpty() && p.getY() < level().getMaxBuildHeight()) {
                    p.move(0, 1, 0);
                }
                return p.immutable();
            }
        }
        return null;
    }

    /** A "longe" lê a distância horizontal (como a escolha da ave): subir uma torre não é fugir. */
    @Override
    public double distanciaLonge(Player p) {
        return Math.hypot(p.getX() - getX(), p.getZ() - getZ());
    }

    // ------------------------------------------------------------------ voo e luta

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        setNoGravity(!pousada);
        var estado = maquina.estado();
        if (estado == MaquinaEstadosChefe.Estado.RECUPERACAO && !pousada && ponto != null) {
            getMoveControl().setWantedPosition(getX(), ponto.y + alturaVooAgora(), getZ(), 1.0); // decola
        }
    }

    private double alturaVooAgora() {
        return DadosMonstro.de(ID).map(this::alturaVoo).orElse(0.0);
    }

    /** Parada no ar onde está (sem destino o voo não segura a altura). */
    private void pairar() {
        if (!pousada) {
            getMoveControl().setWantedPosition(getX(), getY(), getZ(), 1.0);
        }
    }

    /** Move direto até {@code destino}, chegando em {@code ticks}: o mergulho e o rasante não dependem do controle de voo. */
    private void mover(Vec3 destino, int ticks) {
        Vec3 passo = destino.subtract(position()).scale(1.0 / Math.max(1, ticks));
        getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
        move(MoverType.SELF, passo);
        setDeltaMovement(Vec3.ZERO);
    }

    @Override
    protected void perseguir(Player alvo, DadosMonstro.Criatura d) {
        Vec3 lado = position().subtract(alvo.position()).multiply(1, 0, 1);
        lado = lado.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : lado.normalize();
        Vec3 voo = alvo.position().add(lado.scale(d.numero("distancia_voo"))).add(0, alturaVoo(d), 0);
        getMoveControl().setWantedPosition(voo.x, voo.y, voo.z, 1.0);
    }

    @Override
    protected double distanciaDeEscolha(Player alvo) {
        return Math.hypot(alvo.getX() - getX(), alvo.getZ() - getZ());
    }

    /** As ferroadas só abaixo de {@code ferroadas_vida}. */
    @Override
    public List<Regras.Opcao> escolha(DadosMonstro.Criatura d) {
        return getHealth() / getMaxHealth() < d.numero("ferroadas_vida") ? d.escolha() : sem(d.escolha(), "ferroadas");
    }

    @Override
    protected void ocioso(Player alvo, DadosMonstro.Criatura d) {
        if (alvo == null) {
            pairar();
            return;
        }
        getLookControl().setLookAt(alvo, 30f, 30f);
        BlockPos pouso = pouso(alvo, d);
        if (pouso != null) {
            Vec3 alvoPouso = Vec3.atBottomCenterOf(pouso);
            if (pousada && entocada) {
                if (pausa > 0) {
                    pausa--;
                } else {
                    iniciar(d.ataques().get("zumbido"));
                }
                return;
            }
            pousada = false;
            getMoveControl().setWantedPosition(alvoPouso.x, alvoPouso.y + 0.5, alvoPouso.z, 1.0);
            if (Math.hypot(alvoPouso.x - getX(), alvoPouso.z - getZ()) < 1.0 && Math.abs(getY() - alvoPouso.y) < 1.5) {
                setPos(alvoPouso.x, alvoPouso.y, alvoPouso.z);
                setDeltaMovement(Vec3.ZERO);
                pousada = true;
                entocada = true;
            }
            return;
        }
        pousada = false; // decola
        entocada = false;
        super.ocioso(alvo, d);
    }

    /** Começa um ataque já com os efeitos das partes quebradas (público para os testes). Fora da cadeia, as ferroadas recomeçam a conta. */
    @Override
    public void iniciar(RegistroAtaque a) {
        ferroadasFeitas = 0; // um tombo no meio da cadeia não encurta a próxima (revisão, rodada 1)
        comecar(a);
    }

    private void comecar(RegistroAtaque a) {
        ponto = null;
        eixoRajada = null;
        origemRasante = null;
        percorrido = 0;
        acertou = false;
        super.iniciar(DadosMonstro.de(ID).map(d -> efetivo(a, d)).orElse(a));
    }

    private double trava(String ataque, DadosMonstro.Criatura d) {
        return switch (ataque) {
            case "mergulho", "ferroadas" -> d.numero("mergulho_travar_aviso");
            case "rajada" -> d.numero("rajada_travar_aviso");
            case "rasante" -> d.numero("rasante_travar_aviso");
            default -> 0;
        };
    }

    @Override
    protected void aviso(Player alvo, DadosMonstro.Criatura d) {
        getNavigation().stop();
        RegistroAtaque a = maquina.ataque();
        int falta = a.aviso() - maquina.ticksNoEstado();
        if (alvo != null && falta > trava(a.nome(), d)) {
            yawGolpe = direcao(alvo);
            ponto = alvo.position();
            eixoRajada = alvo.position().add(0, alvo.getBbHeight() / 2, 0).subtract(position());
        }
        virar(yawGolpe);
        if (a.nome().equals("rasante") && ponto != null) {
            // recua pela linha até rasante_recuo do ponto e baixa a rasante_altura do chão dele
            float r = yawGolpe * Mth.DEG_TO_RAD;
            double recuo = d.numero("rasante_recuo");
            mover(new Vec3(ponto.x + Mth.sin(r) * recuo, ponto.y + d.numero("rasante_altura"), ponto.z - Mth.cos(r) * recuo), falta);
        } else {
            pairar();
        }
        if (tickCount % 4 == 0 && level() instanceof ServerLevel s && a.nome().equals("rajada")) {
            s.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.3, getZ(), 2, 0.2, 0.1, 0.2, 0.01); // o abdômen estala
        }
    }

    @Override
    protected void golpe(DadosMonstro.Criatura d) {
        getNavigation().stop();
        virar(yawGolpe);
        RegistroAtaque a = maquina.ataque();
        RegistroAtaque e = efetivo(a, d);
        int t = maquina.ticksNoEstado();
        switch (a.nome()) {
            case "mergulho", "ferroadas" -> {
                if (ponto != null) {
                    mover(ponto, a.golpe() - t);
                }
            }
            case "rasante" -> {
                if (origemRasante == null) {
                    origemRasante = new Vec3(getX(), ponto != null ? ponto.y : getY(), getZ());
                }
                double comprimento = ((Forma.Linha) e.forma()).comprimento(), passo = comprimento / a.golpe();
                float r = yawGolpe * Mth.DEG_TO_RAD;
                mover(position().add(-Mth.sin(r) * passo, 0, Mth.cos(r) * passo), 1);
                // o trecho é o que ela andou de fato: parada numa parede, o rasante não passa dela (revisão, rodada 1)
                Vec3 feito = position().subtract(origemRasante);
                percorrido = Math.min(comprimento, Math.max(0, -Mth.sin(r) * feito.x + Mth.cos(r) * feito.z));
            }
            default -> pairar();
        }
        if (maquina.janelaAtiva()) {
            aplicarGolpe(e, d);
        }
    }

    /**
     * A rajada é um feixe até o alvo travado, e só pega quem ela vê (os pilares da colmeia são cobertura). O rasante só
     * pega o trecho da linha que ela já percorreu. O resto (caixas do mergulho e do zumbido em volta dela) é o padrão.
     */
    @Override
    protected boolean naForma(RegistroAtaque a, Vetor origem, float yaw, Player p) {
        if (a.nome().equals("rajada") && a.forma() instanceof Forma.Cone c) {
            return eixoRajada != null && hasLineOfSight(p) && Feixe.contem(origem, new Vetor(eixoRajada.x, eixoRajada.y, eixoRajada.z),
                    new Vetor(p.getX(), p.getY() + p.getBbHeight() / 2, p.getZ()), c.alcance(), c.abertura());
        }
        if (a.nome().equals("rasante") && a.forma() instanceof Forma.Linha l && origemRasante != null) {
            Forma trecho = new Forma.Linha(Math.min(l.comprimento(), percorrido + 1.5), l.largura(), l.altura());
            return trecho.contem(new Vetor(origemRasante.x, origemRasante.y, origemRasante.z), yawGolpe, new Vetor(p.getX(), p.getY() + 0.1, p.getZ()));
        }
        return super.naForma(a, origem, yaw, p);
    }

    /** Mergulho e ferroadas que acertam: veneno (sem o ferrão, não); o zumbido empurra. */
    @Override
    protected void aoAcertar(Player p, RegistroAtaque a, DadosMonstro.Criatura d) {
        if (a.nome().equals("mergulho") || a.nome().equals("ferroadas")) {
            acertou = true;
            if (!quebrada("ferrao")) {
                p.addEffect(new MobEffectInstance(MobEffects.POISON, (int) d.numero("veneno_ticks"), (int) d.numero("veneno_nivel")), this);
            }
        } else if (a.nome().equals("zumbido")) {
            p.knockback(d.numero("zumbido_empurrao"), getX() - p.getX(), getZ() - p.getZ());
            p.hurtMarked = true; // sem isto o cliente, que move o jogador, não recebe o empurrão
        }
    }

    /**
     * Fim do golpe: o mergulho que errou crava (ou tonteia, sem ferrão); as ferroadas encadeiam até a última, que crava se
     * errar; o zumbido no abrigo quebra o que está embaixo. Fim da janela no chão com alguém perto: o zumbido.
     */
    @Override
    protected void aoMudar(String anim, MaquinaEstadosChefe.Estado antes, RegistroAtaque ataqueAntes, DadosMonstro.Criatura d) {
        if (antes == MaquinaEstadosChefe.Estado.GOLPE && ataqueAntes != null) {
            String n = ataqueAntes.nome();
            if (n.equals("zumbido") && entocada) {
                quebrarAbaixo(d);
            }
            if (n.equals("ferroadas") && ++ferroadasFeitas < d.numero("ferroadas_quantidade")) {
                super.aoMudar(anim, antes, ataqueAntes, d);
                pausa = 0;
                comecar(d.ataques().get("ferroadas"));
                return;
            }
            if (n.equals("mergulho") || n.equals("ferroadas")) {
                ferroadasFeitas = 0;
                if (!acertou) {
                    cravar(d);
                    return;
                }
            }
        }
        if (antes == MaquinaEstadosChefe.Estado.TOMBO) {
            entityData.set(CRAVADA, false);
            super.aoMudar(anim, antes, ataqueAntes, d);
            if (pousada && alguemNoZumbido(d)) {
                iniciar(d.ataques().get("zumbido"));
            }
            return;
        }
        super.aoMudar(anim, antes, ataqueAntes, d);
    }

    /** Errou o mergulho: crava o ferrão ({@code ferrao_cravado} ticks no chão); sem ele, cai tonta ({@code tonta}). Público para os testes. */
    public void cravar(DadosMonstro.Criatura d) {
        boolean comFerrao = !quebrada("ferrao");
        pousada = true;
        entityData.set(CRAVADA, comFerrao);
        String anim = tombar((int) d.numero(comFerrao ? "ferrao_cravado" : "tonta"), d);
        disparar(comFerrao ? "cravada" : anim);
    }

    private boolean alguemNoZumbido(DadosMonstro.Criatura d) {
        RegistroAtaque z = d.ataques().get("zumbido");
        Vetor origem = new Vetor(getX(), getY(), getZ());
        return !level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(z.forma().alcance()),
                p -> p.isAlive() && !p.isSpectator() && !p.getAbilities().invulnerable && naForma(z, origem, yawGolpe, p)).isEmpty();
    }

    /** Pousada no abrigo, cada pulso quebra o que está sob ela até {@code entocado_dureza_max}, com a regra mobGriefing. */
    public int quebrarAbaixo(DadosMonstro.Criatura d) {
        if (!(level() instanceof ServerLevel nivel) || !ConfigServidor.CHEFE_QUEBRA_BLOCOS.get()
                || !net.neoforged.neoforge.event.EventHooks.canEntityGrief(nivel, this)) {
            return 0;
        }
        AABB c = getBoundingBox();
        double max = d.numero("entocado_dureza_max");
        int quebrados = 0;
        int y = Mth.floor(c.minY - 0.5);
        for (var pos : BlockPos.betweenClosed(Mth.floor(c.minX), y, Mth.floor(c.minZ), Mth.floor(c.maxX - 1e-6), y, Mth.floor(c.maxZ - 1e-6))) {
            BlockState estado = nivel.getBlockState(pos);
            float dureza = estado.getDestroySpeed(nivel, pos);
            if (!estado.isAir() && dureza >= 0 && dureza <= max && nivel.destroyBlock(pos, true, this)) {
                quebrados++;
            }
        }
        return quebrados;
    }

    // ------------------------------------------------------------------ queda, morte e salvar

    @Override
    public boolean causeFallDamage(float distancia, float multiplicador, DamageSource fonte) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean noChao, BlockState estado, BlockPos pos) {}

    /** Morta, cai (a IA, que segura o voo, para). */
    @Override
    public void die(DamageSource fonte) {
        setNoGravity(false);
        super.die(fonte);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("pousada", pousada);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        pousada = tag.getBoolean("pousada");
    }

    /** As asas abertas passam da caixa (envergadura 7). */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(3.0, 1.0, 3.0);
    }
}
