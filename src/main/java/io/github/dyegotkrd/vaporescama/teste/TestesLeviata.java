package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.Forma;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import io.github.dyegotkrd.vaporescama.covil.EstruturaCovil;
import io.github.dyegotkrd.vaporescama.covil.NucleoCovilBE;
import io.github.dyegotkrd.vaporescama.covil.PecaLagoa;
import io.github.dyegotkrd.vaporescama.covil.RegistroCovis;
import io.github.dyegotkrd.vaporescama.dissecacao.BancadaBE;
import io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula;
import io.github.dyegotkrd.vaporescama.entidade.Leviata;
import io.github.dyegotkrd.vaporescama.entidade.Leviatas;
import io.github.dyegotkrd.vaporescama.maquina.MaquinaProcessoBE;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.TrituradorBE;
import io.github.dyegotkrd.vaporescama.vapor.GerenciadorRedes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Leviatã de rio (PLAN-0034). Molde {@code lagoa_leviata} (gerado por {@code tools/moldes/lagoa_leviata.py}): lagoa de
 * raio 7,5 em volta da coluna 14 / 14. O GameTest põe o molde um bloco acima do 0 relativo: pedra em y 1, água de y 2
 * a 5, praia de areia em y 5 (de pé em y 6). A Leviatã olha para +Z.
 * Lote próprio: a Leviatã com IA escolhe alvo entre os jogadores a 40 blocos, e os jogadores de outros testes ficam no
 * mundo (armadilha do repositório).
 */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesLeviata {
    private TestesLeviata() {}

    static final String LOTE = "vaporescama_leviata";
    private static final String MOLDE = "lagoa_leviata";
    /** O centro da lagoa no molde, na superfície da água, e a altura de quem está de pé na praia. */
    private static final double CX = 14.5, CZ = 14.5, PRAIA = 6;
    private static final List<BlockPos> COVIS = new ArrayList<>();
    /** As Leviatãs dos testes: o {@code @AfterBatch} as tira mesmo com o teste falho (com IA, iriam atrás de outro teste). */
    private static final List<Leviata> VIVAS = new java.util.concurrent.CopyOnWriteArrayList<>();

    @BeforeBatch(batch = LOTE)
    public static void antes(ServerLevel n) {
        Jogadores.nenhum(n);
    }

    @AfterBatch(batch = LOTE)
    public static void depois(ServerLevel n) {
        COVIS.forEach(c -> RegistroCovis.de(n).remover(c));
        COVIS.clear();
        VIVAS.forEach(Entity::discard);
        VIVAS.clear();
        Jogadores.nenhum(n);
    }

    private static final String LOTE_SECO = "vaporescama_leviata_seco", LOTE_AGUA = "vaporescama_leviata_agua";

    @BeforeBatch(batch = LOTE_AGUA)
    public static void antesAgua(ServerLevel n) {
        Jogadores.nenhum(n);
    }

    @AfterBatch(batch = LOTE_AGUA)
    public static void depoisAgua(ServerLevel n) {
        depois(n);
    }

    @BeforeBatch(batch = LOTE_SECO)
    public static void antesSeco(ServerLevel n) {
        Jogadores.nenhum(n);
    }

    @AfterBatch(batch = LOTE_SECO)
    public static void depoisSeco(ServerLevel n) {
        depois(n);
    }

    private static DadosMonstro.Criatura dados() {
        return DadosMonstro.de(Leviata.ID).orElseThrow();
    }

    /** A Leviatã sem IA em {@code onde} (no molde), olhando para +Z, com a vida base do JSON e as caixas no lugar. */
    static Leviata leviata(GameTestHelper a, Vec3 onde) {
        Leviata l = a.spawn(Leviatas.LEVIATA.get(), onde);
        VIVAS.add(l);
        l.setNoAi(true);
        l.mirar(0);
        l.ataqueEfetivo("bote"); // aplica os dados, como o primeiro tick
        l.getAttribute(Attributes.MAX_HEALTH).setBaseValue(dados().vida());
        l.setHealth((float) dados().vida());
        l.aiStep();
        return l;
    }

    private static ServerPlayer jogador(GameTestHelper a, double x, double y, double z) {
        return TestesMobsAgua.jogador(a, new Vec3(x, y, z));
    }

    private static ServerPlayer comArma(GameTestHelper a, ServerPlayer p, ItemStack arma) {
        p.setItemInHand(InteractionHand.MAIN_HAND, arma);
        return p;
    }

    /** Água no bloco de {@code p} (posição absoluta). */
    private static boolean agua(GameTestHelper a, Vec3 p) {
        return a.getLevel().getFluidState(BlockPos.containing(p.x, p.y + 0.5, p.z)).is(FluidTags.WATER);
    }

    // ------------------------------------------------------------ corpo e terra (Fase 1)

    /**
     * Os segmentos seguem a trilha da cabeça, não ficam rígidos atrás dela: a cabeça anda 10 blocos para +X e vira 4 para
     * +Z; o primeiro segmento fica na perna nova e o terceiro já dobrou a esquina, na perna antiga.
     */
    @GameTest(template = MOLDE, batch = LOTE, timeoutTicks = 100)
    public static void segmentosSeguemATrilha(GameTestHelper a) {
        Leviata l = leviata(a, new Vec3(8.5, 4, 12.5));
        List<Vec3> caminho = new ArrayList<>();
        for (double x = 8.5; x <= 18.5; x += 0.5) {
            caminho.add(new Vec3(x, 4, 12.5));
        }
        for (double z = 13; z <= 16.5; z += 0.5) {
            caminho.add(new Vec3(18.5, 4, z));
        }
        for (int i = 0; i < caminho.size(); i++) {
            Vec3 p = a.absoluteVec(caminho.get(i));
            a.runAfterDelay(i + 1, () -> l.setPos(p.x, p.y, p.z)); // o aiStep do tick põe as caixas
        }
        a.runAfterDelay(caminho.size() + 2, () -> {
            double tras1 = Leviata.CABECA_TRAS + Leviata.SEGMENTO / 2, tras3 = tras1 + 2 * Leviata.SEGMENTO;
            Vec3 esperado1 = a.absoluteVec(new Vec3(18.5, 4, 16.5 - tras1));
            Vec3 esperado3 = a.absoluteVec(new Vec3(18.5 - (tras3 - 4), 4, 12.5));
            Vec3 s1 = l.segmento(0).position(), s3 = l.segmento(2).position();
            a.assertTrue(s1.distanceTo(esperado1) < 0.5, "segmento 1 em " + a.relativeVec(s1) + ", esperado " + a.relativeVec(esperado1));
            a.assertTrue(s3.distanceTo(esperado3) < 0.6, "segmento 3 em " + a.relativeVec(s3) + ", esperado " + a.relativeVec(esperado3) + " (dobrou a esquina?)");
            l.discard();
            a.succeed();
        });
    }

    private static final String LOTE_NADO = "vaporescama_leviata_nado";

    @BeforeBatch(batch = LOTE_NADO)
    public static void antesNado(ServerLevel n) {
        Jogadores.nenhum(n);
    }

    @AfterBatch(batch = LOTE_NADO)
    public static void depoisNado(ServerLevel n) {
        depois(n);
    }

    /**
     * Sem alvo, com a IA, ela não sobe do fundo (revisão do PLAN-0034, a mesma correção do 98e9ead no MonstroAquatico):
     * o controle de nado soma 0,005 por tick para cima, e sem a descida de quem não tem alvo ela boiava a ~1 bloco por
     * segundo (com os -0,005 do golfinho, ainda 0,1 bloco por segundo). Lote próprio, sem jogador: com um alvo ela perseguiria.
     */
    @GameTest(template = MOLDE, batch = LOTE_NADO, timeoutTicks = 160)
    public static void semAlvoNaoSobe(GameTestHelper a) {
        Leviata l = leviata(a, new Vec3(CX, 2, CZ));
        l.setNoAi(false);
        double[] y0 = new double[1];
        a.runAfterDelay(10, () -> y0[0] = l.getY()); // depois de assentar no fundo
        a.runAfterDelay(110, () -> {
            a.assertTrue(l.isInWater(), "a Leviatã saiu da água: " + a.relativeVec(l.position()));
            a.assertTrue(l.getY() - y0[0] < 0.1, "a Leviatã sem alvo subiu " + (l.getY() - y0[0]) + " blocos de " + a.relativeVec(new Vec3(0, y0[0], 0)).y);
            l.discard();
            a.succeed();
        });
    }

    /**
     * O bote da beira contra alvo a 13 blocos do centro (com a IA, que move). A Leviatã nasce na hora, perto da tona: sem
     * IA ela afunda enquanto o jogador simulado espera os 3 s de invulnerabilidade.
     */
    private static void boteNaPraia(GameTestHelper a, ServerPlayer alvo, java.util.function.Consumer<Leviata> naRecuperacao) {
        RegistroAtaque bote = dados().ataques().get("bote");
        Leviata[] l = new Leviata[1];
        a.runAfterDelay(70, () -> {
            l[0] = leviata(a, new Vec3(CX, 5, 20.5));
            l[0].hurt(TestesMonstros.deJogador(a, alvo), 1); // o alvo da luta
            l[0].invulnerableTime = 0;
            l[0].setNoAi(false);
            l[0].iniciarContra(bote, alvo);
        });
        a.runAfterDelay(70 + bote.aviso() + bote.golpe() + 4, () -> {
            a.assertTrue(l[0].maquina().estado() == MaquinaEstadosChefe.Estado.RECUPERACAO,
                    "estado " + l[0].maquina().estado() + ", esperada a recuperação do bote");
            naRecuperacao.accept(l[0]);
        });
    }

    @GameTest(template = MOLDE, batch = LOTE, timeoutTicks = 200)
    public static void naoSobeInteiraParaATerra(GameTestHelper a) {
        ServerPlayer p = jogador(a, CX, PRAIA, 27.5);
        boteNaPraia(a, p, l -> {
            a.assertTrue(l.cabecaEmTerra(), "a cabeça não chegou à praia: " + a.relativeVec(l.position()));
            Vec3 cauda = l.segmento(Leviata.SEGMENTOS - 1).position();
            a.assertTrue(agua(a, cauda), "a cauda saiu da água: " + a.relativeVec(cauda));
            double max = dados().numero("terra_max") + 2.5; // da última água que o corpo tocou, mais a meia caixa até a beira
            double beira = 7.5;
            double r = Math.hypot(a.relativeVec(l.position()).x - CX, a.relativeVec(l.position()).z - CZ);
            a.assertTrue(r - beira <= max, "a cabeça subiu " + (r - beira) + " blocos além da beira (máximo " + max + ")");
            // Empurrada 12 blocos além da beira (mais que o bote alcança), a cabeça volta para terra_max da água.
            Vec3 longe = a.absoluteVec(new Vec3(CX, PRAIA, CZ + 7.5 + 12));
            l.setPos(longe.x, longe.y, longe.z);
            l.aiStep();
            double r2 = Math.hypot(a.relativeVec(l.position()).x - CX, a.relativeVec(l.position()).z - CZ);
            a.assertTrue(r2 - beira <= max, "empurrada para longe, a cabeça ficou " + (r2 - beira) + " blocos além da beira (máximo " + max + ")");
            l.discard();
            a.succeed();
        });
    }

    /** Na recuperação do bote, com a cabeça na praia, a lâmina tira vida da barbatana. */
    @GameTest(template = MOLDE, batch = LOTE, timeoutTicks = 200)
    public static void janelaDoBoteNaBarbatana(GameTestHelper a) {
        ServerPlayer p = comArma(a, jogador(a, CX, PRAIA, 27.5), TestesMontagem.laminaMontada());
        boteNaPraia(a, p, l -> {
            double antes = l.parte("barbatana").vida();
            l.invulnerableTime = 0;
            l.hurtParte(l.parteEntidade("barbatana"), TestesMonstros.deJogador(a, p), 10);
            a.assertTrue(l.parte("barbatana").vida() < antes, "a barbatana não perdeu vida: " + l.parte("barbatana").vida());
            l.discard();
            a.succeed();
        });
    }

    // ------------------------------------------------------------ partes (Fase 2)

    /** A bolsa murcha, com a Leviatã na água e parada, não sente o golpe; inflada (aviso do jato), sente. */
    @GameTest(template = MOLDE, batch = LOTE)
    public static void bolsaSoInflada(GameTestHelper a) {
        Leviata l = leviata(a, new Vec3(CX, 4, CZ));
        ServerPlayer p = comArma(a, jogador(a, CX, PRAIA, 23.5), TestesMontagem.laminaMontada()); // corte 2: passa da dureza
        a.assertFalse(l.cabecaEmTerra(), "a Leviatã do teste não está na água: o teste não prova nada");
        double inteira = l.parte("bolsa_de_gas").vida();
        l.hurtParte(l.parteEntidade("bolsa_de_gas"), TestesMonstros.deJogador(a, p), 10);
        a.assertValueEqual(l.parte("bolsa_de_gas").vida(), inteira, "vida da bolsa murcha depois do golpe");
        l.iniciar(dados().ataques().get("jato"));
        a.assertTrue(l.bolsaExposta(), "no aviso do jato a bolsa devia inflar");
        l.invulnerableTime = 0;
        l.hurtParte(l.parteEntidade("bolsa_de_gas"), TestesMonstros.deJogador(a, p), 10);
        a.assertTrue(l.parte("bolsa_de_gas").vida() < inteira, "a bolsa inflada não perdeu vida");
        l.discard();
        a.succeed();
    }

    /** Quebra a bolsa (inflada, com golpes): a escolha não tem mais nuvem nem mergulho, e o entocado leva o bote. */
    @GameTest(template = MOLDE, batch = LOTE)
    public static void bolsaQuebradaSemNuvemNemMergulho(GameTestHelper a) {
        Leviata l = leviata(a, new Vec3(CX, 4, CZ));
        var d = dados();
        Set<String> antes = new HashSet<>();
        l.escolha(d).forEach(o -> antes.add(o.ataque()));
        a.assertTrue(antes.contains("mergulho") && antes.contains("nuvem_de_gas"), "a escolha inteira não tem mergulho e nuvem: o teste não prova nada");
        ServerPlayer p = comArma(a, jogador(a, CX, PRAIA, 23.5), TestesMontagem.laminaMontada());
        l.iniciar(d.ataques().get("jato"));
        for (int i = 0; i < 40 && !l.quebrada("bolsa_de_gas"); i++) {
            l.invulnerableTime = 0;
            l.hurtParte(l.parteEntidade("bolsa_de_gas"), TestesMonstros.deJogador(a, p), 100);
        }
        a.assertTrue(l.quebrada("bolsa_de_gas"), "a bolsa não quebrou");
        for (var o : l.escolha(d)) {
            a.assertFalse(o.ataque().equals("mergulho") || o.ataque().equals("nuvem_de_gas"), "com a bolsa quebrada ainda escolhe " + o.ataque());
        }
        // Entocado sem bolsa: o bote que abre caminho, não a nuvem
        for (int y = 6; y <= 8; y++) {
            for (BlockPos b : BlockPos.betweenClosed(13, y, 25, 15, y, 27)) {
                a.setBlock(b, Blocks.STONE);
            }
        }
        a.setBlock(new BlockPos(14, 6, 26), Blocks.AIR);
        a.setBlock(new BlockPos(14, 7, 26), Blocks.AIR);
        ServerPlayer entocado = jogador(a, CX, PRAIA, 26.5);
        RegistroAtaque r = l.respostaPara(entocado, d);
        a.assertTrue(r != null && r.nome().equals("bote"), "entocado com a bolsa quebrada devia levar o bote: " + r);
        l.discard();
        a.succeed();
    }

    /**
     * Barbatana quebrada: o bote encolhe para bote_sem_barbatana; quem está a 8 blocos, dentro do bote inteiro, escapa, e
     * quem está a 5 ainda leva (o golpe funciona). A Leviatã nasce na hora, na tona (sem IA, afundaria na espera).
     */
    @GameTest(template = MOLDE, batch = LOTE, timeoutTicks = 120)
    public static void barbatanaQuebradaEncolheOBote(GameTestHelper a) {
        var d = dados();
        a.assertTrue(d.numero("bote_sem_barbatana") < 8 && ((Forma.Linha) d.ataques().get("bote").forma()).comprimento() > 8,
                "o bote do JSON não passa por 8 blocos, ou o encolhido passa: o teste não prova nada");
        ServerPlayer longe = jogador(a, CX, PRAIA, 20.5), perto = jogador(a, CX, PRAIA, 17.5);
        ServerPlayer p = comArma(a, jogador(a, CX + 4, PRAIA, 23.5), TestesMontagem.laminaMontada());
        a.runAfterDelay(70, () -> {
            Leviata l = leviata(a, new Vec3(CX, 5, 12.5));
            Vec3 origem = l.position();
            a.assertTrue(l.ataqueEfetivo("bote").forma().contem(new io.github.dyegotkrd.vaporescama.combate.Vetor(origem.x, origem.y, origem.z), 0,
                    new io.github.dyegotkrd.vaporescama.combate.Vetor(longe.getX(), longe.getY() + 0.1, longe.getZ())), "o bote inteiro não chega a 8 blocos");
            for (int i = 0; i < 40 && !l.quebrada("barbatana"); i++) {
                l.invulnerableTime = 0;
                l.hurtParte(l.parteEntidade("barbatana"), TestesMonstros.deJogador(a, p), 100);
            }
            a.assertTrue(l.quebrada("barbatana"), "a barbatana não quebrou");
            l.aplicarGolpe(l.ataqueEfetivo("bote"), d);
            a.assertValueEqual(longe.getHealth(), longe.getMaxHealth(), "vida de quem está a 8 blocos depois do bote sem barbatana");
            a.assertTrue(perto.getHealth() < perto.getMaxHealth(), "o bote sem barbatana não pegou nem quem está a 5 blocos");
            l.discard();
            a.succeed();
        });
    }

    /** Barbatana e bolsa quebradas soltam a peça. */
    @GameTest(template = MOLDE, batch = LOTE)
    public static void partesQuebradasSoltamAPeca(GameTestHelper a) {
        var d = dados();
        a.assertTrue(d.numero("barbatanas_quebra") > 0 && d.numero("bolsas_quebra") > 0, "peças desligadas no JSON: o teste não prova nada");
        Leviata l = leviata(a, new Vec3(CX, 4, CZ));
        ServerPlayer p = comArma(a, jogador(a, CX, PRAIA, 23.5), TestesMontagem.laminaMontada());
        l.iniciar(d.ataques().get("jato"));
        for (String parte : List.of("barbatana", "bolsa_de_gas")) {
            for (int i = 0; i < 40 && !l.quebrada(parte); i++) {
                l.invulnerableTime = 0;
                l.hurtParte(l.parteEntidade(parte), TestesMonstros.deJogador(a, p), 100);
            }
        }
        a.assertValueEqual(noChao(a, l, Leviatas.BARBATANA_DE_LEVIATA.get()), (int) d.numero("barbatanas_quebra"), "barbatanas no chão");
        a.assertValueEqual(noChao(a, l, Leviatas.BOLSA_DE_GAS.get()), (int) d.numero("bolsas_quebra"), "bolsas no chão");
        l.discard();
        a.succeed();
    }

    private static int noChao(GameTestHelper a, Entity perto, Item item) {
        return a.getLevel().getEntitiesOfClass(ItemEntity.class, perto.getBoundingBox().inflate(8), e -> e.getItem().is(item))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    // ------------------------------------------------------------ mergulho, gás e respostas (Fase 1 · 3 e Fase 2)

    /** O ponto de saída do mergulho é água na beira da praia, do lado do alvo: um passo adiante já é terra. */
    @GameTest(template = MOLDE, batch = LOTE)
    public static void pontoDeSaidaNaBeira(GameTestHelper a) {
        Leviata l = leviata(a, new Vec3(CX, 4, CZ));
        Vec3 alvo = a.absoluteVec(new Vec3(CX + 3, PRAIA, 26.5));
        Vec3 saida = l.pontoDeSaida(alvo);
        double fundo = a.absoluteVec(new Vec3(0, 4, 0)).y;
        a.assertTrue(agua(a, new Vec3(saida.x, fundo, saida.z)), "o ponto de saída não é água: " + a.relativeVec(saida));
        Vec3 dir = new Vec3(alvo.x - l.getX(), 0, alvo.z - l.getZ()).normalize();
        Vec3 adiante = saida.add(dir.scale(1.0));
        a.assertFalse(agua(a, new Vec3(adiante.x, fundo, adiante.z)), "um bloco adiante da saída ainda é água: não é a beira " + a.relativeVec(saida));
        a.assertTrue(Math.abs(saida.y - a.absoluteVec(new Vec3(0, PRAIA - 1, 0)).y) < 0.01, "a saída não é na tona: y " + a.relativeVec(saida).y + " (Leviatã em y " + a.relativeVec(l.position()).y + "; coluna de 2 a 6: "
                + java.util.stream.IntStream.rangeClosed(2, 6).mapToObj(y -> a.getLevel().getBlockState(BlockPos.containing(saida.x, a.absoluteVec(new Vec3(0, y, 0)).y, saida.z)).getBlock().getName().getString()).toList() + ")");
        l.discard();
        a.succeed();
    }

    /** Submersa no aviso do mergulho, nenhum golpe a alcança; no fim ela sai na beira e pega quem está ali. */
    @GameTest(template = MOLDE, batch = LOTE, timeoutTicks = 200)
    public static void mergulhoSomeESaiNaBeira(GameTestHelper a) {
        Leviata l = leviata(a, new Vec3(CX, 4, CZ));
        ServerPlayer p = jogador(a, CX, PRAIA, 24.5);
        RegistroAtaque m = dados().ataques().get("mergulho");
        a.runAfterDelay(70, () -> {
            l.hurt(TestesMonstros.deJogador(a, p), 1);
            l.invulnerableTime = 0;
            l.setNoAi(false);
            l.iniciarContra(m, p);
        });
        a.runAfterDelay(80, () -> {
            float vida = l.getHealth();
            l.invulnerableTime = 0;
            l.hurt(TestesMonstros.deJogador(a, p), 20);
            a.assertTrue(l.submersa() && l.isInvisible(), "no aviso do mergulho ela devia sumir");
            a.assertValueEqual(l.getHealth(), vida, "vida da Leviatã submersa depois do golpe");
        });
        a.runAfterDelay(70 + m.aviso() + m.janelaFim() + 1, () -> {
            a.assertFalse(l.isInvisible(), "saiu do mergulho invisível");
            double r = Math.hypot(a.relativeVec(l.position()).x - CX, a.relativeVec(l.position()).z - CZ);
            a.assertTrue(r > 5.5, "não saiu na beira: a " + r + " do centro");
            a.assertTrue(p.getHealth() < p.getMaxHealth(), "a saída do mergulho não pegou quem estava na beira");
            l.discard();
            a.succeed();
        });
    }

    /** Alvo numa torre na praia: o jato erguido até ele, que pega. */
    @GameTest(template = MOLDE, batch = LOTE, timeoutTicks = 120)
    public static void alvoNoAltoLevaOJatoErguido(GameTestHelper a) {
        Leviata l = leviata(a, new Vec3(CX, 5, 17.5));
        for (int y = 6; y <= 10; y++) {
            a.setBlock(new BlockPos(14, y, 24), Blocks.STONE);
        }
        ServerPlayer p = jogador(a, CX, 11, 24.5);
        a.runAfterDelay(70, () -> {
            p.moveTo(a.absoluteVec(new Vec3(CX, 11, 24.5)));
            RegistroAtaque r = l.respostaPara(p, dados());
            a.assertTrue(r != null && r.nome().equals("jato"), "no alto devia vir o jato: " + r);
            l.aplicarGolpe(r, dados());
            a.assertTrue(p.getHealth() < p.getMaxHealth(), "o jato erguido não pegou quem está na torre");
            l.discard();
            a.succeed();
        });
    }

    /**
     * Alvo numa caixa de pedra fechada na praia: a resposta é a nuvem de gás, que fica na posição dele, tira vida lá
     * dentro e não quebra nenhum bloco.
     */
    @GameTest(template = MOLDE, batch = LOTE, timeoutTicks = 260)
    public static void entocadoLevaANuvemSemQuebrarNada(GameTestHelper a) {
        Leviata l = leviata(a, new Vec3(CX, 5, 17.5));
        List<BlockPos> caixa = new ArrayList<>();
        for (BlockPos b : BlockPos.betweenClosed(13, 6, 25, 15, 9, 27)) {
            boolean dentro = b.getX() == 14 && b.getZ() == 26 && (b.getY() == 6 || b.getY() == 7);
            a.setBlock(b, dentro ? Blocks.AIR : Blocks.STONE);
            if (!dentro) {
                caixa.add(b.immutable());
            }
        }
        ServerPlayer p = jogador(a, CX, PRAIA, 26.5);
        RegistroAtaque nuvem = dados().ataques().get("nuvem_de_gas");
        a.runAfterDelay(70, () -> {
            RegistroAtaque r = l.respostaPara(p, dados());
            a.assertTrue(r != null && r.nome().equals("nuvem_de_gas"), "entocado devia levar a nuvem: " + r);
            l.hurt(TestesMonstros.deJogador(a, p), 1);
            l.invulnerableTime = 0;
            l.setNoAi(false);
            l.iniciarContra(r, p);
        });
        a.runAfterDelay(70 + nuvem.aviso() + nuvem.golpe() + 1, () -> {
            a.assertValueEqual(l.nuvens().size(), 1, "nuvens no ar");
            a.assertTrue(l.nuvens().get(0).centro().distanceTo(p.position()) < 1, "a nuvem não ficou na posição do alvo");
        });
        a.runAfterDelay(70 + nuvem.aviso() + nuvem.golpe() + 45, () -> {
            a.assertTrue(p.getHealth() < p.getMaxHealth(), "a nuvem não tirou vida de quem está na caixa");
            for (BlockPos b : caixa) {
                a.assertBlockPresent(Blocks.STONE, b);
            }
            l.discard();
            a.succeed();
        });
    }

    /**
     * Barco na lagoa conta como jogador na água (pergunta 5, recomendação do plano; revisão do PLAN-0034): o jogo base diz
     * "fora da água" a quem está num barco, então sem a regra o barco ficava fora da prioridade e da recuperação curta.
     */
    @GameTest(template = MOLDE, batch = LOTE_AGUA, timeoutTicks = 120)
    public static void barcoNaLagoaContaComoAgua(GameTestHelper a) {
        Leviata l = leviata(a, new Vec3(CX, 4, CZ));
        var d = dados();
        ServerPlayer praia = jogador(a, CX, PRAIA, 23.5), remador = jogador(a, CX + 3, 6, CZ);
        var barco = net.minecraft.world.entity.EntityType.BOAT.create(a.getLevel());
        Vec3 b = a.absoluteVec(new Vec3(CX + 3, 6, CZ));
        barco.setPos(b.x, b.y, b.z);
        a.getLevel().addFreshEntity(barco);
        remador.startRiding(barco, true);
        a.runAfterDelay(70, () -> {
            a.assertTrue(remador.getVehicle() == barco, "o remador saiu do barco: o teste não prova nada");
            l.hurt(TestesMonstros.deJogador(a, praia), 1);
            a.assertTrue(l.alvoDaLuta() == remador, "o alvo devia ser quem está no barco (em " + a.relativeVec(barco.position()) + "), não " + l.alvoDaLuta());
            RegistroAtaque bote = d.ataques().get("bote");
            l.iniciarContra(bote, remador);
            a.assertValueEqual(l.maquina().ataque().recuperacao(), (int) (bote.recuperacao() * d.numero("agua_recuperacao_fator")),
                    "recuperação contra quem está no barco");
            l.discard();
            barco.discard();
            a.succeed();
        });
    }

    /**
     * Quem está na água é o alvo, mesmo com outro batendo; contra ele a recuperação cai pelo agua_recuperacao_fator. Lote
     * próprio: o jogador na água vira o alvo das Leviatãs com IA dos testes vizinhos.
     */
    @GameTest(template = MOLDE, batch = LOTE_AGUA, timeoutTicks = 120)
    public static void jogadorNaAguaEAlvoERecuperacaoCai(GameTestHelper a) {
        Leviata l = leviata(a, new Vec3(CX, 4, CZ));
        var d = dados();
        ServerPlayer praia = jogador(a, CX, PRAIA, 23.5), nado = jogador(a, CX + 3, 4, CZ);
        a.assertTrue(nado.isInWater() && !praia.isInWater(), "os jogadores do teste não estão onde deviam: o teste não prova nada");
        a.runAfterDelay(70, () -> {
            l.hurt(TestesMonstros.deJogador(a, praia), 1);
            a.assertTrue(l.alvoDaLuta() == nado, "o alvo devia ser quem está na água, não " + l.alvoDaLuta());
            RegistroAtaque bote = d.ataques().get("bote");
            l.iniciarContra(bote, nado);
            int esperada = (int) (bote.recuperacao() * d.numero("agua_recuperacao_fator"));
            a.assertTrue(esperada < bote.recuperacao(), "agua_recuperacao_fator 1 no JSON: o teste não prova nada");
            a.assertValueEqual(l.maquina().ataque().recuperacao(), esperada, "recuperação contra quem está na água");
            Leviata outra = leviata(a, new Vec3(CX, 4, CZ - 3)); // a máquina da primeira já está no aviso
            outra.iniciarContra(bote, praia);
            a.assertValueEqual(outra.maquina().ataque().recuperacao(), bote.recuperacao(), "recuperação contra quem está na praia");
            l.discard();
            outra.discard();
            a.succeed();
        });
    }

    /** Longe por longe_ticks: cura, e volta ao centro nadando (não teleporta), sempre na água. */
    @GameTest(template = MOLDE, batch = LOTE, timeoutTicks = 300)
    public static void longeCuraEVoltaNadando(GameTestHelper a) {
        Leviata l = leviata(a, new Vec3(CX, 4, CZ));
        var d = dados();
        BlockPos centro = l.centro();
        l.teleportTo(l.getX() + 5, l.getY(), l.getZ());
        Vec3 longe = l.position();
        l.setHealth(l.getMaxHealth() / 2);
        float antes = l.getHealth();
        for (int i = 0; i < d.numero("longe_ticks"); i++) {
            l.respostaLonge(d, 1000);
        }
        a.assertTrue(l.getHealth() > antes, "longe por longe_ticks e não curou");
        a.assertTrue(l.position().distanceTo(longe) < 0.01, "teleportou para o centro: " + a.relativeVec(l.position()));
        a.assertTrue(centro.equals(l.voltando()), "não está voltando ao centro: " + l.voltando());
        l.setNoAi(false);
        boolean[] seco = {false};
        a.onEachTick(() -> seco[0] |= l.cabecaEmTerra());
        a.succeedWhen(() -> {
            a.assertFalse(seco[0], "saiu da água na volta");
            double dist = Math.hypot(l.getX() - centro.getX() - 0.5, l.getZ() - centro.getZ() - 0.5);
            a.assertTrue(dist <= 2, "ainda a " + dist + " do centro");
            l.discard();
        });
    }

    // ------------------------------------------------------------ covil, isca e peças (Fase 3)

    /** Estrutura, conjunto e tag de biomas da lagoa carregaram; a peça é a lagoa e o chefão é a Leviatã. */
    @GameTest(template = "piso_3x3")
    public static void lagoaRegistrada(GameTestHelper a) {
        var reg = a.getLevel().registryAccess();
        var id = ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "covil_leviata");
        var e = (EstruturaCovil) reg.registryOrThrow(Registries.STRUCTURE).get(id);
        a.assertTrue(e != null && e.peca.equals("lagoa") && e.chefe.equals(Leviata.ID), "estrutura covil_leviata");
        a.assertTrue(reg.registryOrThrow(Registries.STRUCTURE_SET).containsKey(id), "structure_set covil_leviata");
        var biomas = reg.registryOrThrow(Registries.BIOME);
        var tag = biomas.getTag(net.minecraft.tags.TagKey.create(Registries.BIOME,
                ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "has_structure/covil_leviata"))).orElseThrow();
        for (var dentro : List.of(net.minecraft.world.level.biome.Biomes.SWAMP, net.minecraft.world.level.biome.Biomes.MANGROVE_SWAMP,
                net.minecraft.world.level.biome.Biomes.RIVER)) {
            a.assertTrue(tag.contains(biomas.getHolderOrThrow(dentro)), "a tag da lagoa não tem " + dentro.location());
        }
        a.assertFalse(tag.contains(biomas.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS)), "a tag da lagoa tem planícies");
        a.succeed();
    }

    /**
     * A peça do JSON montada longe da grade (o GameTest não gera estrutura): água no raio com o fundo de lama, a praia de
     * areia na beira, ar acima, e o núcleo no fundo do centro com a Leviatã.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 200, batch = LOTE)
    public static void lagoaGeraAguaPraiaENucleo(GameTestHelper a) {
        var nivel = a.getLevel();
        var e = (EstruturaCovil) nivel.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "covil_leviata"));
        BlockPos o = a.absolutePos(BlockPos.ZERO).offset(0, 10, 30_000);
        BlockPos c = new BlockPos((o.getX() >> 4 << 4) + 8, o.getY(), (o.getZ() >> 4 << 4) + 8);
        PecaLagoa peca = (PecaLagoa) e.peca(c, c.getY(), (x, z) -> c.getY());
        BoundingBox caixa = peca.getBoundingBox();
        try {
            for (int cx = caixa.minX() >> 4; cx <= caixa.maxX() >> 4; cx++) {
                for (int cz = caixa.minZ() >> 4; cz <= caixa.maxZ() >> 4; cz++) {
                    var chunk = new ChunkPos(cx, cz);
                    var doChunk = new BoundingBox(Math.max(caixa.minX(), chunk.getMinBlockX()), caixa.minY(), Math.max(caixa.minZ(), chunk.getMinBlockZ()),
                            Math.min(caixa.maxX(), chunk.getMaxBlockX()), caixa.maxY(), Math.min(caixa.maxZ(), chunk.getMaxBlockZ()));
                    peca.postProcess(nivel, nivel.structureManager(), nivel.getChunkSource().getGenerator(), nivel.getRandom(), doChunk, chunk, c);
                }
            }
            List<String> erros = new ArrayList<>();
            for (int dx = -e.distancia; dx <= e.distancia; dx++) {
                for (int dz = -e.distancia; dz <= e.distancia; dz++) {
                    double r = Math.hypot(dx, dz);
                    BlockPos topo = c.offset(dx, 0, dz);
                    if (r <= e.raio + 0.5) {
                        for (int y = 0; y < e.altura; y++) {
                            if (!nivel.getFluidState(topo.below(y)).is(FluidTags.WATER) && erros.size() < 5) erros.add("sem água em " + dx + "," + -y + "," + dz);
                        }
                    } else if (r <= e.raio + 2 && !nivel.getBlockState(topo).is(Blocks.SAND) && erros.size() < 10) {
                        erros.add("beira sem areia em " + dx + "," + dz + ": " + nivel.getBlockState(topo));
                    }
                    if (r <= e.distancia && !nivel.getBlockState(topo.above(4)).isAir() && erros.size() < 15) {
                        erros.add("sem ar acima em " + dx + "," + dz);
                    }
                }
            }
            a.assertTrue(erros.isEmpty(), "lagoa: " + erros);
            a.assertTrue(nivel.getBlockEntity(peca.nucleo()) instanceof NucleoCovilBE n && n.chefe().equals(Leviata.ID),
                    "núcleo sem a Leviatã no fundo: " + nivel.getBlockState(peca.nucleo()));
            a.assertTrue(peca.nucleo().equals(c.below(e.altura)), "o núcleo não está no fundo do centro: " + peca.nucleo());
        } finally {
            for (BlockPos p : BlockPos.betweenClosed(caixa.minX(), caixa.minY(), caixa.minZ(), caixa.maxX(), caixa.maxY(), caixa.maxZ())) {
                if (!nivel.getBlockState(p).isAir()) {
                    nivel.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
            nivel.getEntitiesOfClass(ItemEntity.class, AABB.of(caixa)).forEach(Entity::discard);
        }
        a.succeed();
    }

    /** Isca da Leviatã no covil dela, morto: consumida, a Leviatã nasce depois de isca_aviso. */
    @GameTest(template = "piso_9x9", timeoutTicks = 300, batch = LOTE)
    public static void iscaChamaALeviataNoCovilMorto(GameTestHelper a) {
        BlockPos centro = a.absolutePos(new BlockPos(4, 1, 4));
        COVIS.add(centro);
        var registro = RegistroCovis.de(a.getLevel());
        registro.registrar(centro, Leviata.ID);
        registro.morreu(centro, a.getLevel().getGameTime());
        ServerPlayer p = TestesAranha.jogador(a, 6.5, 6.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Leviatas.ISCA_DE_LEVIATA.get()));
        Leviatas.ISCA_DE_LEVIATA.get().use(a.getLevel(), p, InteractionHand.MAIN_HAND);
        a.assertTrue(p.getMainHandItem().isEmpty(), "a isca da Leviatã não foi consumida");
        int aviso = (int) dados().numero("isca_aviso");
        a.runAfterDelay(aviso + 5, () -> {
            var vivas = a.getLevel().getEntitiesOfClass(Leviata.class, new AABB(centro).inflate(3), Leviata::isAlive);
            a.assertValueEqual(vivas.size(), 1, "Leviatãs no centro depois do aviso");
            vivas.forEach(Entity::discard);
            registro.remover(centro);
            a.succeed();
        });
    }

    /** Golpe de 1,5 × a contribuição mínima: quem bateu fica elegível ao drop. */
    private static void matar(GameTestHelper a, ServerPlayer... quem) {
        Leviata l = leviata(a, new Vec3(CX, 4, CZ));
        double minima = io.github.dyegotkrd.vaporescama.ConfigServidor.CONTRIBUICAO_MINIMA.get();
        for (ServerPlayer p : quem) {
            l.invulnerableTime = 0;
            l.hurt(a.getLevel().damageSources().playerAttack(p), (float) (l.getMaxHealth() * minima * 1.5));
        }
        l.die(a.getLevel().damageSources().generic());
        l.discard();
    }

    /** Cada jogador que contribuiu recebe a carcaça; a primeira morte dá a bexiga de pressão uma vez só. */
    @GameTest(template = MOLDE, batch = LOTE)
    public static void carcacaPorJogadorEBexigaNaPrimeiraMorte(GameTestHelper a) {
        int bexigas = (int) dados().numero("bexiga_primeira_morte");
        a.assertTrue(bexigas > 0, "bexiga_primeira_morte 0 no JSON: o teste não prova nada");
        ServerPlayer p1 = jogador(a, 2.5, PRAIA, 2.5), p2 = jogador(a, 26.5, PRAIA, 26.5);
        matar(a, p1, p2);
        for (ServerPlayer p : List.of(p1, p2)) {
            a.assertValueEqual(p.getInventory().countItem(Leviatas.CARCACA_DE_LEVIATA.get()), 1, "carcaças");
            a.assertValueEqual(p.getInventory().countItem(Leviatas.BEXIGA_DE_PRESSAO.get()), bexigas, "bexigas na primeira morte");
            a.assertTrue(MarcaGlandula.recebeu(p, Leviata.MARCA_BEXIGA), "a marca da bexiga não ficou");
        }
        matar(a, p1);
        a.assertValueEqual(p1.getInventory().countItem(Leviatas.CARCACA_DE_LEVIATA.get()), 2, "carcaças depois da segunda morte");
        a.assertValueEqual(p1.getInventory().countItem(Leviatas.BEXIGA_DE_PRESSAO.get()), bexigas, "bexigas depois da segunda morte");
        a.succeed();
    }

    private static final BlockPos MAQUINA = new BlockPos(1, 1, 1);

    /** A carcaça na bancada com vapor rende a bexiga e os óleos. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void carcacaDaLeviataRendeBexigaEOleo(GameTestHelper a) {
        a.setBlock(MAQUINA, Maquinas.BANCADA.get());
        BancadaBE be = a.getBlockEntity(MAQUINA);
        be.itens().insertItem(MaquinaProcessoBE.ENTRADA, new ItemStack(Leviatas.CARCACA_DE_LEVIATA.get()), false);
        a.assertFalse(be.itens().getStackInSlot(MaquinaProcessoBE.ENTRADA).isEmpty(), "a bancada recusou a carcaça");
        var rede = GerenciadorRedes.de(a.getLevel()).rede(a.absolutePos(MAQUINA));
        a.onEachTick(() -> rede.adicionar(10 - rede.vapor()));
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.ENTRADA).isEmpty(), "a carcaça ainda está na entrada");
            int bexiga = 0, oleo = 0;
            for (int i = 0; i < BancadaBE.SAIDAS; i++) {
                ItemStack s = be.itens().getStackInSlot(MaquinaProcessoBE.SAIDA + i);
                bexiga += s.is(Leviatas.BEXIGA_DE_PRESSAO.get()) ? s.getCount() : 0;
                oleo += s.is(Leviatas.OLEO_DE_LEVIATA.get()) ? s.getCount() : 0;
            }
            a.assertValueEqual(bexiga, 1, "bexigas");
            a.assertValueEqual(oleo, 3, "óleos");
        });
    }

    /** Dois óleos no triturador viram a isca da Leviatã. */
    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void trituradorFazAIscaDaLeviata(GameTestHelper a) {
        a.setBlock(MAQUINA, Maquinas.TRITURADOR.get());
        TrituradorBE be = a.getBlockEntity(MAQUINA);
        be.itens().insertItem(TrituradorBE.ENTRADA, new ItemStack(Leviatas.OLEO_DE_LEVIATA.get(), 2), false);
        a.assertFalse(be.itens().getStackInSlot(TrituradorBE.ENTRADA).isEmpty(), "o triturador recusou o óleo");
        var rede = GerenciadorRedes.de(a.getLevel()).rede(a.absolutePos(MAQUINA));
        a.onEachTick(() -> rede.adicionar(10 - rede.vapor()));
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(TrituradorBE.SAIDA).is(Leviatas.ISCA_DE_LEVIATA.get()), "sem isca na saída");
            a.assertTrue(be.itens().getStackInSlot(TrituradorBE.ENTRADA).isEmpty(), "sobrou óleo");
        });
    }

    /** O aviso de cada ataque toca o som dele, de alcance fixo 32 (as bolhas do mergulho, o chiado da bolsa). */
    @GameTest(template = "piso_3x3")
    public static void avisosComAlcanceFixo(GameTestHelper a) {
        for (String ataque : Leviata.ATAQUES) {
            var som = io.github.dyegotkrd.vaporescama.som.Sons.aviso(Leviata.ID, ataque);
            a.assertTrue(som != null, "sem som de aviso: " + ataque);
            a.assertValueEqual(som.getRange(1f), 32f, ataque + ": alcance do aviso");
        }
        a.succeed();
    }

    /** O chicote pega quem está no arco e puxa para a água (na direção dela); o jato empurra para trás (para longe dela). */
    @GameTest(template = MOLDE, batch = LOTE, timeoutTicks = 120)
    public static void chicotePuxaEJatoEmpurra(GameTestHelper a) {
        ServerPlayer chicote = jogador(a, CX, PRAIA, 23.5), jato = jogador(a, CX + 0.5, PRAIA, 29.5); // a 13: fora do arco do chicote
        a.runAfterDelay(70, () -> {
            Leviata l = leviata(a, new Vec3(CX, 5, 16.5));
            // Leviatãs com IA de testes vizinhos do lote miram jogadores a 40 blocos: um golpe delas tirava o jogador da
            // linha ou o deixava nos quadros de invulnerabilidade (falha intermitente vista na revisão).
            for (ServerPlayer p : List.of(chicote, jato)) {
                Vec3 v = a.absoluteVec(p == chicote ? new Vec3(CX, PRAIA, 23.5) : new Vec3(CX + 0.5, PRAIA, 29.5));
                p.teleportTo(v.x, v.y, v.z);
                p.setDeltaMovement(Vec3.ZERO);
                p.invulnerableTime = 0;
                p.setHealth(p.getMaxHealth());
            }
            l.aplicarGolpe(l.ataqueEfetivo("chicote"), dados());
            a.assertTrue(chicote.getHealth() < chicote.getMaxHealth(), "o chicote não pegou quem está no arco");
            a.assertTrue(chicote.getDeltaMovement().z < 0, "o chicote não puxou para a água: " + chicote.getDeltaMovement());
            l.aplicarGolpe(l.ataqueEfetivo("jato"), dados());
            a.assertTrue(jato.getHealth() < jato.getMaxHealth(), "o jato não pegou quem está na linha");
            a.assertTrue(jato.getDeltaMovement().z > 0, "o jato não empurrou para trás: " + jato.getDeltaMovement());
            l.discard();
            a.succeed();
        });
    }

    /** Só golpe de jogador quebra parte (invariante 5): golpe sem jogador, por mais forte, deixa a barbatana inteira. */
    @GameTest(template = MOLDE, batch = LOTE)
    public static void golpeSemJogadorNaoQuebraParte(GameTestHelper a) {
        Leviata l = leviata(a, new Vec3(CX, 4, CZ));
        for (int i = 0; i < 40; i++) {
            l.invulnerableTime = 0;
            l.hurtParte(l.parteEntidade("barbatana"), a.getLevel().damageSources().generic(), 100);
        }
        a.assertFalse(l.quebrada("barbatana"), "a barbatana quebrou sem golpe de jogador");
        l.discard();
        a.succeed();
    }

    /** {@code /vaporescama arena leviata}: a lagoa do JSON em volta do ponto, a Leviatã na água e o covil registrado. */
    @GameTest(template = "piso_3x3", timeoutTicks = 100, batch = LOTE)
    public static void arenaDaLeviataEALagoa(GameTestHelper a) {
        var nivel = a.getLevel();
        BlockPos o = a.absolutePos(BlockPos.ZERO).offset(0, 10, 40_000);
        BlockPos centro = new BlockPos((o.getX() >> 4 << 4) + 8, o.getY(), (o.getZ() >> 4 << 4) + 8);
        var registro = RegistroCovis.de(nivel);
        var c = io.github.dyegotkrd.vaporescama.mundo.ArenaTeste.construir(nivel, centro, 3, Leviata.ID);
        try {
            a.assertTrue(c instanceof Leviata, "nasceu " + c.getType() + " na arena da Leviatã");
            a.assertTrue(nivel.getFluidState(c.blockPosition()).is(FluidTags.WATER), "a Leviatã não nasceu na água: " + nivel.getBlockState(c.blockPosition()));
            a.assertValueEqual(registro.de(c.covil()).orElseThrow().chefe, Leviata.ID, "chefão do covil");
            a.assertFalse(nivel.getBlockState(c.covil().below()).is(EstruturaCovil.NUCLEO.get()), "a arena deixou o núcleo, que registraria outro covil");
        } finally {
            registro.remover(c.covil());
            c.discard();
            for (BlockPos p : BlockPos.betweenClosed(centro.offset(-15, -7, -15), centro.offset(15, 9, 15))) {
                if (!nivel.getBlockState(p).isAir()) {
                    nivel.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        a.succeed();
    }

    /** Lagoa drenada: em seco por ticks_seco ela some, sem drop (o covil fica morto até o retorno). */
    @GameTest(template = "piso_9x9", batch = LOTE_SECO, timeoutTicks = 600)
    public static void emSecoSomeSemDrop(GameTestHelper a) {
        Leviata l = a.spawn(Leviatas.LEVIATA.get(), new Vec3(4.5, 1, 4.5));
        VIVAS.add(l);
        l.setNoAi(false);
        int seco = (int) dados().numero("ticks_seco");
        a.runAfterDelay(seco - 20, () -> a.assertTrue(l.isAlive() && !l.isRemoved(), "sumiu antes de ticks_seco"));
        a.runAfterDelay(seco + 20, () -> {
            a.assertTrue(l.isRemoved(), "em seco por ticks_seco e não sumiu");
            a.assertValueEqual(noChao(a, l, Leviatas.CARCACA_DE_LEVIATA.get()), 0, "carcaças no chão");
            a.succeed();
        });
    }
}
