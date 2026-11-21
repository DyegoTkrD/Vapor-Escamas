package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.ConfigServidor;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import io.github.dyegotkrd.vaporescama.combate.Regras;
import io.github.dyegotkrd.vaporescama.dissecacao.BancadaBE;
import io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula;
import io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira;
import io.github.dyegotkrd.vaporescama.entidade.ToupeiraBroca;
import io.github.dyegotkrd.vaporescama.maquina.MaquinaProcessoBE;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.TrituradorBE;
import io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador;
import io.github.dyegotkrd.vaporescama.vapor.GerenciadorRedes;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Luta da Toupeira-broca (PLAN-0036). Arena 9×9; a toupeira olha para +Z (sul). Os seis testes de base de chefão (alvo no
 * alto, entocado, longe, vida por jogador, teto, drop por jogador) estão aqui, como na aranha, mais o estado enterrada.
 */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesToupeira {
    private TestesToupeira() {}

    private static DadosMonstro.Criatura dados() {
        return DadosMonstro.de(ToupeiraBroca.ID).orElseThrow();
    }

    /** Toupeira sem IA, com a vida base do JSON, em (x, z) do molde; o 9×9 limpo até 7 de altura antes (armadilha do repositório). */
    static ToupeiraBroca toupeira(GameTestHelper a, double x, double z) {
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, 1, 0), new BlockPos(8, 7, 8))) {
            a.setBlock(pos, Blocks.AIR);
        }
        ToupeiraBroca c = a.spawn(RegistroToupeira.TOUPEIRA_BROCA.get(), new Vec3(x, 1, z));
        c.setNoAi(true); // o teste conduz a luta
        c.mirar(0);
        c.ataqueEfetivo("broca"); // aplica os dados, como o primeiro tick
        c.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(dados().vida());
        c.setHealth((float) dados().vida());
        c.aiStep(); // posiciona as caixas das partes
        return c;
    }

    static ToupeiraBroca toupeira(GameTestHelper a) {
        return toupeira(a, 4.5, 4.5);
    }

    private static ServerPlayer jogador(GameTestHelper a, double x, double z) {
        return TestesAranha.jogador(a, x, z);
    }

    private static ServerPlayer comArma(GameTestHelper a, ItemStack arma) {
        ServerPlayer p = jogador(a, 4.5, 8.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, arma);
        return p;
    }

    private static int golpes(ToupeiraBroca c, String parte, net.minecraft.world.damagesource.DamageSource fonte, float dano, int max) {
        int n = 0;
        while (!c.quebrada(parte) && n < max) {
            c.invulnerableTime = 0;
            c.hurtParte(c.parteEntidade(parte), fonte, dano);
            n++;
        }
        return n;
    }

    /** Com a IA ligada e o jogador como alvo (o maior dano recente). */
    private static void lutar(GameTestHelper a, ToupeiraBroca c, ServerPlayer alvo) {
        c.hurt(TestesAranha.deJogador(a, alvo), 1);
        c.invulnerableTime = 0;
        c.setNoAi(false);
    }

    private static boolean ferido(ServerPlayer p) {
        return p.getHealth() < p.getMaxHealth();
    }

    private static Map<BlockPos, BlockState> blocos(GameTestHelper a) {
        Map<BlockPos, BlockState> m = new HashMap<>();
        // o piso do molde fica em y -1 (a toupeira posta em y 1 cai para y 0)
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, -1, 0), new BlockPos(8, 7, 8))) {
            m.put(pos.immutable(), a.getBlockState(pos));
        }
        return m;
    }

    private static int noChao(GameTestHelper a, Entity perto, Item item) {
        return a.getLevel().getEntitiesOfClass(ItemEntity.class, perto.getBoundingBox().inflate(8), e -> e.getItem().is(item))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    // ---------------------------------------------------------------- enterrada (Fase 1)

    /**
     * Enterrada: invisível depois do mergulho, sem colisão, fora do alcance de golpe (corpo e partes, que ficam sob o
     * piso) e sem contar o golpe para alvo nem contribuição. Antes de enterrar, o mesmo golpe tira vida (controle).
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void enterradaNaoEAlvo(GameTestHelper a) {
        ToupeiraBroca c = toupeira(a);
        ServerPlayer p = comArma(a, TestesMontagem.laminaMontada());
        ServerPlayer longe = jogador(a, 4.5, 4.5);
        longe.moveTo(a.absoluteVec(new Vec3(4.5, 1, 12.5))); // o alvo dela: a 8 blocos, ela vai por baixo
        float vida = c.getHealth();
        c.hurt(TestesAranha.deJogador(a, p), 5);
        a.assertTrue(c.getHealth() < vida, "o golpe de controle não tirou vida: o teste não prova nada");
        c.invulnerableTime = 0;
        c.hurt(TestesAranha.deJogador(a, longe), 10); // o alvo é quem fica longe
        c.invulnerableTime = 0;
        c.setNoAi(false);
        c.enterrar();
        a.runAfterDelay((int) dados().numero("mergulho") + 2, () -> {
            a.assertTrue(c.enterrada(), "desenterrou antes da hora");
            a.assertTrue(c.isInvisible(), "enterrada e visível depois do mergulho");
            a.assertTrue(c.noPhysics && !c.isPickable() && !c.isAttackable(), "enterrada com colisão ou alcançável");
            for (String parte : ToupeiraBroca.PARTES) {
                a.assertTrue(c.parteEntidade(parte).getBoundingBox().maxY < c.getY(), parte + " acima do piso com ela enterrada");
            }
            float antes = c.getHealth();
            double contribuicao = c.danoTotal(p.getUUID()), broca = c.parte("broca").vida(), garras = c.parte("garras").vida();
            c.invulnerableTime = 0;
            c.hurt(TestesAranha.deJogador(a, p), 10);
            c.hurtParte(c.parteEntidade("broca"), TestesAranha.deJogador(a, p), 10);
            c.hurtParte(c.parteEntidade("garras"), TestesAranha.deJogador(a, p), 10);
            p.attack(c);
            a.assertTrue(c.getHealth() == antes, "enterrada levou dano: " + antes + " → " + c.getHealth());
            a.assertTrue(c.parte("broca").vida() == broca && c.parte("garras").vida() == garras, "parte levou dano com ela enterrada");
            a.assertTrue(c.danoTotal(p.getUUID()) == contribuicao, "o golpe na enterrada contou como contribuição");
            c.discard();
            a.succeed();
        });
    }

    /** 100 ticks dentro de pedra, enterrada e depois fora do chão (a emersão contra quem se entoca): vida igual. */
    @GameTest(template = "piso_9x9", timeoutTicks = 260)
    public static void naoSufocaNaPedra(GameTestHelper a) {
        ToupeiraBroca c = toupeira(a);
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, 1, 0), new BlockPos(8, 4, 8))) {
            a.setBlock(pos, Blocks.STONE);
        }
        float vida = c.getHealth();
        a.runAfterDelay(100, () -> {
            a.assertFalse(c.enterrada(), "o teste devia começar fora do chão");
            a.assertTrue(c.getHealth() == vida, "sufocou fora do chão: " + vida + " → " + c.getHealth());
            c.enterrar();
        });
        a.runAfterDelay(200, () -> {
            a.assertTrue(c.getHealth() == vida, "sufocou enterrada: " + vida + " → " + c.getHealth());
            for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, 1, 0), new BlockPos(8, 4, 8))) {
                a.setBlock(pos, Blocks.AIR);
            }
            c.discard();
            a.succeed();
        });
    }

    /**
     * Emersão: o rastro segue o alvo e trava nos últimos {@code emersao_travar_aviso} ticks; quem sai do ponto depois da
     * trava escapa. Ela sai perto do ponto.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 200)
    public static void emersaoTravaOPonto(GameTestHelper a) {
        ToupeiraBroca c = toupeira(a);
        ServerPlayer p = jogador(a, 4.5, 7.5);
        var d = dados();
        RegistroAtaque emersao = d.ataques().get("emersao");
        int trava = (int) d.numero("emersao_travar_aviso");
        a.assertTrue(trava > 0 && trava < emersao.aviso(), "emersao_travar_aviso fora do aviso: o teste não prova nada");
        Vec3[] travado = new Vec3[1];
        a.runAfterDelay(70, () -> {
            lutar(a, c, p);
            c.iniciar(emersao);
            a.assertTrue(c.enterrada(), "a emersão não começou enterrada");
        });
        a.runAfterDelay(70 + emersao.aviso() - trava + 1, () -> {
            travado[0] = c.pontoTravado();
            a.assertTrue(Math.hypot(travado[0].x - p.getX(), travado[0].z - p.getZ()) < 1.5, "o rastro não seguiu o alvo: " + travado[0]);
            p.moveTo(a.absoluteVec(new Vec3(4.5, 1, 0.5))); // sai de cima do rastro
        });
        a.runAfterDelay(70 + emersao.aviso() + emersao.golpe() + 1, () -> {
            a.assertTrue(c.pontoTravado().distanceTo(travado[0]) < 0.01, "o ponto andou depois da trava: " + c.pontoTravado());
            a.assertFalse(c.enterrada(), "não emergiu");
            a.assertFalse(ferido(p), "quem saiu do ponto depois da trava levou a emersão");
            a.assertTrue(c.position().distanceTo(travado[0]) <= d.numero("emersao_busca") + 1, "saiu longe do ponto: " + c.position());
            c.discard();
            a.succeed();
        });
    }

    /** Quem fica no ponto leva a emersão (dano) e sobe ({@code emersao_impulso}). */
    @GameTest(template = "piso_9x9", timeoutTicks = 200)
    public static void emersaoPegaQuemFicaEJogaParaCima(GameTestHelper a) {
        ToupeiraBroca c = toupeira(a);
        ServerPlayer p = jogador(a, 4.5, 7.5);
        RegistroAtaque emersao = dados().ataques().get("emersao");
        a.runAfterDelay(70, () -> {
            lutar(a, c, p);
            c.iniciar(emersao);
        });
        a.runAfterDelay(70 + emersao.aviso() + 3, () -> {
            a.assertTrue(ferido(p), "quem ficou no ponto não levou a emersão");
            a.assertTrue(p.getDeltaMovement().y >= dados().numero("emersao_impulso") - 1e-6, "não subiu: " + p.getDeltaMovement());
            c.discard();
            a.succeed();
        });
    }

    /**
     * O alvo foge em círculo, sempre a 16 blocos: ela vai por baixo atrás dele e, sem alcançá-lo, emerge mesmo assim;
     * nunca fica enterrada mais de {@code enterrada_max} ticks seguidos. O círculo a mantém no lugar: fora dos chunks do
     * teste ela pararia de rodar (armadilha do repositório).
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 320)
    public static void tetoDoTempoEnterrada(GameTestHelper a) {
        ToupeiraBroca c = toupeira(a);
        ServerPlayer p = jogador(a, 4.5, 4.5);
        int max = c.enterradaMax(dados());
        int[] maior = {0}, emergiu = {0};
        boolean[] estava = {false};
        a.runAfterDelay(10, () -> lutar(a, c, p));
        for (int t = 10; t < 290; t++) {
            double ang = Math.toRadians(t * 36);
            a.runAfterDelay(t, () -> {
                p.moveTo(c.getX() + Math.sin(ang) * 16, p.getY(), c.getZ() + Math.cos(ang) * 16);
                maior[0] = Math.max(maior[0], c.ticksEnterrada());
                if (c.enterrada()) {
                    estava[0] = true;
                } else if (estava[0]) {
                    emergiu[0]++;
                    estava[0] = false;
                }
            });
        }
        a.runAfterDelay(295, () -> {
            a.assertTrue(emergiu[0] >= 1, "não emergiu sem alcançar o alvo: enterrada " + c.enterrada() + " há " + c.ticksEnterrada()
                    + ", estado " + c.maquina().estado());
            a.assertTrue(maior[0] <= max, "enterrada " + maior[0] + " ticks seguidos, teto " + max);
            c.discard();
            a.succeed();
        });
    }

    // ---------------------------------------------------------------- partes (Fase 2)

    /** A broca girando (fora da recuperação e do tombo) ricocheteia mesmo com corte 2; parada, sente o golpe. */
    @GameTest(template = "piso_9x9")
    public static void brocaGirandoRicocheteia(GameTestHelper a) {
        ToupeiraBroca c = toupeira(a);
        ServerPlayer p = comArma(a, TestesMontagem.laminaMontada());
        double broca = c.parte("broca").vida();
        c.iniciar(dados().ataques().get("broca"));
        a.assertTrue(c.maquina().estado() == MaquinaEstadosChefe.Estado.AVISO, "a broca não começou");
        float corpo = c.getHealth();
        c.hurtParte(c.parteEntidade("broca"), TestesAranha.deJogador(a, p), 10);
        a.assertValueEqual(c.parte("broca").vida(), broca, "vida da broca girando");
        float esperado = corpo - (float) Regras.ricochete(10, dados().numero("fracao_ricochete"));
        a.assertTrue(Math.abs(c.getHealth() - esperado) < 1e-3, "corpo " + c.getHealth() + ", esperado " + esperado + " (o ricochete)");
        c.maquina().tombar(60);
        c.invulnerableTime = 0;
        c.hurtParte(c.parteEntidade("broca"), TestesAranha.deJogador(a, p), 10);
        a.assertTrue(c.parte("broca").vida() < broca, "a broca parada, no tombo, não sentiu o golpe");
        a.succeed();
    }

    /**
     * Sem a broca: a emersão avisa por {@code emersao_aviso_sem_broca}, a broca bate {@code broca_dano_sem_broca} a menos,
     * o túnel vira investida na superfície (sem se enterrar), ela tomba e a broca de toupeira cai.
     */
    @GameTest(template = "piso_9x9")
    public static void brocaQuebradaCavaDevagar(GameTestHelper a) {
        ToupeiraBroca c = toupeira(a);
        var d = dados();
        ServerPlayer p = comArma(a, TestesMontagem.laminaMontada());
        a.assertTrue(d.numero("emersao_aviso_sem_broca") > d.ataques().get("emersao").aviso(), "emersao_aviso_sem_broca não cresce: o teste não prova nada");
        a.assertTrue(d.numero("brocas_quebra_broca") > 0, "brocas_quebra_broca 0 no JSON: o teste não prova nada");
        c.maquina().tombar(200);
        golpes(c, "broca", TestesAranha.deJogador(a, p), 100, 40);
        a.assertTrue(c.quebrada("broca"), "a broca não quebrou no tombo");
        a.assertValueEqual(noChao(a, c, RegistroToupeira.BROCA_DE_TOUPEIRA.get()), (int) d.numero("brocas_quebra_broca"), "brocas no chão");
        a.assertValueEqual(c.ataqueEfetivo("emersao").aviso(), (int) d.numero("emersao_aviso_sem_broca"), "aviso da emersão sem a broca");
        a.assertTrue(Math.abs(c.ataqueEfetivo("broca").dano() - (d.ataques().get("broca").dano() - d.numero("broca_dano_sem_broca"))) < 1e-9,
                "dano da broca sem a broca: " + c.ataqueEfetivo("broca").dano());
        a.assertTrue(c.maquina().estado() == MaquinaEstadosChefe.Estado.TOMBO, "quebrar a broca não derrubou");
        while (c.maquina().estado() != MaquinaEstadosChefe.Estado.OCIOSO) {
            c.maquina().tick(); // a IA está desligada: o teste acaba o tombo
        }
        c.iniciar(d.ataques().get("tunel"));
        a.assertTrue(c.maquina().estado() == MaquinaEstadosChefe.Estado.AVISO, "o túnel não começou");
        a.assertFalse(c.enterrada(), "sem a broca, o túnel se enterrou");
        c.discard();
        a.succeed();
    }

    /** Sem as garras: a patada fecha (quem está a 60° do eixo escapa) e ela fica menos tempo enterrada; a garra cai. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void garrasQuebradasFechamAPatada(GameTestHelper a) {
        ToupeiraBroca c = toupeira(a);
        var d = dados();
        double ang = Math.toRadians(60), r = 3;
        ServerPlayer antes = jogador(a, 4.5 + Math.sin(ang) * r, 4.5 + Math.cos(ang) * r);
        a.runAfterDelay(70, () -> {
            c.aplicarGolpe(c.ataqueEfetivo("patada"), d);
            a.assertTrue(ferido(antes), "a 60° do eixo, a patada inteira não pegou: o teste não prova nada");
            ServerPlayer p = comArma(a, TestesMontagem.laminaMontada());
            golpes(c, "garras", TestesAranha.deJogador(a, p), 100, 40);
            a.assertTrue(c.quebrada("garras"), "a lâmina não quebrou as garras");
            a.assertValueEqual(noChao(a, c, RegistroToupeira.GARRA_ESCAVADORA.get()), (int) d.numero("garras_quebra_garras"), "garras no chão");
            ServerPlayer depois = jogador(a, 4.5 - Math.sin(ang) * r, 4.5 + Math.cos(ang) * r);
            c.aplicarGolpe(c.ataqueEfetivo("patada"), d);
            a.assertFalse(ferido(depois), "sem as garras, a patada pegou quem estava a 60° do eixo");
            a.assertValueEqual(c.enterradaMax(d), (int) d.numero("enterrada_max_sem_garras"), "teto enterrada sem as garras");
            a.assertTrue(d.numero("enterrada_max_sem_garras") < d.numero("enterrada_max"), "o teto sem garras não é menor: o teste não prova nada");
            c.discard();
            a.succeed();
        });
    }

    /** Garras exigem lâmina: o martelo montado (corte 2) não quebra. Golpe sem jogador não quebra parte (invariante 5). */
    @GameTest(template = "piso_9x9")
    public static void parteSoQuebraPorJogadorEGarrasSoComLamina(GameTestHelper a) {
        ToupeiraBroca c = toupeira(a);
        c.maquina().tombar(200); // a broca só sente parada
        golpes(c, "broca", a.getLevel().damageSources().generic(), 30, 3); // 90 e 90: quebrariam as duas (70 e 50)
        golpes(c, "garras", a.getLevel().damageSources().generic(), 30, 3);
        a.assertFalse(c.quebrada("broca") || c.quebrada("garras"), "parte quebrou sem golpe de jogador");
        ServerPlayer p = comArma(a, TestesMontagem.marteloMontado());
        golpes(c, "garras", TestesAranha.deJogador(a, p), 100, 3); // 3 × o teto (40): quebraria
        a.assertFalse(c.quebrada("garras"), "o martelo quebrou as garras");
        golpes(c, "broca", TestesAranha.deJogador(a, p), 100, 40);
        a.assertTrue(c.quebrada("broca"), "o martelo não quebrou a broca, que não exige lâmina");
        c.discard();
        a.succeed();
    }

    /** Primeira caixa que um raio do olho até {@code alvo} atravessa (corpo e partes) e a que distância. */
    private static String primeiraAtingida(ToupeiraBroca c, Vec3 olho, Vec3 alvo, double[] distancia) {
        var caixas = new java.util.LinkedHashMap<String, AABB>();
        caixas.put("corpo", c.getBoundingBox());
        ToupeiraBroca.PARTES.forEach(n -> caixas.put(n, c.parteEntidade(n).getBoundingBox()));
        String melhor = null;
        double menor = Double.MAX_VALUE;
        for (var e : caixas.entrySet()) {
            double dist = e.getValue().contains(olho) ? 0 : e.getValue().clip(olho, alvo).map(h -> h.distanceTo(olho)).orElse(Double.MAX_VALUE);
            if (dist < menor) {
                menor = dist;
                melhor = e.getKey();
            }
        }
        distancia[0] = menor;
        return melhor;
    }

    /** Algum lugar no chão, fora do corpo, de onde o jogador alcança a parte (3 blocos) sem outra caixa na frente. */
    private static boolean alcancavel(ToupeiraBroca c, String parte) {
        Vec3 v = c.parteEntidade(parte).getBoundingBox().getCenter();
        double[] dist = new double[1];
        for (double r = 1.5; r <= 3.5; r += 0.5) {
            for (int graus = 0; graus < 360; graus += 15) {
                double ang = Math.toRadians(graus);
                Vec3 pe = new Vec3(v.x + Math.sin(ang) * r, c.getY(), v.z + Math.cos(ang) * r);
                Vec3 olho = pe.add(0, 1.62, 0);
                if (c.getBoundingBox().inflate(0.3, 0, 0.3).contains(pe.add(0, 0.1, 0))) {
                    continue; // dentro do corpo dela o jogador não fica
                }
                if (parte.equals(primeiraAtingida(c, olho, v, dist)) && dist[0] <= 3.0) {
                    return true;
                }
            }
        }
        return false;
    }

    /** As caixas batem com o modelo (armadilha do Caldrax): do chão, a broca e as garras se alcançam, cada uma por algum lado. */
    @GameTest(template = "piso_9x9")
    public static void brocaEGarrasSeAlcancamDoChao(GameTestHelper a) {
        ToupeiraBroca c = toupeira(a);
        for (String parte : ToupeiraBroca.PARTES) {
            a.assertTrue(alcancavel(c, parte), parte + " não se alcança do chão: caixa " + c.parteEntidade(parte).getBoundingBox() + ", corpo " + c.getBoundingBox());
        }
        c.discard();
        a.succeed();
    }

    // ---------------------------------------------------------------- túnel, desabamento e respostas (Fase 2)

    private static final String LOTE_GRUPO = "vaporescama_toupeira_grupo";

    @BeforeBatch(batch = LOTE_GRUPO)
    public static void antesGrupo(ServerLevel n) { Jogadores.nenhum(n); }
    @AfterBatch(batch = LOTE_GRUPO)
    public static void depoisGrupo(ServerLevel n) { Jogadores.nenhum(n); }

    /**
     * Lotes próprios para os golpes de área: o desabamento marca todo jogador a {@code raio_covil} (21) e o túnel vai a 20
     * blocos, o que alcança os jogadores dos testes vizinhos da grade (a varrida do Caldrax falhou por isso). E o túnel, na
     * posição dele na grade do lote padrão, caía num chunk que não roda entidade ({@code tickCount} 0).
     */
    private static final String LOTE_TUNEL = "vaporescama_toupeira_tunel", LOTE_ALTO = "vaporescama_toupeira_alto",
            LOTE_INTACTO = "vaporescama_toupeira_intacto";

    @BeforeBatch(batch = LOTE_TUNEL)
    public static void antesTunel(ServerLevel n) { Jogadores.nenhum(n); }
    @AfterBatch(batch = LOTE_TUNEL)
    public static void depoisTunel(ServerLevel n) { Jogadores.nenhum(n); }
    @BeforeBatch(batch = LOTE_ALTO)
    public static void antesAlto(ServerLevel n) { Jogadores.nenhum(n); }
    @AfterBatch(batch = LOTE_ALTO)
    public static void depoisAlto(ServerLevel n) { Jogadores.nenhum(n); }
    @BeforeBatch(batch = LOTE_INTACTO)
    public static void antesIntacto(ServerLevel n) { Jogadores.nenhum(n); }
    @AfterBatch(batch = LOTE_INTACTO)
    public static void depoisIntacto(ServerLevel n) { Jogadores.nenhum(n); }

    /** Desabamento: uma caixa por jogador, onde ele estava no começo do aviso; quem sai dela escapa, quem fica leva. */
    @GameTest(template = "piso_9x9", timeoutTicks = 200, batch = LOTE_GRUPO)
    public static void desabamentoUmaCaixaPorJogador(GameTestHelper a) {
        ToupeiraBroca c = toupeira(a);
        ServerPlayer fica = jogador(a, 1.5, 7.5), sai = jogador(a, 7.5, 7.5);
        RegistroAtaque des = dados().ataques().get("desabamento");
        a.runAfterDelay(70, () -> {
            lutar(a, c, fica);
            Vec3 pf = fica.position(), ps = sai.position();
            c.iniciar(des);
            var pontos = c.pontosDesabamento();
            a.assertValueEqual(pontos.size(), 2, "caixas do desabamento");
            a.assertTrue(pontos.stream().anyMatch(v -> v.distanceTo(pf) < 0.01) && pontos.stream().anyMatch(v -> v.distanceTo(ps) < 0.01),
                    "as caixas não estão onde os jogadores estavam: " + pontos);
            a.assertTrue(c.enterrada(), "o desabamento não começou enterrado");
        });
        a.runAfterDelay(75, () -> sai.moveTo(a.absoluteVec(new Vec3(7.5, 1, 1.5)))); // 6 blocos: fora da caixa dele
        a.runAfterDelay(70 + des.aviso() + des.golpe() + 3, () -> {
            a.assertTrue(ferido(fica), "quem ficou não levou o entulho");
            a.assertFalse(ferido(sai), "quem saiu da caixa levou o entulho");
            a.assertFalse(c.enterrada(), "não saiu do chão depois do desabamento");
            c.discard();
            a.succeed();
        });
    }

    /** O túnel: a linha longa sob o piso pega quem está nela, a mais de 12 blocos, e derruba ({@code tunel_impulso}). */
    @GameTest(template = "piso_9x9", timeoutTicks = 200, batch = LOTE_TUNEL)
    public static void tunelPegaNaLinhaLonge(GameTestHelper a) {
        ToupeiraBroca c = toupeira(a);
        var d = dados();
        RegistroAtaque tunel = d.ataques().get("tunel");
        a.assertTrue(tunel.forma().alcance() > 12, "túnel até 12 blocos: o teste não prova a busca longa");
        ServerPlayer longe = jogador(a, 4.5, 4.5), fora = jogador(a, 8.5, 6.5);
        a.runAfterDelay(70, () -> {
            // Só agora longe: dentro do molde o servidor o avança e a invulnerabilidade de quem nasce acaba.
            longe.moveTo(a.absoluteVec(new Vec3(4.5, 1, 4.5 + tunel.forma().alcance() - 1)));
            lutar(a, c, longe);
            c.iniciar(tunel);
            a.assertTrue(c.enterrada(), "o túnel não começou enterrado");
        });
        // Longe do molde, o jogador fica na área de outro teste: o que vale é quem o feriu, a toupeira, depois do aviso.
        a.runAfterDelay(70 + tunel.aviso() - 1, () -> {
            longe.setHealth(longe.getMaxHealth());
            longe.setLastHurtByMob(null);
        });
        a.runAfterDelay(70 + tunel.aviso() + tunel.golpe() + 3, () -> {
            a.assertTrue(ferido(longe) && longe.getLastHurtByMob() == c, "quem estava na linha, longe, não levou o túnel: " + longe.getLastHurtByMob());
            a.assertFalse(ferido(fora), "quem estava fora da linha levou o túnel");
            a.assertFalse(c.enterrada(), "não saiu do chão depois do túnel: " + c.maquina().estado() + " " + c.maquina().ticksNoEstado() + " há " + c.ticksEnterrada());
            c.discard();
            a.succeed();
        });
    }

    /** No alto (pilar de 6): a resposta é o desabamento, que vem do teto e pega quem subiu. */
    @GameTest(template = "piso_9x9", timeoutTicks = 200, batch = LOTE_ALTO)
    public static void alvoNoAltoLevaODesabamento(GameTestHelper a) {
        ToupeiraBroca c = toupeira(a);
        for (int y = 1; y <= 6; y++) {
            a.setBlock(new BlockPos(4, y, 8), Blocks.STONE);
        }
        ServerPlayer p = jogador(a, 4.5, 8.5);
        var d = dados();
        // No alto e além de raio_covil, o desabamento não o marcaria: ela não responde com ele (vai por baixo).
        p.moveTo(a.absoluteVec(new Vec3(4.5, 7, 4.5 + d.numero("raio_covil") + 4)));
        RegistroAtaque longe = c.respostaPara(p, d);
        a.assertTrue(longe == null || !longe.nome().equals("desabamento"), "no alto e longe, desabamento que não marca ninguém");
        p.moveTo(a.absoluteVec(new Vec3(4.5, 7, 8.5)));
        RegistroAtaque des = d.ataques().get("desabamento");
        a.runAfterDelay(70, () -> {
            RegistroAtaque resposta = c.respostaPara(p, d);
            a.assertTrue(resposta != null && resposta.nome().equals("desabamento"), "no alto devia vir o desabamento: " + resposta);
            lutar(a, c, p); // o ocioso escolhe a resposta
        });
        a.runAfterDelay(70 + des.aviso() + des.golpe() + 3, () -> {
            a.assertTrue(ferido(p), "o desabamento não pegou quem está no pilar");
            for (int y = 1; y <= 6; y++) {
                a.setBlock(new BlockPos(4, y, 8), Blocks.AIR);
            }
            c.discard();
            a.succeed();
        });
    }

    /**
     * Entocado numa caixa de obsidiana: a resposta é a emersão, que vem de baixo e não exige visão; nenhum bloco muda,
     * nem o da caixa.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 200)
    public static void entocadoLevaAEmersaoSemQuebrarBloco(GameTestHelper a) {
        ToupeiraBroca c = toupeira(a, 4.5, 2.5);
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(3, 1, 6), new BlockPos(5, 3, 8))) {
            a.setBlock(pos, Blocks.OBSIDIAN);
        }
        a.setBlock(new BlockPos(4, 1, 7), Blocks.AIR);
        a.setBlock(new BlockPos(4, 2, 7), Blocks.AIR);
        ServerPlayer p = jogador(a, 4.5, 7.5);
        p.setOnGround(true);
        var d = dados();
        var antes = blocos(a);
        RegistroAtaque emersao = d.ataques().get("emersao");
        a.runAfterDelay(70, () -> {
            RegistroAtaque resposta = c.respostaPara(p, d);
            a.assertTrue(resposta != null && resposta.nome().equals("emersao"), "entocado devia vir a emersão: " + resposta);
            lutar(a, c, p);
            c.iniciar(resposta);
        });
        a.runAfterDelay(70 + emersao.aviso() + emersao.golpe() + 1, () -> {
            a.assertTrue(ferido(p), "a emersão não pegou quem está entocado");
            var depois = blocos(a);
            antes.forEach((pos, estado) -> a.assertTrue(depois.get(pos) == estado, "bloco mudou em " + pos + ": " + estado + " → " + depois.get(pos)));
            for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(3, 1, 6), new BlockPos(5, 3, 8))) {
                a.setBlock(pos, Blocks.AIR);
            }
            c.discard();
            a.succeed();
        });
    }

    /**
     * Longe (além de {@code enterrar_distancia}): ela vai por baixo, mais rápido que em cima ({@code velocidade_enterrada}).
     * Anda dentro do molde: fora dos chunks do teste ela pararia de rodar.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 200)
    public static void longeVaiPorBaixoMaisRapido(GameTestHelper a) {
        ToupeiraBroca c = toupeira(a, 4.5, 1.0);
        var d = dados();
        ServerPlayer p = jogador(a, 4.5, 4.5);
        p.moveTo(a.absoluteVec(new Vec3(4.5, 1, 1.0 + d.numero("enterrar_distancia") + 1)));
        a.assertTrue(d.numero("velocidade_enterrada") > d.velocidade(), "enterrada não é mais rápida que em cima: o teste não prova nada");
        // Pelos ticks dela, não pelos do teste: o chunk do molde às vezes demora a rodar entidade (andou 0 numa rodada).
        List<double[]> viagem = new ArrayList<>(); // {tickCount, distância ao alvo}, enterrada e sem ataque
        a.runAfterDelay(10, () -> lutar(a, c, p));
        a.onEachTick(() -> {
            if (c.enterrada() && c.maquina().estado() == MaquinaEstadosChefe.Estado.OCIOSO
                    && (viagem.isEmpty() || viagem.get(viagem.size() - 1)[0] != c.tickCount)) {
                viagem.add(new double[]{c.tickCount, c.distanceTo(p)});
            }
        });
        a.succeedWhen(() -> {
            a.assertTrue(viagem.size() > 1 && viagem.get(viagem.size() - 1)[0] - viagem.get(0)[0] >= 15, "ainda sem 15 ticks de viagem enterrada");
            double[] ini = viagem.get(0), fim = viagem.get(viagem.size() - 1);
            double porTick = (ini[1] - fim[1]) / (fim[0] - ini[0]), esperado = d.numero("velocidade_enterrada") * 0.95;
            if (porTick < esperado) {
                throw new net.minecraft.gametest.framework.GameTestAssertException("enterrada andou " + porTick + " por tick, esperado " + esperado);
            }
            c.discard();
        });
    }

    /** Enterrada, ela não passa do {@code raio_covil} em volta do covil, nem atrás do alvo. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void enterradaPresaAoRaioDoCovil(GameTestHelper a) {
        ToupeiraBroca c = toupeira(a, 4.5, 3.0);
        var d = dados();
        double raio = d.numero("raio_covil");
        BlockPos covil = c.blockPosition().offset(0, 0, -(int) raio + 1); // ela a 1 bloco da borda do raio
        c.definirCovil(covil);
        ServerPlayer p = jogador(a, 4.5, 4.5);
        p.moveTo(a.absoluteVec(new Vec3(4.5, 1, 3.0 + d.numero("enterrar_distancia") + 1))); // o alvo fora do raio
        double[] maior = {0};
        a.runAfterDelay(10, () -> lutar(a, c, p));
        for (int t = 11; t < 60; t++) {
            a.runAfterDelay(t, () -> maior[0] = Math.max(maior[0], Math.hypot(c.getX() - covil.getX() - 0.5, c.getZ() - covil.getZ() - 0.5)));
        }
        a.runAfterDelay(62, () -> {
            a.assertTrue(c.enterrada(), "não foi por baixo");
            a.assertTrue(maior[0] > raio - 0.5, "não andou até a borda: o teste não prova nada (" + maior[0] + ")");
            a.assertTrue(maior[0] <= raio + 0.01, "passou do raio do covil: " + maior[0] + " > " + raio);
            c.discard();
            a.succeed();
        });
    }

    /** A luta inteira, com a IA e os cinco ataques forçados um a um: nenhum bloco da arena muda. */
    @GameTest(template = "piso_9x9", timeoutTicks = 700, batch = LOTE_INTACTO)
    public static void mundoIntactoNaLuta(GameTestHelper a) {
        ToupeiraBroca c = toupeira(a);
        a.setBlock(new BlockPos(0, 1, 0), Blocks.STONE);
        a.setBlock(new BlockPos(8, 1, 8), Blocks.DIRT);
        a.setBlock(new BlockPos(0, 1, 8), Blocks.COBBLESTONE);
        a.setBlock(new BlockPos(8, 1, 0), Blocks.GLASS);
        ServerPlayer p = jogador(a, 4.5, 7.5);
        var antes = blocos(a);
        boolean[] enterrou = {false};
        a.runAfterDelay(10, () -> lutar(a, c, p));
        a.onEachTick(() -> {
            p.setHealth(p.getMaxHealth()); // o alvo segue vivo a luta inteira
            enterrou[0] |= c.enterrada();
        });
        // Cada ataque forçado assim que ela fica livre (horário fixo caía com ela ocupada e o teste não a via enterrar).
        List<String> ataques = ToupeiraBroca.ATAQUES;
        int[] proximo = {0};
        a.onEachTick(() -> {
            if (c.tickCount > 0 && proximo[0] < ataques.size() && !c.isNoAi()
                    && c.maquina().estado() == MaquinaEstadosChefe.Estado.OCIOSO && !c.enterrada()) {
                c.iniciar(dados().ataques().get(ataques.get(proximo[0]++)));
            }
        });
        a.succeedWhen(() -> {
            a.assertTrue(proximo[0] == ataques.size() && c.maquina().estado() != MaquinaEstadosChefe.Estado.AVISO && !c.enterrada(),
                    "a luta ainda não acabou: " + proximo[0] + " de " + ataques.size());
            a.assertTrue(enterrou[0], "ela não se enterrou na luta: o teste não prova nada");
            var depois = blocos(a);
            antes.forEach((pos, estado) -> a.assertTrue(depois.get(pos) == estado, "bloco mudou em " + pos + ": " + estado + " → " + depois.get(pos)));
            for (BlockPos pos : List.of(new BlockPos(0, 1, 0), new BlockPos(8, 1, 8), new BlockPos(0, 1, 8), new BlockPos(8, 1, 0))) {
                a.setBlock(pos, Blocks.AIR);
            }
            c.discard();
        });
    }

    // ---------------------------------------------------------------- base de chefão

    private static final String LOTE_ESCALA = "vaporescama_toupeira_escala";

    @BeforeBatch(batch = LOTE_ESCALA)
    public static void antesEscala(ServerLevel n) { Jogadores.nenhum(n); }
    @AfterBatch(batch = LOTE_ESCALA)
    public static void depoisEscala(ServerLevel n) { Jogadores.nenhum(n); }

    /** Quatro jogadores: a vida e as partes escalam pelo grupo. */
    @GameTest(template = "piso_9x9", batch = LOTE_ESCALA)
    public static void vidaEscalaComJogadores(GameTestHelper a) {
        for (int i = 0; i < 4; i++) {
            Jogadores.sobrevivencia(a, 0.5 + i * 2, 0.5);
        }
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, 1, 0), new BlockPos(8, 7, 8))) {
            a.setBlock(pos, Blocks.AIR);
        }
        ToupeiraBroca c = a.spawn(RegistroToupeira.TOUPEIRA_BROCA.get(), new Vec3(4.5, 1, 4.5));
        c.setNoAi(true);
        var d = dados();
        c.ataqueEfetivo("broca");
        double esperada = Regras.vidaParaJogadores(d.vida(), 4, d.numero("fator_por_jogador"));
        a.assertTrue(Math.abs(c.getMaxHealth() - esperada) < 1e-3, "vida " + c.getMaxHealth() + ", esperada " + esperada);
        double fator = c.getMaxHealth() / d.vida();
        a.assertTrue(Math.abs(c.parte("broca").vidaMaxima() - d.partes().get("broca").vida() * fator) < 1e-3,
                "a broca não escalou pelo fator " + fator + ": " + c.parte("broca").vidaMaxima());
        c.discard();
        a.succeed();
    }

    /** Teto por golpe: 1000 de dano tiram só tetoDanoChefe da vida máxima. */
    @GameTest(template = "piso_9x9")
    public static void tetoLimitaOGolpe(GameTestHelper a) {
        ToupeiraBroca c = toupeira(a);
        ServerPlayer p = jogador(a, 4.5, 8.5);
        float antes = c.getHealth();
        c.hurt(TestesAranha.deJogador(a, p), 1000);
        double esperado = c.getMaxHealth() * ConfigServidor.TETO_DANO_CHEFE.get();
        a.assertTrue(Math.abs(antes - c.getHealth() - esperado) < 1e-3, "tirou " + (antes - c.getHealth()) + ", teto " + esperado);
        c.discard();
        a.succeed();
    }

    /** Golpe de 1,5 × a contribuição mínima (abaixo do teto de chefão): quem bateu fica elegível. */
    private static void contribuir(GameTestHelper a, ToupeiraBroca c, ServerPlayer p) {
        double minima = ConfigServidor.CONTRIBUICAO_MINIMA.get();
        c.invulnerableTime = 0;
        c.hurt(a.getLevel().damageSources().playerAttack(p), (float) (c.getMaxHealth() * minima * 1.5));
        a.assertTrue(Regras.contribuiu(c.danoTotal(p.getUUID()), c.getMaxHealth(), minima), "o golpe não passou da contribuição mínima");
    }

    private static void matar(GameTestHelper a, ServerPlayer... quem) {
        ToupeiraBroca c = toupeira(a);
        for (ServerPlayer p : quem) {
            contribuir(a, c, p);
        }
        c.die(a.getLevel().damageSources().generic());
    }

    /** Cada jogador que contribuiu recebe a própria carcaça; na primeira morte, o couro blindado também, uma vez. */
    @GameTest(template = "piso_9x9")
    public static void cadaJogadorRecebeACarcacaEOCouroUmaVez(GameTestHelper a) {
        ServerPlayer p1 = jogador(a, 1.5, 8), p2 = jogador(a, 7.5, 8);
        int couros = (int) dados().numero("couro_primeira_morte");
        a.assertTrue(couros > 0, "couro_primeira_morte 0 no JSON: o teste não prova nada");
        matar(a, p1, p2);
        for (ServerPlayer p : List.of(p1, p2)) {
            a.assertValueEqual(p.getInventory().countItem(RegistroToupeira.CARCACA.get()), 1, "carcaças na primeira morte");
            a.assertValueEqual(p.getInventory().countItem(RegistroToupeira.COURO_BLINDADO.get()), couros, "couros na primeira morte");
            a.assertTrue(MarcaGlandula.recebeu(p, ToupeiraBroca.MARCA_COURO), "a marca do couro não ficou");
        }
        matar(a, p1);
        a.assertValueEqual(p1.getInventory().countItem(RegistroToupeira.CARCACA.get()), 2, "carcaças depois da segunda morte");
        a.assertValueEqual(p1.getInventory().countItem(RegistroToupeira.COURO_BLINDADO.get()), couros, "couros depois da segunda morte");
        a.succeed();
    }

    /** Quem matou ganha {@code chefe:toupeira_broca}; quebrar as garras, {@code parte:toupeira_broca/garras}. */
    @GameTest(template = "piso_9x9")
    public static void matarDaAsDescobertas(GameTestHelper a) {
        ServerPlayer p = jogador(a, 4.5, 8);
        ToupeiraBroca c = toupeira(a);
        p.setItemInHand(InteractionHand.MAIN_HAND, TestesMontagem.laminaMontada());
        golpes(c, "garras", TestesAranha.deJogador(a, p), 100, 40);
        contribuir(a, c, p);
        c.die(a.getLevel().damageSources().generic());
        var chaves = ProgressoJogador.de(p).chaves();
        a.assertTrue(chaves.contains("chefe:toupeira_broca"), "sem a descoberta do chefão: " + chaves);
        a.assertTrue(chaves.contains("parte:toupeira_broca/garras"), "sem a descoberta das garras: " + chaves);
        a.succeed();
    }

    /** O /kill a pega enterrada: ela sai do chão para morrer (a morte se vê) e solta o que é de chão. */
    @GameTest(template = "piso_9x9")
    public static void morteEnterradaSaiDoChao(GameTestHelper a) {
        ToupeiraBroca c = toupeira(a);
        c.enterrar();
        c.kill();
        a.assertFalse(c.enterrada(), "morreu enterrada");
        a.assertFalse(c.isInvisible(), "morreu invisível");
        a.succeed();
    }

    private static final BlockPos MAQUINA = new BlockPos(1, 1, 1);

    /** A carcaça na bancada com vapor rende o couro blindado e o sebo. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void carcacaRendeCouroESebo(GameTestHelper a) {
        a.setBlock(MAQUINA, Maquinas.BANCADA.get());
        BancadaBE be = a.getBlockEntity(MAQUINA);
        be.itens().insertItem(MaquinaProcessoBE.ENTRADA, new ItemStack(RegistroToupeira.CARCACA.get()), false);
        a.assertFalse(be.itens().getStackInSlot(MaquinaProcessoBE.ENTRADA).isEmpty(), "a bancada recusou a carcaça");
        var rede = GerenciadorRedes.de(a.getLevel()).rede(a.absolutePos(MAQUINA));
        a.onEachTick(() -> rede.adicionar(10 - rede.vapor()));
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.ENTRADA).isEmpty(), "a carcaça ainda está na entrada");
            List<ItemStack> saidas = new ArrayList<>();
            for (int i = 0; i < BancadaBE.SAIDAS; i++) {
                saidas.add(be.itens().getStackInSlot(MaquinaProcessoBE.SAIDA + i));
            }
            java.util.function.ToIntFunction<Item> conta = it -> saidas.stream().filter(s -> s.is(it)).mapToInt(ItemStack::getCount).sum();
            a.assertValueEqual(conta.applyAsInt(RegistroToupeira.COURO_BLINDADO.get()), 1, "couros");
            a.assertValueEqual(conta.applyAsInt(RegistroToupeira.SEBO.get()), 3, "sebos");
        });
    }

    /** Dois sebos no triturador viram a isca da toupeira. */
    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void trituradorFazAIscaDaToupeira(GameTestHelper a) {
        a.setBlock(MAQUINA, Maquinas.TRITURADOR.get());
        TrituradorBE be = a.getBlockEntity(MAQUINA);
        be.itens().insertItem(TrituradorBE.ENTRADA, new ItemStack(RegistroToupeira.SEBO.get(), 2), false);
        a.assertFalse(be.itens().getStackInSlot(TrituradorBE.ENTRADA).isEmpty(), "o triturador recusou o sebo");
        var rede = GerenciadorRedes.de(a.getLevel()).rede(a.absolutePos(MAQUINA));
        a.onEachTick(() -> rede.adicionar(10 - rede.vapor()));
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(TrituradorBE.SAIDA).is(RegistroToupeira.ISCA.get()), "sem isca na saída");
            a.assertTrue(be.itens().getStackInSlot(TrituradorBE.ENTRADA).isEmpty(), "sobrou sebo");
        });
    }

    /** A galeria registrada: estrutura, conjunto e tag de biomas carregam, e a estrutura é da toupeira. */
    @GameTest(template = "piso_3x3")
    public static void galeriaRegistrada(GameTestHelper a) {
        var acesso = a.getLevel().registryAccess();
        var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "covil_toupeira_broca");
        var estrutura = acesso.registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(id);
        a.assertTrue(estrutura instanceof io.github.dyegotkrd.vaporescama.covil.EstruturaCovil e && e.chefe.equals(ToupeiraBroca.ID),
                "a galeria não é um covil da toupeira: " + estrutura);
        a.assertTrue(acesso.registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET).containsKey(id), "sem o structure_set da galeria");
        var tag = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BIOME,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "has_structure/covil_toupeira_broca"));
        var biomas = acesso.registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
        a.assertTrue(biomas.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS).is(tag), "a galeria não nasce nas planícies");
        a.assertFalse(biomas.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.OCEAN).is(tag), "a galeria nasce no oceano");
        a.assertFalse(biomas.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.DEEP_DARK).is(tag), "a galeria nasce no deep dark");
        a.succeed();
    }

    // ---------------------------------------------------------------- sons (Fase 4)

    /** Entrar no aviso de cada ataque toca o som daquele ataque, uma vez; o tremor do rastro tem alcance fixo. */
    @GameTest(template = "piso_9x9")
    public static void avisoTocaOSomDoAtaque(GameTestHelper a) {
        for (String ataque : dados().ataques().keySet()) {
            ToupeiraBroca c = toupeira(a);
            int desde = TestesMonstros.SONS.size();
            c.iniciar(c.ataqueEfetivo(ataque));
            a.assertTrue(c.maquina().estado() == MaquinaEstadosChefe.Estado.AVISO, ataque + ": não entrou no aviso");
            var ouvidos = TestesMonstros.SONS.subList(desde, TestesMonstros.SONS.size()).stream()
                    .filter(o -> o.onde().distanceTo(c.position()) < 0.5).map(TestesMonstros.Ouvido::som)
                    .filter(s -> s.getLocation().getPath().startsWith(ToupeiraBroca.ID + ".aviso.")).toList();
            a.assertTrue(ouvidos.size() == 1 && ouvidos.get(0).getLocation().getPath().equals(ToupeiraBroca.ID + ".aviso." + ataque),
                    ataque + ": ouvido " + ouvidos.stream().map(s -> s.getLocation().getPath()).toList());
            a.assertValueEqual(io.github.dyegotkrd.vaporescama.som.Sons.aviso(ToupeiraBroca.ID, ataque).getRange(1f),
                    io.github.dyegotkrd.vaporescama.som.Sons.ALCANCE_AVISO, ataque + ": alcance do aviso");
            c.discard();
        }
        a.assertValueEqual(io.github.dyegotkrd.vaporescama.som.Sons.de(ToupeiraBroca.ID + ".aviso.tremor").getRange(1f),
                io.github.dyegotkrd.vaporescama.som.Sons.ALCANCE_AVISO, "alcance do tremor");
        a.succeed();
    }

    /** Toupeira ferida e morta toca o dela, em HOSTILE. */
    @GameTest(template = "piso_9x9")
    public static void danoEMorteTemSomProprio(GameTestHelper a) {
        TestesMonstros.danoEMorte(a, toupeira(a));
        a.succeed();
    }

    /** A arena por chefão: /vaporescama arena toupeira_broca faz nascer a toupeira. */
    @GameTest(template = "piso_9x9")
    public static void arenaNasceAToupeira(GameTestHelper a) {
        BlockPos centro = a.absolutePos(new BlockPos(4, 0, 4));
        var c = io.github.dyegotkrd.vaporescama.mundo.ArenaTeste.construir(a.getLevel(), centro, 3, ToupeiraBroca.ID);
        var registro = io.github.dyegotkrd.vaporescama.covil.RegistroCovis.de(a.getLevel());
        try {
            a.assertTrue(c instanceof ToupeiraBroca, "nasceu " + c.getType() + " na arena da toupeira");
            a.assertValueEqual(registro.de(centro.above()).orElseThrow().chefe, ToupeiraBroca.ID, "chefão do covil");
        } finally {
            registro.remover(centro.above());
            c.discard();
        }
        a.succeed();
    }
}
