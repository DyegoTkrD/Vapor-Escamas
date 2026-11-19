package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.Forma;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import io.github.dyegotkrd.vaporescama.combate.Regras;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamento;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * O Caldrax lutável (PLAN-0003). O servidor decide tudo por tempo e forma ({@link MaquinaEstadosChefe}, {@link Forma});
 * a animação só acompanha (Arquitetura, invariante 1). Todo número vem de {@code data/vaporescama/monstro/caldrax.json}.
 * O comum a todo monstro está em {@link Monstro} (PLAN-0010) e o de todo chefão em {@link Chefe} (PLAN-0024); aqui
 * fica o que é dele: partes (cabeça, chifre, cauda), investida, varrida, jato, superaquecimento, qual ataque responde a
 * alvo no alto e entocado, tombo pela cabeça e o que entrega na primeira morte.
 */
public class Caldrax extends Chefe {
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

    private boolean superaquecimentoUsado;
    private boolean investidaQuebra; // investida contra alvo entocado: abre caminho (Fase 7)
    private double acumuloCabeca;

    public Caldrax(EntityType<? extends Caldrax> tipo, Level nivel) {
        super(tipo, nivel);
        definirPartes(cabeca, chifre, cauda);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<String> disparaveis() {
        return DISPARAVEIS;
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

    /** Alvo no alto: jato, com o cone erguido até ele. */
    @Override
    protected String ataqueAlvoNoAlto() {
        return "jato";
    }

    /** Alvo entocado: investida que quebra blocos fracos. */
    @Override
    protected String ataqueAlvoEntocado() {
        return "investida";
    }

    @Override
    protected RegistroAtaque paraAlvoNoAlto(RegistroAtaque j, double dy) {
        if (j.forma() instanceof Forma.Cone c) {
            Forma erguido = new Forma.Cone(c.alcance(), c.abertura(), c.alturaMin(), Math.max(c.alturaMax(), dy + 2));
            return new RegistroAtaque(j.nome(), j.aviso(), j.golpe(), j.recuperacao(), j.janelaInicio(), j.janelaFim(),
                    erguido, j.dano(), j.pesado());
        }
        return j;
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

    /** Golpe na cabeça: acumula tombo; no aviso do superaquecimento, derruba. */
    @Override
    protected void golpeEmCaixa(ParteMonstro parte, DamageSource fonte, float limitado, DadosMonstro.Criatura d) {
        if (!parte.nome.equals("cabeca")) {
            return;
        }
        boolean jogador = fonte.getEntity() instanceof Player;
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
            // tombo_extra do Caçador (PLAN-0011) multiplica junto do atordoar; a imunidade de tombo continua valendo
            double perk = fonte.getEntity() instanceof Player p ? io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.perk(p, "tombo_extra") : 0;
            acumuloCabeca += limitado * fator * (1 + perk);
            if (acumuloCabeca >= d.numero("tombo_dano_cabeca")) {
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

    /**
     * Primeira morte (PLAN-0007, PLAN-0014): a glândula garantida vai ao vivo e cai no chão para o morto, que está ali e
     * volta para pegar; para o ausente não cai (outro a pegaria). A marca só se gasta com ele vivo. A isca grátis só vai
     * ao vivo (PLAN-0014, rodada 1: no chão, qualquer um a pegava e a marca seguia livre, num ciclo sem fim).
     */
    @Override
    protected void entregarPrimeiraMorte(Player p, boolean vivo) {
        int primeira = DadosMonstro.de(ID).map(d -> (int) d.numero("glandula_primeira_morte")).orElse(0);
        int iscas = DadosMonstro.de(ID).map(d -> (int) d.numero("isca_primeira_morte")).orElse(0);
        if (vivo) {
            io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula.entregar(p, primeira);
        } else if (p != null && primeira > 0 && !io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula.recebeu(p)) {
            spawnAtLocation(new ItemStack(io.github.dyegotkrd.vaporescama.maquina.Maquinas.GLANDULA_DE_PRESSAO.get(), primeira));
        }
        if (vivo) {
            io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula.entregarUmaVez(p,
                    io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula.ISCA_RECEBIDA.get(),
                    new ItemStack(VaporEscama.ISCA_DE_CALDRAX.get(), Math.max(0, iscas)));
        }
    }

    // ------------------------------------------------------------------ salvar

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("superaquecimentoUsado", superaquecimentoUsado);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        superaquecimentoUsado = tag.getBoolean("superaquecimentoUsado");
    }
}
