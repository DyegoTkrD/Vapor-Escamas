package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.ajuste.BancadaAjusteBE;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.entidade.BesouroCouracado;
import io.github.dyegotkrd.vaporescama.entidade.Mobs;
import io.github.dyegotkrd.vaporescama.equipamento.Componentes;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamento;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamentos;
import io.github.dyegotkrd.vaporescama.equipamento.ParteArma;
import io.github.dyegotkrd.vaporescama.montagem.MontadoraBE;
import io.github.dyegotkrd.vaporescama.mundo.Minerios;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.List;
import java.util.Map;

/** Equipamento do tier 2 (PLAN-0031): montante e marreta, reparo pelo chassi, tirar e trocar na bancada, prata lunar, corte 3. */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesEquipamentoT2 {
    private TestesEquipamentoT2() {}

    private static final BlockPos MONTADORA = new BlockPos(0, 1, 0);

    private static Item chifre() { return VaporEscama.CHIFRE_INCANDESCENTE.get(); }
    private static Item cauda() { return VaporEscama.PONTA_DE_CAUDA.get(); }
    private static Item oleo() { return VaporEscama.OLEO_DE_CALDRAX.get(); }
    private static Item mandibula() { return Mobs.MANDIBULA_MECANICA.get(); }

    private static List<Holder<Item>> holders(Item... itens) {
        return java.util.Arrays.stream(itens).map(i -> (Holder<Item>) i.builtInRegistryHolder()).toList();
    }

    private static int encaixes(ItemStack item) {
        return Equipamento.de(item).flatMap(Equipamento::encaixes).orElse(0);
    }

    /** Lâmina de chifre com o chassi dado e a empunhadura de prata lunar. */
    private static ItemStack lamina(Item chassi) {
        return TestesMontagem.montada(Equipamentos.LAMINA.get(), chifre(), chassi, Equipamentos.EMPUNHADURA_DE_PRATA_LUNAR.get());
    }

    // --- Fase 2: montante e marreta ---

    /**
     * Cinco partes na ordem viram o montante, com 2 encaixes (o do item e o do chassi de prata lunar); as mesmas sem
     * guarda e pomo, a lâmina; a guarda fora de ordem, nada.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void montadoraMontaOMontante(GameTestHelper a) {
        Item guarda = Equipamentos.GUARDA_DE_PRATA_LUNAR.get(), chassi = Equipamentos.CHASSI_DE_PRATA_LUNAR.get(),
                emp = Equipamentos.EMPUNHADURA_DE_PRATA_LUNAR.get(), pomo = Equipamentos.POMO_DE_PRATA_LUNAR.get();
        MontadoraBE be = TestesMontagem.montadora(a, MONTADORA, chifre(), guarda, chassi, emp, pomo);
        MontadoraBE tres = TestesMontagem.montadora(a, new BlockPos(2, 1, 2), chifre(), chassi, emp);
        MontadoraBE foraDeOrdem = TestesMontagem.montadora(a, new BlockPos(2, 1, 0), chifre(), chassi, guarda, emp, pomo);
        a.assertTrue(tres.resultado().map(r -> r.is(Equipamentos.LAMINA.get())).orElse(false), "sem guarda e pomo não deu a lâmina: " + tres.resultado());
        a.assertTrue(foraDeOrdem.resultado().isEmpty(), "a guarda fora de ordem montou: " + foraDeOrdem.resultado());
        TestesMontagem.pressao(a, MONTADORA, 5);
        a.succeedWhen(() -> {
            ItemStack saida = be.itens().getStackInSlot(MontadoraBE.SAIDA);
            a.assertTrue(saida.is(Equipamentos.MONTANTE.get()), "saída: " + saida);
            a.assertValueEqual(saida.get(Componentes.PARTES.get()), holders(chifre(), guarda, chassi, emp, pomo), "partes do montante");
            a.assertTrue(saida.is(Equipamento.LAMINAS), "o montante fora da tag laminas");
            a.assertValueEqual(Equipamento.corte(saida), 2, "corte do montante (o da cabeça)");
            a.assertValueEqual(encaixes(saida), 2, "encaixes do montante com chassi de prata lunar");
        });
    }

    /** Ponta de cauda, chassi, empunhadura e pomo viram a marreta, na tag dos martelos. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void montadoraMontaAMarreta(GameTestHelper a) {
        MontadoraBE be = TestesMontagem.montadora(a, MONTADORA, cauda(), Equipamentos.CHASSI.get(), Items.STICK, Equipamentos.POMO_DE_PRATA_LUNAR.get());
        TestesMontagem.pressao(a, MONTADORA, 5);
        a.succeedWhen(() -> {
            ItemStack saida = be.itens().getStackInSlot(MontadoraBE.SAIDA);
            a.assertTrue(saida.is(Equipamentos.MARRETA.get()), "saída: " + saida + " (progresso " + be.progresso() + ")");
            a.assertTrue(saida.is(Equipamento.MARTELOS), "a marreta fora da tag martelos");
            a.assertValueEqual(encaixes(saida), 1, "encaixes da marreta com chassi de ferro");
        });
    }

    // --- Fase 3: reparo pelo chassi ---

    private static ItemStack naBigorna(GameTestHelper a, ItemStack arma, Item lingote) {
        ServerPlayer p = a.makeMockServerPlayerInLevel();
        var menu = new net.minecraft.world.inventory.AnvilMenu(0, p.getInventory(),
                net.minecraft.world.inventory.ContainerLevelAccess.create(a.getLevel(), a.absolutePos(MONTADORA)));
        menu.getSlot(0).set(arma.copy());
        menu.getSlot(1).set(new ItemStack(lingote));
        menu.createResult();
        return menu.getSlot(2).getItem();
    }

    /** O lingote do chassi repara (e as partes ficam); o de outro chassi, não. */
    @GameTest(template = "piso_3x3", timeoutTicks = 20)
    public static void bigornaReparaSoComOLingoteDoChassi(GameTestHelper a) {
        Item ferro = Items.IRON_INGOT, oricalco = Minerios.ORICALCO.lingote().get(), prata = Minerios.PRATA_LUNAR.lingote().get();
        Map<Item, List<Item>> casos = Map.of(Equipamentos.CHASSI.get(), List.of(ferro, oricalco, prata),
                Equipamentos.CHASSI_DE_ORICALCO.get(), List.of(oricalco, ferro, prata),
                Equipamentos.CHASSI_DE_PRATA_LUNAR.get(), List.of(prata, ferro, oricalco));
        casos.forEach((chassi, lingotes) -> {
            ItemStack gasta = lamina(chassi);
            gasta.setDamageValue(gasta.getMaxDamage() - 1);
            for (int i = 0; i < lingotes.size(); i++) {
                ItemStack r = naBigorna(a, gasta, lingotes.get(i));
                String caso = chassi + " com " + lingotes.get(i);
                if (i == 0) {
                    a.assertTrue(r.is(Equipamentos.LAMINA.get()) && r.getDamageValue() < gasta.getDamageValue(), "não reparou " + caso + ": " + r);
                    a.assertValueEqual(r.get(Componentes.PARTES.get()), gasta.get(Componentes.PARTES.get()), "partes depois de " + caso);
                } else {
                    a.assertTrue(r.isEmpty(), "reparou " + caso + ": " + r);
                }
            }
        });
        a.succeed();
    }

    /**
     * {@code /reload} (o pacote do lote de reload de {@link TestesEquipamento}) põe o lingote de cobre como chassi com 2
     * encaixes e reparo de ouro: a lâmina com ele tem 3 encaixes e o ouro a repara, o ferro não. Sem reiniciar.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 400, batch = TestesEquipamento.LOTE_RELOAD)
    public static void reloadMudaEncaixesEReparo(GameTestHelper a) {
        a.succeedWhen(() -> {
            a.assertTrue(TestesEquipamento.recarga.isDone() && !TestesEquipamento.recarga.isCompletedExceptionally(), "recarga em andamento ou falhou");
            ItemStack arma = TestesMontagem.montada(Equipamentos.LAMINA.get(), chifre(), Items.COPPER_INGOT, Items.STICK);
            a.assertValueEqual(encaixes(arma), 3, "encaixes com o chassi de cobre do pacote");
            arma.setDamageValue(arma.getMaxDamage() - 1);
            a.assertFalse(naBigorna(a, arma, Items.GOLD_INGOT).isEmpty(), "o ouro do pacote não reparou");
            a.assertTrue(naBigorna(a, arma, Items.IRON_INGOT).isEmpty(), "o ferro reparou o chassi de cobre");
        });
    }

    // --- Fase 4: tirar reforço e trocar parte ---

    private static void naoComeca(GameTestHelper a, BancadaAjusteBE be, String caso) {
        a.assertTrue(be.resultado().isEmpty(), "resultado com " + caso + ": " + be.resultado());
        int material = be.itens().getStackInSlot(BancadaAjusteBE.MATERIAL).getCount();
        a.runAfterDelay(30, () -> {
            a.assertValueEqual(be.progresso(), 0.0, "progresso com " + caso);
            a.assertValueEqual(be.itens().getStackInSlot(BancadaAjusteBE.MATERIAL).getCount(), material, "material gasto com " + caso);
            a.assertTrue(be.itens().getStackInSlot(BancadaAjusteBE.SAIDA).isEmpty(), "saída com " + caso);
            a.succeed();
        });
    }

    /** Tesoura com dois reforços postos: sai o último (a mandíbula), o primeiro fica, o encaixe libera e a tesoura é gasta. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void tiraOUltimoReforco(GameTestHelper a) {
        ItemStack arma = TestesAjuste.comReforcos(lamina(Equipamentos.CHASSI_DE_PRATA_LUNAR.get()), oleo(), mandibula());
        a.assertValueEqual(encaixes(arma), 2, "encaixes da lâmina com chassi de prata lunar");
        BancadaAjusteBE be = TestesAjuste.bancada(a, arma.copy(), new ItemStack(Items.SHEARS));
        TestesAjuste.vaporNaFaixa(a);
        a.succeedWhen(() -> {
            ItemStack saida = be.itens().getStackInSlot(BancadaAjusteBE.SAIDA);
            a.assertTrue(saida.is(Equipamentos.LAMINA.get()), "saída: " + saida);
            a.assertValueEqual(saida.get(Componentes.REFORCOS.get()), holders(oleo()), "reforços que ficaram");
            a.assertValueEqual(saida.get(Componentes.PARTES.get()), arma.get(Componentes.PARTES.get()), "partes depois de tirar");
            ItemStack material = be.itens().getStackInSlot(BancadaAjusteBE.MATERIAL);
            a.assertTrue(material.is(mandibula()) && material.getCount() == 1, "no material: " + material + " (esperada a mandíbula, sem a tesoura)");
            a.assertTrue(be.itens().getStackInSlot(BancadaAjusteBE.EQUIPAMENTO).isEmpty(), "a lâmina ficou na entrada");
        });
    }

    /** Troca de parte: a parte velha volta no compartimento do material, que esvaziou. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void oQueVoltaFicaNoMaterial(GameTestHelper a) {
        BancadaAjusteBE be = TestesAjuste.bancada(a, lamina(Equipamentos.CHASSI.get()), new ItemStack(Equipamentos.CHASSI_DE_ORICALCO.get()));
        TestesAjuste.vaporNaFaixa(a);
        a.succeedWhen(() -> {
            a.assertFalse(be.itens().getStackInSlot(BancadaAjusteBE.SAIDA).isEmpty(), "ainda trocando");
            ItemStack material = be.itens().getStackInSlot(BancadaAjusteBE.MATERIAL);
            a.assertTrue(material.is(Equipamentos.CHASSI.get()) && material.getCount() == 1, "no material: " + material + " (esperado o chassi de ferro)");
        });
    }

    /**
     * Trocar o chassi de oricalco pelo de prata lunar numa lâmina engraxada e gasta: a saída tem o chassi novo, o
     * reforço e o mesmo desgaste. Desgaste que não cabe na durabilidade nova recusa a troca (revisão: limitá-lo fazia
     * trocar e destrocar reparar de graça).
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void trocaOChassiEMantemReforcosEDano(GameTestHelper a) {
        ItemStack arma = TestesAjuste.comReforcos(lamina(Equipamentos.CHASSI_DE_ORICALCO.get()), oleo());
        arma.setDamageValue(300);
        BancadaAjusteBE be = TestesAjuste.bancada(a, arma.copy(), new ItemStack(Equipamentos.CHASSI_DE_PRATA_LUNAR.get()));
        // Limite: chassi de prata lunar (700) por ferro (250) numa lâmina quase quebrada; só o resultado calculado.
        ItemStack forte = lamina(Equipamentos.CHASSI_DE_PRATA_LUNAR.get());
        forte.setDamageValue(forte.getMaxDamage() - 1);
        a.setBlock(new BlockPos(0, 1, 2), io.github.dyegotkrd.vaporescama.maquina.Maquinas.AJUSTE.get());
        BancadaAjusteBE limite = a.getBlockEntity(new BlockPos(0, 1, 2));
        ((IItemHandlerModifiable) limite.itensDaTela()).setStackInSlot(BancadaAjusteBE.EQUIPAMENTO, forte);
        ((IItemHandlerModifiable) limite.itensDaTela()).setStackInSlot(BancadaAjusteBE.MATERIAL, new ItemStack(Equipamentos.CHASSI.get()));
        a.assertTrue(limite.resultado().isEmpty(), "trocou com desgaste acima da durabilidade nova: " + limite.resultado());
        // Desgaste que cabe por um: troca, e o desgaste vem inteiro.
        int maxComFerro = lamina(Equipamentos.CHASSI.get()).getMaxDamage();
        forte.setDamageValue(maxComFerro - 1);
        ((IItemHandlerModifiable) limite.itensDaTela()).setStackInSlot(BancadaAjusteBE.EQUIPAMENTO, forte);
        a.assertValueEqual(limite.resultado().map(ItemStack::getDamageValue).orElse(-1), maxComFerro - 1, "desgaste que cabe na durabilidade nova");
        ((IItemHandlerModifiable) limite.itensDaTela()).setStackInSlot(BancadaAjusteBE.EQUIPAMENTO, ItemStack.EMPTY);
        TestesAjuste.vaporNaFaixa(a);
        a.succeedWhen(() -> {
            ItemStack saida = be.itens().getStackInSlot(BancadaAjusteBE.SAIDA);
            a.assertTrue(saida.is(Equipamentos.LAMINA.get()), "saída: " + saida);
            a.assertValueEqual(saida.get(Componentes.PARTES.get()), holders(chifre(), Equipamentos.CHASSI_DE_PRATA_LUNAR.get(),
                    Equipamentos.EMPUNHADURA_DE_PRATA_LUNAR.get()), "partes depois da troca");
            a.assertValueEqual(saida.get(Componentes.REFORCOS.get()), holders(oleo()), "reforços depois da troca");
            a.assertValueEqual(saida.getDamageValue(), 300, "desgaste depois da troca");
            a.assertValueEqual(encaixes(saida), 2, "encaixes com o chassi de prata lunar");
        });
    }

    /** Dois reforços numa lâmina de chassi de prata lunar (2 encaixes): o chassi de oricalco (1 encaixe) é recusado. */
    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void trocaQueReduzEncaixeERecusada(GameTestHelper a) {
        ItemStack arma = TestesAjuste.comReforcos(lamina(Equipamentos.CHASSI_DE_PRATA_LUNAR.get()), oleo(), mandibula());
        BancadaAjusteBE be = TestesAjuste.bancada(a, arma, new ItemStack(Equipamentos.CHASSI_DE_ORICALCO.get()));
        TestesAjuste.vaporNaFaixa(a);
        naoComeca(a, be, "troca que deixa 1 encaixe para 2 reforços");
    }

    /** Ponta de cauda (golpe de martelo) numa lâmina: a arma mudaria de tipo, recusada. */
    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void trocaDeCabecaComOutroGolpeERecusada(GameTestHelper a) {
        BancadaAjusteBE be = TestesAjuste.bancada(a, lamina(Equipamentos.CHASSI.get()), new ItemStack(cauda()));
        TestesAjuste.vaporNaFaixa(a);
        naoComeca(a, be, "cabeça de martelo na lâmina");
    }

    /** Duas partes no material: a velha não teria onde voltar; não começa. Com uma, começa. */
    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void doisItensNoMaterialNaoComecam(GameTestHelper a) {
        BancadaAjusteBE be = TestesAjuste.bancada(a, lamina(Equipamentos.CHASSI.get()), new ItemStack(Equipamentos.CHASSI_DE_ORICALCO.get()));
        a.assertTrue(be.resultado().isPresent(), "com uma parte no material não troca: o teste não prova nada");
        ((IItemHandlerModifiable) be.itensDaTela()).setStackInSlot(BancadaAjusteBE.MATERIAL, new ItemStack(Equipamentos.CHASSI_DE_ORICALCO.get(), 2));
        TestesAjuste.vaporNaFaixa(a);
        naoComeca(a, be, "duas partes no material");
    }

    // --- Fase 5: ferramentas e armadura de prata lunar ---

    private static void numeros(GameTestHelper a, Item item, Double corte, double dano, double velocidade) {
        var e = Equipamento.de(new ItemStack(item)).orElseThrow();
        a.assertValueEqual(e.corte().orElse(-1), corte.intValue(), "corte de " + item);
        a.assertTrue(Math.abs(e.dano().orElse(-1.0) - dano) < 1e-9, "dano de " + item + ": " + e.dano());
        a.assertTrue(Math.abs(e.velocidadeAtaque().orElse(-1.0) - velocidade) < 1e-9, "velocidade de " + item + ": " + e.velocidadeAtaque());
    }

    /**
     * Números do data map (corte um abaixo do machado nas outras); a picareta de prata lunar colhe o minério de prata
     * lunar e a obsidiana (nível do diamante) e a de oricalco não; nenhuma colhe o que pede netherite.
     */
    @GameTest(template = "piso_9x9")
    public static void ferramentasDePrataLunar(GameTestHelper a) {
        numeros(a, Equipamentos.PICARETA_DE_PRATA_LUNAR.get(), 2.0, 5.5, 1.2);
        numeros(a, Equipamentos.MACHADO_DE_PRATA_LUNAR.get(), 3.0, 10, 1.0);
        numeros(a, Equipamentos.PA_DE_PRATA_LUNAR.get(), 2.0, 6, 1.0);
        numeros(a, Equipamentos.ENXADA_DE_PRATA_LUNAR.get(), 2.0, 1, 4.0);
        var prata = Minerios.PRATA_LUNAR;
        TestesMundo.soltaBrutoOuBloco(a, prata.pedra().get(), prata.bruto().get(), Equipamentos.PICARETA_DE_PRATA_LUNAR.get(), Equipamentos.PICARETA_DE_ORICALCO.get());
        ItemStack picareta = new ItemStack(Equipamentos.PICARETA_DE_PRATA_LUNAR.get());
        a.assertTrue(picareta.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()), "a picareta de prata lunar não colhe obsidiana");
        a.assertTrue(new ItemStack(Equipamentos.MACHADO_DE_PRATA_LUNAR.get()).is(Equipamento.LAMINAS), "o machado de prata lunar fora das lâminas");
        a.succeed();
    }

    /**
     * Números da armadura (24 de armadura, resistência 3, 2 encaixes por peça, durabilidade pelo fator 37); o peitoral
     * aceita dois reforços diferentes e recusa o terceiro e o repetido.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 20)
    public static void armaduraDePrataLunar(GameTestHelper a) {
        double armadura = 0;
        for (var peca : Equipamentos.ARMADURA_DE_PRATA_LUNAR) {
            ItemStack s = new ItemStack(peca.get());
            var e = Equipamento.de(s).orElseThrow();
            armadura += e.armadura().orElse(0.0);
            a.assertTrue(Math.abs(e.resistencia().orElse(0.0) - 3) < 1e-9, "resistência de " + peca.getId() + ": " + e.resistencia());
            a.assertValueEqual(s.getMaxDamage(), ((ArmorItem) s.getItem()).getType().getDurability(37), "durabilidade de " + peca.getId());
        }
        a.assertTrue(Math.abs(armadura - 24) < 1e-9, "armadura da prata lunar " + armadura + ", esperada 24");
        ItemStack peitoral = new ItemStack(Equipamentos.ARMADURA_DE_PRATA_LUNAR.get(1).get());
        Item placa = Mobs.PLACA_REBITADA.get(), carapaca = Mobs.CARAPACA_DE_BESOURO.get(), membrana = Mobs.MEMBRANA_DE_FOLE.get();
        BancadaAjusteBE be = TestesAjuste.bancada(a, peitoral, new ItemStack(placa));
        a.assertTrue(be.resultado().isPresent(), "o peitoral recusou o primeiro reforço");
        var tela = (IItemHandlerModifiable) be.itensDaTela();
        tela.setStackInSlot(BancadaAjusteBE.EQUIPAMENTO, TestesAjuste.comReforcos(peitoral, placa));
        tela.setStackInSlot(BancadaAjusteBE.MATERIAL, new ItemStack(carapaca));
        a.assertTrue(be.resultado().isPresent(), "o peitoral recusou o segundo reforço");
        tela.setStackInSlot(BancadaAjusteBE.MATERIAL, new ItemStack(placa));
        a.assertTrue(be.resultado().isEmpty(), "o peitoral aceitou o reforço repetido");
        tela.setStackInSlot(BancadaAjusteBE.EQUIPAMENTO, TestesAjuste.comReforcos(peitoral, placa, carapaca));
        tela.setStackInSlot(BancadaAjusteBE.MATERIAL, new ItemStack(membrana));
        a.assertTrue(be.resultado().isEmpty(), "o peitoral aceitou o terceiro reforço");
        a.succeed();
    }

    // --- Fase 6: corte 3 contra dureza 3 ---

    /** Carapaça do besouro com dureza 3 só neste lote (nenhuma parte do jogo tem dureza 3 ainda). */
    private static final String LOTE_DUREZA = "vaporescama_dureza_3";

    private static Map<net.minecraft.resources.ResourceLocation, com.google.gson.JsonElement> monstros(ServerLevel nivel) {
        Map<net.minecraft.resources.ResourceLocation, com.google.gson.JsonElement> arquivos = new java.util.HashMap<>();
        net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener.scanDirectory(
                nivel.getServer().getResourceManager(), DadosMonstro.PASTA, new com.google.gson.Gson(), arquivos);
        return arquivos;
    }

    @BeforeBatch(batch = LOTE_DUREZA)
    public static void durezaTres(ServerLevel nivel) {
        var arquivos = monstros(nivel);
        var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, BesouroCouracado.ID);
        var b = arquivos.get(id).getAsJsonObject().deepCopy();
        b.getAsJsonObject("partes").getAsJsonObject("carapaca").addProperty("dureza", 3);
        arquivos.put(id, b);
        new DadosMonstro().apply(arquivos, nivel.getServer().getResourceManager(), net.minecraft.util.profiling.InactiveProfiler.INSTANCE);
    }

    @AfterBatch(batch = LOTE_DUREZA)
    public static void durezaDeVolta(ServerLevel nivel) {
        new DadosMonstro().apply(monstros(nivel), nivel.getServer().getResourceManager(), net.minecraft.util.profiling.InactiveProfiler.INSTANCE);
    }

    /** Parte de dureza 3: o machado de oricalco (corte 2) ricocheteia; o de prata lunar (corte 3) tira vida. */
    @GameTest(template = "piso_9x9", batch = LOTE_DUREZA)
    public static void corteTresCortaDurezaTres(GameTestHelper a) {
        a.assertValueEqual(DadosMonstro.de(BesouroCouracado.ID).orElseThrow().partes().get("carapaca").dureza(), 3, "dureza do lote");
        BesouroCouracado b = TestesMonstros.mob(a, Mobs.BESOURO_COURACADO.get());
        double vida = b.parte("carapaca").vida();
        ServerPlayer p = TestesMonstros.jogador(a, 4.5, 1, 6.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Equipamentos.MACHADO_DE_ORICALCO.get()));
        b.invulnerableTime = 0;
        b.hurtParte(b.parteEntidade("carapaca"), TestesMonstros.deJogador(a, p), 1);
        a.assertValueEqual(b.parte("carapaca").vida(), vida, "vida da carapaça depois do machado de oricalco");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Equipamentos.MACHADO_DE_PRATA_LUNAR.get()));
        b.invulnerableTime = 0;
        b.hurtParte(b.parteEntidade("carapaca"), TestesMonstros.deJogador(a, p), 1);
        a.assertTrue(b.parte("carapaca").vida() < vida, "o machado de prata lunar não tirou vida da carapaça de dureza 3");
        b.discard();
        a.succeed();
    }
}
