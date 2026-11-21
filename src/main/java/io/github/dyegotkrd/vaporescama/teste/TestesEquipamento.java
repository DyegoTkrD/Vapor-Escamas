package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.Golpe;
import io.github.dyegotkrd.vaporescama.combate.Parte;
import io.github.dyegotkrd.vaporescama.entidade.Caldrax;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamento;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamentos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/** Data map de equipamento e lâmina de chifre (PLAN-0007, Fase 3); lâmina montada e tags de golpe (PLAN-0009). */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesEquipamento {
    private TestesEquipamento() {}

    private static ServerPlayer jogadorCom(GameTestHelper a, ItemStack arma) {
        ServerPlayer p = a.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        Vec3 pos = a.absoluteVec(new Vec3(4.5, 1, 8));
        p.moveTo(pos.x, pos.y, pos.z, 0, 0);
        p.setItemInHand(InteractionHand.MAIN_HAND, arma);
        return p;
    }

    /** Corte do data map contra dureza: parte com dureza acima do corte da espada de ferro ricocheteia; igual, não. */
    @GameTest(template = "piso_9x9")
    public static void corteDaEspadaDeFerroVemDoDataMap(GameTestHelper a) {
        ItemStack espada = new ItemStack(Items.IRON_SWORD);
        ServerPlayer p = jogadorCom(a, espada);
        int corte = Equipamento.corte(espada);
        a.assertTrue(Equipamento.de(espada).isPresent(), "espada de ferro sem entrada no data map");
        var fonte = a.getLevel().damageSources().playerAttack(p);
        Parte dura = new Parte("teste", 100, corte + 1, false, 0);
        Parte mole = new Parte("teste", 100, corte, false, 0);
        a.assertTrue(dura.receber(Caldrax.golpe(fonte, 10)) == Parte.Resultado.RICOCHETE, "dureza " + (corte + 1) + " não ricocheteou");
        a.assertTrue(mole.receber(Caldrax.golpe(fonte, 10)) != Parte.Resultado.RICOCHETE, "dureza " + corte + " ricocheteou");
        a.assertTrue(Equipamento.corte(TestesMontagem.laminaMontada()) > corte,
                "a lâmina do mod devia cortar mais que o jogo base (GDD: jogo base até 1, T1 do mod 2)");
        a.assertValueEqual(Equipamento.corte(new ItemStack(Equipamentos.LAMINA_DE_CHIFRE.get())), 2, "corte da lâmina de chifre legada");
        a.succeed();
    }

    /**
     * Item sem entrada no data map (arma de outro mod, mão vazia): corte 0, sem erro. PLAN-0009: a lâmina sem o
     * componente {@code partes} (dado corrompido) também, e o golpe dela não lança erro.
     */
    @GameTest(template = "piso_9x9")
    public static void itemSemEntradaTemCorteZero(GameTestHelper a) {
        ItemStack semPartes = new ItemStack(Equipamentos.LAMINA.get());
        a.assertValueEqual(Equipamento.corte(semPartes), 0, "corte da lâmina sem partes");
        a.assertValueEqual(Caldrax.golpe(a.getLevel().damageSources().playerAttack(jogadorCom(a, semPartes)), 5).corte(), 0, "golpe da lâmina sem partes");
        a.assertTrue(Equipamento.de(new ItemStack(Items.BONE)).isEmpty(), "o osso ganhou entrada");
        a.assertValueEqual(Equipamento.corte(new ItemStack(Items.STICK)), 0, "corte do graveto");
        a.assertValueEqual(Equipamento.corte(ItemStack.EMPTY), 0, "corte da mão vazia");
        a.succeed();
    }

    /** A lâmina montada é lâmina: corta a cauda, que exige lâmina (GDD, seção 4). Versão montada do teste do PLAN-0007. */
    @GameTest(template = "piso_9x9")
    public static void laminaMontadaCortaACauda(GameTestHelper a) {
        Caldrax c = a.spawn(VaporEscama.CALDRAX.get(), new Vec3(4.5, 1, 4.5));
        c.setNoAi(true);
        c.mirar(0);
        c.ataqueEfetivo("investida"); // aplica os dados
        ServerPlayer p = jogadorCom(a, TestesMontagem.laminaMontada());
        var fonte = a.getLevel().damageSources().playerAttack(p);
        for (int i = 0; i < 20 && !c.quebrada("cauda"); i++) {
            c.invulnerableTime = 0;
            c.hurtParte(c.parteEntidade("cauda"), fonte, 100);
        }
        a.assertTrue(c.quebrada("cauda"), "a lâmina montada não cortou a cauda");
        a.succeed();
    }

    private static double danoNaMao(ItemStack item) {
        double[] soma = {Attributes.ATTACK_DAMAGE.value().getDefaultValue()};
        item.forEachModifier(EquipmentSlot.MAINHAND, (atributo, mod) -> {
            if (atributo.equals(Attributes.ATTACK_DAMAGE)) {
                soma[0] += mod.amount();
            }
        });
        return soma[0];
    }

    // ------------------------------------------------------------ /reload de verdade, num lote próprio

    static final String LOTE_RELOAD = "vaporescama_equipamento_reload";
    private static final String PACOTE = "vaporescama_teste_equipamento";
    private static final double DANO_DO_PACOTE = 12;
    private static final double ARMADURA_DO_PACOTE = 10;
    private static double danoAntes;
    static CompletableFuture<Void> recarga; // PLAN-0031: TestesEquipamentoT2 entra no lote

    private static Path pasta(MinecraftServer s) {
        return s.getWorldPath(LevelResource.DATAPACK_DIR).resolve(PACOTE);
    }

    private static void apagar(Path p) {
        if (!Files.exists(p)) {
            return;
        }
        try (Stream<Path> arquivos = Files.walk(p)) {
            for (Path f : arquivos.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(f);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Recarrega como o /reload: os pacotes ligados de agora, com ou sem o do teste. */
    private static CompletableFuture<Void> recarregar(MinecraftServer s, boolean comPacote) {
        s.getPackRepository().reload();
        List<String> ligados = new ArrayList<>(s.getPackRepository().getSelectedIds());
        ligados.remove("file/" + PACOTE);
        if (comPacote) {
            ligados.add("file/" + PACOTE);
        }
        return s.reloadResources(ligados);
    }

    @BeforeBatch(batch = LOTE_RELOAD)
    public static void antes(ServerLevel nivel) {
        MinecraftServer s = nivel.getServer();
        danoAntes = danoNaMao(new ItemStack(Equipamentos.LAMINA_DE_CHIFRE.get()));
        Path p = pasta(s);
        apagar(p);
        try {
            Files.createDirectories(p.resolve("data/vaporescama/data_maps/item"));
            Files.writeString(p.resolve("pack.mcmeta"), "{\"pack\": {\"pack_format\": 48, \"description\": \"teste\"}}");
            Files.writeString(p.resolve("data/vaporescama/data_maps/item/equipamento.json"),
                    "{\"values\": {\"vaporescama:lamina_de_chifre\": {\"corte\": 2, \"dano\": " + DANO_DO_PACOTE + "}, "
                    + "\"minecraft:golden_sword\": {\"corte\": 0, \"encaixes\": 2}, "
                    + "\"vaporescama:adamantine_helmet\": {\"armadura\": " + ARMADURA_DO_PACOTE + "}}}");
            // PLAN-0009, Fase 4: um segundo reforço de arma, só no pacote.
            Files.writeString(p.resolve("data/vaporescama/data_maps/item/reforco.json"),
                    "{\"values\": {\"minecraft:honey_bottle\": {\"nome\": \"teste\", \"arma\": {\"dano\": 1}}}}");
            // PLAN-0009: item do jogo base posto nas tags de golpe só por dado.
            Files.createDirectories(p.resolve("data/vaporescama/tags/item"));
            Files.writeString(p.resolve("data/vaporescama/tags/item/martelos.json"), "{\"values\": [\"minecraft:stick\"]}");
            Files.writeString(p.resolve("data/vaporescama/tags/item/laminas.json"), "{\"values\": [\"minecraft:blaze_rod\"]}");
            // PLAN-0009: tipo de arma de 4 partes declarado só por dado, sobre a espada de madeira.
            Files.writeString(p.resolve("data/vaporescama/data_maps/item/arma_montada.json"), "{\"values\": {\"minecraft:wooden_sword\": "
                    + "{\"golpe\": \"lamina\", \"partes\": [\"cabeca\", \"chassi\", \"chassi\", \"empunhadura\"]}}}");
            // PLAN-0031: o cobre vira chassi só por dado, com encaixes e reparo (TestesEquipamentoT2.reloadMudaEncaixesEReparo).
            Files.writeString(p.resolve("data/vaporescama/data_maps/item/parte_arma.json"), "{\"values\": {\"minecraft:copper_ingot\": "
                    + "{\"parte\": \"chassi\", \"durabilidade\": 100, \"encaixes\": 2, \"reparo\": {\"item\": \"minecraft:gold_ingot\"}}}}");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        recarga = recarregar(s, true);
    }

    @AfterBatch(batch = LOTE_RELOAD)
    public static void depois(ServerLevel nivel) {
        apagar(pasta(nivel.getServer()));
        recarregar(nivel.getServer(), false); // a lâmina volta ao dano do mod; nenhum outro teste depende dele
    }

    /** Um /reload com outro dano no data map muda o dano da lâmina, sem reiniciar (o mesmo item, sem cache). */
    @GameTest(template = "piso_9x9", timeoutTicks = 400, batch = LOTE_RELOAD)
    public static void reloadMudaODanoDaLamina(GameTestHelper a) {
        a.succeedWhen(() -> {
            a.assertTrue(recarga.isDone(), "recarga em andamento");
            a.assertFalse(recarga.isCompletedExceptionally(), "a recarga falhou");
            double depois = danoNaMao(new ItemStack(Equipamentos.LAMINA_DE_CHIFRE.get()));
            a.assertTrue(Math.abs(danoAntes - DANO_DO_PACOTE) > 1e-9, "o dano do mod já era o do pacote: o teste não prova nada");
            a.assertTrue(Math.abs(depois - DANO_DO_PACOTE) < 1e-9, "dano depois do /reload " + depois + ", esperado " + DANO_DO_PACOTE
                    + " (antes " + danoAntes + ")");
        });
    }

    /**
     * O tipo de golpe sai das tags (PLAN-0009, Fase 1): o graveto, posto em {@code martelos} pelo pacote do teste, é
     * martelo; a vara de blaze, posta em {@code laminas}, corta a cauda, que exige lâmina; o osso, fora das duas, é OUTRO.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 400, batch = LOTE_RELOAD)
    public static void tipoDoGolpeVemDasTags(GameTestHelper a) {
        Caldrax c = a.spawn(VaporEscama.CALDRAX.get(), new Vec3(4.5, 1, 4.5));
        c.setNoAi(true);
        c.mirar(0);
        c.ataqueEfetivo("investida");
        a.succeedWhen(() -> {
            a.assertTrue(recarga.isDone() && !recarga.isCompletedExceptionally(), "recarga em andamento ou falhou");
            a.assertValueEqual(tipo(a, Items.STICK), Golpe.Tipo.MARTELO, "golpe do graveto");
            a.assertValueEqual(tipo(a, Items.MACE), Golpe.Tipo.MARTELO, "golpe da maça");
            a.assertValueEqual(tipo(a, Items.IRON_AXE), Golpe.Tipo.LAMINA, "golpe do machado");
            a.assertValueEqual(tipo(a, Items.BONE), Golpe.Tipo.OUTRO, "golpe do osso");
            var fonte = a.getLevel().damageSources().playerAttack(jogadorCom(a, new ItemStack(Items.BLAZE_ROD)));
            for (int i = 0; i < 20 && !c.quebrada("cauda"); i++) {
                c.invulnerableTime = 0;
                c.hurtParte(c.parteEntidade("cauda"), fonte, 100);
            }
            a.assertTrue(c.quebrada("cauda"), "a vara de blaze, na tag laminas, não cortou a cauda");
        });
    }

    private static Golpe.Tipo tipo(GameTestHelper a, net.minecraft.world.item.Item item) {
        ServerPlayer p = jogadorCom(a, new ItemStack(item));
        return Caldrax.golpe(a.getLevel().damageSources().playerAttack(p), 1).tipo();
    }

    /**
     * O número de partes é dado (PLAN-0009, "Partes de uma arma"): o pacote declara um tipo de 4 partes na espada de
     * madeira; a montadora monta chifre, chassi, chassi e graveto nela, e não monta chifre, chassi e chassi.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 700, batch = LOTE_RELOAD)
    public static void tipoDe4PartesPorDado(GameTestHelper a) {
        var chifre = VaporEscama.CHIFRE_INCANDESCENTE.get();
        var chassi = Equipamentos.CHASSI.get();
        var quatro = TestesMontagem.montadora(a, new net.minecraft.core.BlockPos(0, 1, 0), chifre, chassi, chassi, Items.STICK);
        var tres = TestesMontagem.montadora(a, new net.minecraft.core.BlockPos(2, 1, 2), chifre, chassi, chassi);
        a.onEachTick(() -> {
            for (var pos : List.of(new net.minecraft.core.BlockPos(0, 1, 0), new net.minecraft.core.BlockPos(2, 1, 2))) {
                var r = io.github.dyegotkrd.vaporescama.vapor.GerenciadorRedes.de(a.getLevel()).rede(a.absolutePos(pos));
                r.adicionar(5 * r.volume() - r.vapor());
            }
        });
        a.succeedWhen(() -> {
            a.assertTrue(recarga.isDone() && !recarga.isCompletedExceptionally(), "recarga em andamento ou falhou");
            ItemStack saida = quatro.itens().getStackInSlot(io.github.dyegotkrd.vaporescama.montagem.MontadoraBE.SAIDA);
            a.assertTrue(saida.is(Items.WOODEN_SWORD), "saída com 4 partes: " + saida + " (progresso " + quatro.progresso() + ")");
            a.assertValueEqual(saida.get(io.github.dyegotkrd.vaporescama.equipamento.Componentes.PARTES.get()).size(), 4, "partes da arma");
            a.assertValueEqual(tres.progresso(), 0.0, "progresso com chifre, chassi e chassi");
        });
    }

    /**
     * Regra de encaixe com dois reforços (só o pacote tem o segundo): a lâmina engraxada (1 encaixe) não recebe o mel
     * (encaixe cheio); a espada de ouro (2 encaixes no pacote) engraxada não recebe o óleo de novo (reforço repetido),
     * mas recebe o mel.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 400, batch = LOTE_RELOAD)
    public static void encaixeCheioEReforcoRepetidoNaoComecam(GameTestHelper a) {
        var oleo = VaporEscama.OLEO_DE_CALDRAX.get();
        var cheia = TestesAjuste.comReforcos(TestesMontagem.laminaMontada(), oleo);
        var ouro = TestesAjuste.comReforcos(new ItemStack(Items.GOLDEN_SWORD), oleo);
        a.succeedWhen(() -> {
            a.assertTrue(recarga.isDone() && !recarga.isCompletedExceptionally(), "recarga em andamento ou falhou");
            a.assertTrue(io.github.dyegotkrd.vaporescama.equipamento.Reforco.de(new ItemStack(Items.HONEY_BOTTLE)).isPresent(), "o mel não é reforço");
            a.assertTrue(io.github.dyegotkrd.vaporescama.ajuste.BancadaAjusteBE.EQUIPAMENTO_ACEITO.test(a.getLevel(), ouro), "a espada de ouro sem encaixe livre");
            a.assertTrue(resultado(a, cheia, Items.HONEY_BOTTLE).isEmpty(), "a lâmina de 1 encaixe recebeu o segundo reforço");
            a.assertTrue(resultado(a, ouro, oleo).isEmpty(), "a espada recebeu o óleo duas vezes");
            a.assertValueEqual(resultado(a, ouro, Items.HONEY_BOTTLE).map(r -> r.get(io.github.dyegotkrd.vaporescama.equipamento.Componentes.REFORCOS.get()).size()),
                    java.util.Optional.of(2), "reforços da espada com óleo e mel");
        });
    }

    private static java.util.Optional<ItemStack> resultado(GameTestHelper a, ItemStack equipamento, net.minecraft.world.item.Item material) {
        return TestesAjuste.bancada(a, equipamento.copy(), new ItemStack(material)).resultado();
    }

    // ------------------------------------------------------------ PLAN-0009, Fase 5: /reload muda a durabilidade de arma já montada

    private static final String LOTE_DURABILIDADE = "vaporescama_equipamento_reload_durabilidade";
    private static final String PACOTE_DURABILIDADE = "vaporescama_teste_durabilidade";
    private static final int DURABILIDADE_DO_PACOTE = 1234;

    private static CompletableFuture<Void> recarregar(MinecraftServer s, String pacote, boolean comPacote) {
        s.getPackRepository().reload();
        List<String> ligados = new ArrayList<>(s.getPackRepository().getSelectedIds());
        ligados.remove("file/" + pacote);
        if (comPacote) {
            ligados.add("file/" + pacote);
        }
        return s.reloadResources(ligados);
    }

    @AfterBatch(batch = LOTE_DURABILIDADE)
    public static void depoisDurabilidade(ServerLevel nivel) {
        Path p = nivel.getServer().getWorldPath(LevelResource.DATAPACK_DIR).resolve(PACOTE_DURABILIDADE);
        apagar(p);
        recarregar(nivel.getServer(), PACOTE_DURABILIDADE, false);
    }

    /**
     * A montadora monta a lâmina com chassi de oricalco; depois um /reload com outra durabilidade do chassi muda a
     * lâmina já montada (os números são lidos das partes a cada vez, nada é gravado na montagem).
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 800, batch = LOTE_DURABILIDADE)
    public static void reloadMudaADurabilidadeDaArmaJaMontada(GameTestHelper a) {
        var pos = new net.minecraft.core.BlockPos(0, 1, 0);
        var m = TestesMontagem.montadora(a, pos, VaporEscama.CHIFRE_INCANDESCENTE.get(), Equipamentos.CHASSI_DE_ORICALCO.get(), Items.STICK);
        a.onEachTick(() -> {
            var r = io.github.dyegotkrd.vaporescama.vapor.GerenciadorRedes.de(a.getLevel()).rede(a.absolutePos(pos));
            r.adicionar(5 * r.volume() - r.vapor());
        });
        ItemStack[] lamina = {ItemStack.EMPTY};
        int[] antes = {0};
        CompletableFuture<?>[] recargaDur = {null};
        a.startSequence()
                .thenWaitUntil(() -> a.assertFalse(m.itens().getStackInSlot(io.github.dyegotkrd.vaporescama.montagem.MontadoraBE.SAIDA).isEmpty(), "montando"))
                .thenExecute(() -> {
                    lamina[0] = m.itens().getStackInSlot(io.github.dyegotkrd.vaporescama.montagem.MontadoraBE.SAIDA).copy();
                    antes[0] = lamina[0].getMaxDamage();
                    a.assertTrue(antes[0] != DURABILIDADE_DO_PACOTE, "a durabilidade já era a do pacote");
                    MinecraftServer s = a.getLevel().getServer();
                    Path p = s.getWorldPath(LevelResource.DATAPACK_DIR).resolve(PACOTE_DURABILIDADE);
                    apagar(p);
                    try {
                        Files.createDirectories(p.resolve("data/vaporescama/data_maps/item"));
                        Files.writeString(p.resolve("pack.mcmeta"), "{\"pack\": {\"pack_format\": 48, \"description\": \"teste\"}}");
                        // Chassi, chifre e graveto somam: o chassi do pacote leva a lâmina a DURABILIDADE_DO_PACOTE.
                        int resto = antes[0] - io.github.dyegotkrd.vaporescama.equipamento.ParteArma.de(new ItemStack(Equipamentos.CHASSI_DE_ORICALCO.get()))
                                .orElseThrow().durabilidade();
                        Files.writeString(p.resolve("data/vaporescama/data_maps/item/parte_arma.json"),
                                "{\"values\": {\"vaporescama:chassi_de_oricalco\": {\"parte\": \"chassi\", \"durabilidade\": "
                                        + (DURABILIDADE_DO_PACOTE - resto) + "}}}");
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                    recargaDur[0] = recarregar(s, PACOTE_DURABILIDADE, true);
                })
                .thenWaitUntil(() -> a.assertTrue(recargaDur[0].isDone(), "recarga em andamento"))
                .thenExecute(() -> a.assertValueEqual(lamina[0].getMaxDamage(), DURABILIDADE_DO_PACOTE,
                        "durabilidade da lâmina já montada depois do /reload (antes " + antes[0] + ")"))
                .thenSucceed();
    }

    /** PLAN-0009, Fase 6: um /reload com outra {@code armadura} muda a do capacete de adamantino, no slot da cabeça. */
    @GameTest(template = "piso_9x9", timeoutTicks = 400, batch = LOTE_RELOAD)
    public static void reloadMudaAArmaduraDoCapacete(GameTestHelper a) {
        a.succeedWhen(() -> {
            a.assertTrue(recarga.isDone() && !recarga.isCompletedExceptionally(), "recarga em andamento ou falhou");
            double[] soma = {0};
            new ItemStack(Equipamentos.CAPACETE_DE_ADAMANTINO.get()).forEachModifier(EquipmentSlot.HEAD, (atributo, mod) -> {
                if (atributo.equals(Attributes.ARMOR)) {
                    soma[0] += mod.amount();
                }
            });
            a.assertTrue(Math.abs(soma[0] - ARMADURA_DO_PACOTE) < 1e-9, "armadura do capacete " + soma[0] + ", esperada " + ARMADURA_DO_PACOTE);
        });
    }
}
