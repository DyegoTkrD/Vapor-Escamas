package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.ConfigServidor;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.maquina.CaldeiraBE;
import io.github.dyegotkrd.vaporescama.maquina.ConversorBE;
import io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.TrituradorBE;
import io.github.dyegotkrd.vaporescama.vapor.GerenciadorRedes;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesVapor {
    private TestesVapor() {}

    private static RedeVapor rede(GameTestHelper a, int x, int y, int z) {
        return GerenciadorRedes.de(a.getLevel()).rede(a.absolutePos(new BlockPos(x, y, z)));
    }

    @GameTest(template = "piso_3x3")
    public static void tubosSeparadosLigamEDesligam(GameTestHelper a) {
        a.setBlock(0, 1, 1, Maquinas.TUBO.get());
        a.setBlock(2, 1, 1, Maquinas.TUBO.get());
        a.assertTrue(rede(a, 0, 1, 1) != rede(a, 2, 1, 1), "tubos separados deviam ser redes diferentes");
        rede(a, 0, 1, 1).adicionar(10);
        a.setBlock(1, 1, 1, Maquinas.TUBO.get());
        a.assertTrue(rede(a, 0, 1, 1) == rede(a, 2, 1, 1), "ligar pelo meio devia fundir");
        a.assertValueEqual(rede(a, 0, 1, 1).vapor(), 10.0, "vapor depois de fundir");
        a.setBlock(1, 1, 1, Blocks.AIR);
        a.assertTrue(rede(a, 0, 1, 1) != rede(a, 2, 1, 1), "tirar o meio devia dividir");
        a.assertTrue(Math.abs(rede(a, 0, 1, 1).vapor() - rede(a, 2, 1, 1).vapor()) < 1e-9, "vapor repartido pelo volume");
        a.succeed();
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void caldeiraAcesaSobeAPressao(GameTestHelper a) {
        a.setBlock(0, 1, 1, Maquinas.CALDEIRA.get());
        a.setBlock(1, 1, 1, Maquinas.TUBO.get());
        CaldeiraBE be = a.getBlockEntity(new BlockPos(0, 1, 1));
        be.itens().insertItem(0, new ItemStack(Items.COAL), false);
        a.succeedWhen(() -> {
            a.assertTrue(rede(a, 1, 1, 1).pressao() > 0.5, "pressão não subiu");
            a.assertBlockProperty(new BlockPos(0, 1, 1), EstadoMaquina.PROPRIEDADE, EstadoMaquina.FUNCIONANDO);
        });
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 40)
    public static void trituradorParaAbaixoDaFaixa(GameTestHelper a) {
        a.setBlock(1, 1, 1, Maquinas.TRITURADOR.get());
        TrituradorBE be = a.getBlockEntity(new BlockPos(1, 1, 1));
        be.itens().insertItem(TrituradorBE.ENTRADA, new ItemStack(Items.COBBLESTONE), false);
        a.runAfterDelay(20, () -> {
            a.assertValueEqual(be.progresso(), 0, "progresso sem vapor");
            a.assertBlockProperty(new BlockPos(1, 1, 1), EstadoMaquina.PROPRIEDADE, EstadoMaquina.PARADA);
            a.succeed();
        });
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void trituradorComVaporTritura(GameTestHelper a) {
        a.setBlock(1, 1, 1, Maquinas.TRITURADOR.get());
        TrituradorBE be = a.getBlockEntity(new BlockPos(1, 1, 1));
        be.itens().insertItem(TrituradorBE.ENTRADA, new ItemStack(Items.COBBLESTONE), false);
        rede(a, 1, 1, 1).adicionar(10); // volume 2: pressão 5, dentro da faixa
        a.onEachTick(() -> rede(a, 1, 1, 1).adicionar(1)); // repõe o consumo
        a.succeedWhen(() -> a.assertTrue(be.itens().getStackInSlot(TrituradorBE.SAIDA).is(Items.GRAVEL), "sem cascalho na saída"));
    }

    /**
     * O produto sai pela tela: shift-clique na saída leva ao inventário. Antes da tela, a mão vazia tirava; na primeira
     * versão nem isso funcionava (relato do Dyego). A saída não aceita item posto pelo jogador.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void telaDoTrituradorEntregaOProduto(GameTestHelper a) {
        BlockPos pos = new BlockPos(1, 1, 1);
        a.setBlock(pos, Maquinas.TRITURADOR.get());
        TrituradorBE be = a.getBlockEntity(pos);
        be.itens().insertItem(TrituradorBE.ENTRADA, new ItemStack(Items.COBBLESTONE), false);
        rede(a, 1, 1, 1).adicionar(10);
        a.onEachTick(() -> rede(a, 1, 1, 1).adicionar(1));
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(TrituradorBE.SAIDA).is(Items.GRAVEL), "ainda sem cascalho");
            var jogador = a.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            var menu = new io.github.dyegotkrd.vaporescama.maquina.MenuMaquina(0, jogador.getInventory(), be, a.absolutePos(pos), a.getLevel());
            a.assertFalse(menu.slots.get(TrituradorBE.SAIDA).mayPlace(new ItemStack(Items.COBBLESTONE)), "a saída aceitou item");
            menu.quickMoveStack(jogador, TrituradorBE.SAIDA);
            a.assertTrue(jogador.getInventory().contains(new ItemStack(Items.GRAVEL)), "o cascalho não foi para o jogador");
            a.assertTrue(be.itens().getStackInSlot(TrituradorBE.SAIDA).isEmpty(), "a saída devia esvaziar");
        });
    }

    @GameTest(template = "piso_3x3")
    public static void shiftCliqueNaoEmpilhaNaSaida(GameTestHelper a) {
        BlockPos pos = new BlockPos(1, 1, 1);
        a.setBlock(pos, Maquinas.TRITURADOR.get());
        TrituradorBE be = a.getBlockEntity(pos);
        ((net.neoforged.neoforge.items.IItemHandlerModifiable) be.itensDaTela()).setStackInSlot(TrituradorBE.SAIDA, new ItemStack(Items.GRAVEL, 10));
        // Entrada cheia de outra coisa: o cascalho (que tem receita) só teria para onde ir se a saída aceitasse.
        ((net.neoforged.neoforge.items.IItemHandlerModifiable) be.itensDaTela()).setStackInSlot(TrituradorBE.ENTRADA, new ItemStack(Items.COBBLESTONE, 64));
        var jogador = a.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        jogador.getInventory().setItem(0, new ItemStack(Items.GRAVEL, 5));
        var menu = new io.github.dyegotkrd.vaporescama.maquina.MenuMaquina(0, jogador.getInventory(), be, a.absolutePos(pos), a.getLevel());
        int indiceNoMenu = menu.slots.size() - 9; // primeiro slot da barra rápida
        menu.quickMoveStack(jogador, indiceNoMenu);
        a.assertValueEqual(be.itensDaTela().getStackInSlot(TrituradorBE.SAIDA).getCount(), 10, "a saída recebeu cascalho do jogador");
        a.succeed();
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 40)
    public static void conversorMostraCapacidadeDoJsonEVazamentoNaoDaBonus(GameTestHelper a) {
        BlockPos pos = new BlockPos(1, 1, 1);
        a.setBlock(pos, Maquinas.CONVERSOR.get());
        ConversorBE be = a.getBlockEntity(pos);
        a.assertValueEqual(be.energia().getMaxEnergyStored(), 10000, "capacidade anunciada");
        rede(a, 1, 1, 1).adicionar(20); // volume 2: pressão 10, acima da máxima 9 (vazando)
        long inicio = a.getTick();
        a.succeedWhen(() -> {
            int fe = be.energia().getEnergyStored();
            a.assertTrue(fe > 0, "sem FE");
            a.assertTrue(fe <= 20 * (a.getTick() - inicio + 1), "vazando gerou mais FE que o consumo normal: " + fe);
        });
    }

    @GameTest(template = "piso_3x3")
    public static void telaDaCaldeiraMostraPressaoECalor(GameTestHelper a) {
        BlockPos pos = new BlockPos(1, 1, 1);
        a.setBlock(pos, Maquinas.CALDEIRA.get());
        rede(a, 1, 1, 1).adicionar(20); // volume 4: pressão 5
        CaldeiraBE be = a.getBlockEntity(pos);
        var jogador = a.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var menu = new io.github.dyegotkrd.vaporescama.maquina.MenuMaquina(0, jogador.getInventory(), be, a.absolutePos(pos), a.getLevel());
        a.assertValueEqual(menu.numero(io.github.dyegotkrd.vaporescama.maquina.MenuMaquina.PRESSAO), 500, "pressão x100");
        a.assertValueEqual(menu.numero(io.github.dyegotkrd.vaporescama.maquina.MenuMaquina.ESTOURO), 1200, "estouro x100");
        a.succeed();
    }

    @GameTest(template = "piso_3x3")
    public static void trituradorRecusaItemSemReceita(GameTestHelper a) {
        a.setBlock(1, 1, 1, Maquinas.TRITURADOR.get());
        TrituradorBE be = a.getBlockEntity(new BlockPos(1, 1, 1));
        ItemStack sobra = be.itens().insertItem(TrituradorBE.ENTRADA, new ItemStack(Items.DIRT), false);
        a.assertTrue(sobra.is(Items.DIRT) && sobra.getCount() == 1, "terra entrou no triturador");
        a.assertTrue(be.itens().getStackInSlot(TrituradorBE.ENTRADA).isEmpty(), "entrada devia continuar vazia");
        a.succeed();
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 40)
    public static void valvulaSeguraAPressao(GameTestHelper a) {
        a.setBlock(1, 1, 1, Maquinas.VALVULA.get());
        a.setBlock(0, 1, 1, Maquinas.TUBO.get());
        rede(a, 1, 1, 1).adicionar(100); // volume 2: pressão 50
        a.succeedWhen(() -> a.assertTrue(rede(a, 1, 1, 1).pressao() <= 8 + 1e-9, "válvula não aliviou"));
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 40)
    public static void estouroComExplosaoDesligadaNaoQuebraBlocos(GameTestHelper a) {
        boolean antes = ConfigServidor.EXPLOSAO_QUEBRA_BLOCOS.get();
        ConfigServidor.EXPLOSAO_QUEBRA_BLOCOS.set(false);
        a.setBlock(1, 1, 1, Maquinas.CALDEIRA.get());
        a.setBlock(2, 1, 1, Blocks.STONE);
        rede(a, 1, 1, 1).adicionar(60); // volume 4: pressão 15, acima do estouro (12)
        a.succeedWhen(() -> {
            a.assertBlockNotPresent(Maquinas.CALDEIRA.get(), new BlockPos(1, 1, 1));
            a.assertBlockPresent(Blocks.STONE, new BlockPos(2, 1, 1));
            ConfigServidor.EXPLOSAO_QUEBRA_BLOCOS.set(antes);
        });
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 40)
    public static void conversorTransformaVaporEmFE(GameTestHelper a) {
        a.setBlock(1, 1, 1, Maquinas.CONVERSOR.get());
        rede(a, 1, 1, 1).adicionar(10);
        ConversorBE be = a.getBlockEntity(new BlockPos(1, 1, 1));
        a.succeedWhen(() -> a.assertTrue(be.energia().getEnergyStored() > 0, "sem FE"));
    }
}
