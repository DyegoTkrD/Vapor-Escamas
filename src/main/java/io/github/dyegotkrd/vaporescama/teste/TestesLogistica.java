package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.logistica.ExtratorBlock;
import io.github.dyegotkrd.vaporescama.logistica.MenuFiltro;
import io.github.dyegotkrd.vaporescama.logistica.TuboFiltroBE;
import io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina;
import io.github.dyegotkrd.vaporescama.maquina.MaquinaProcessoBE;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.GerenciadorRedes;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.List;

/**
 * Tubos de item, filtro e extrator (PLAN-0027). Todo teste de transporte confere que a soma dos itens não muda: nenhum
 * item some nem duplica entre tirar e pôr.
 */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesLogistica {
    private TestesLogistica() {}

    private static final int Y = 1;

    private static RedeVapor rede(GameTestHelper a, BlockPos p) {
        return GerenciadorRedes.de(a.getLevel()).rede(a.absolutePos(p));
    }

    private static void fixar(RedeVapor r, double pressao) {
        double falta = pressao * r.volume() - r.vapor();
        if (falta > 0) {
            r.adicionar(falta);
        } else {
            r.retirar(-falta);
        }
    }

    /** Pressão da rede do extrator fixada a cada tick (o extrator sozinho é a rede). */
    private static void pressao(GameTestHelper a, BlockPos extrator, double pressao) {
        fixar(rede(a, extrator), pressao);
        a.onEachTick(() -> {
            RedeVapor r = rede(a, extrator);
            if (r != null) {
                fixar(r, pressao);
            }
        });
    }

    private static DadosMaquinas.Extrator dados() {
        return DadosMaquinas.de("extrator", DadosMaquinas.Extrator.class).orElseThrow();
    }

    private static void extrator(GameTestHelper a, BlockPos pos, Direction frente) {
        a.setBlock(pos, Maquinas.EXTRATOR.get().defaultBlockState().setValue(ExtratorBlock.FRENTE, frente));
    }

    private static IItemHandler itens(GameTestHelper a, BlockPos p) {
        IItemHandler h = a.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, a.absolutePos(p), null);
        a.assertTrue(h != null, "sem inventário em " + p);
        return h;
    }

    private static void por(GameTestHelper a, BlockPos p, ItemStack... pilhas) {
        IItemHandlerModifiable h = (IItemHandlerModifiable) itens(a, p);
        for (int i = 0; i < pilhas.length; i++) {
            h.setStackInSlot(i, pilhas[i]);
        }
    }

    /** Quantos {@code item} há nos inventários dados. */
    private static int conta(GameTestHelper a, Item item, BlockPos... onde) {
        int n = 0;
        for (BlockPos p : onde) {
            IItemHandler h = itens(a, p);
            for (int i = 0; i < h.getSlots(); i++) {
                if (h.getStackInSlot(i).is(item)) {
                    n += h.getStackInSlot(i).getCount();
                }
            }
        }
        return n;
    }

    /** A soma de {@code item} nesses inventários não muda em nenhum tick do teste. */
    private static void somaFixa(GameTestHelper a, Item item, int total, BlockPos... onde) {
        a.onEachTick(() -> a.assertValueEqual(conta(a, item, onde), total, "soma de " + item));
    }

    /**
     * Linha em z: origem em x=0, extrator em x=1 olhando para ela, {@code tubos} tubos de item a partir de x=2 e o
     * destino logo depois. Devolve a posição do extrator.
     */
    private static BlockPos linha(GameTestHelper a, int z, Block origem, int tubos, Block destino) {
        a.setBlock(new BlockPos(0, Y, z), origem);
        BlockPos ext = new BlockPos(1, Y, z);
        extrator(a, ext, Direction.WEST);
        for (int x = 2; x < 2 + tubos; x++) {
            a.setBlock(new BlockPos(x, Y, z), Maquinas.TUBO_ITEM.get());
        }
        a.setBlock(new BlockPos(2 + tubos, Y, z), destino);
        return ext;
    }

    @GameTest(template = "piso_3x3")
    public static void tuboLigaEmInventarioENaoNoTuboDeVapor(GameTestHelper a) {
        BlockPos tubo = new BlockPos(1, Y, 1);
        a.setBlock(tubo, Maquinas.TUBO_ITEM.get());
        a.setBlock(0, Y, 1, Blocks.BARREL);
        a.setBlock(2, Y, 1, Maquinas.TRITURADOR.get());
        a.setBlock(1, Y, 0, Maquinas.TUBO.get());
        a.setBlock(1, Y, 2, Maquinas.TUBO_FILTRO.get());
        a.assertBlockProperty(tubo, PipeBlock.WEST, true);
        a.assertBlockProperty(tubo, PipeBlock.EAST, true);
        a.assertBlockProperty(tubo, PipeBlock.SOUTH, true);
        a.assertBlockProperty(tubo, PipeBlock.NORTH, false);
        a.assertBlockProperty(tubo, PipeBlock.UP, false);
        a.succeed();
    }

    /** 64 pedras do baú ao barril por 3 tubos, na faixa; a soma nunca muda. */
    @GameTest(template = "piso_9x9", timeoutTicks = 200)
    public static void bauABau(GameTestHelper a) {
        BlockPos ext = linha(a, 4, Blocks.CHEST, 3, Blocks.BARREL);
        BlockPos origem = new BlockPos(0, Y, 4), destino = new BlockPos(5, Y, 4);
        por(a, origem, new ItemStack(Items.STONE, 64));
        pressao(a, ext, 20);
        somaFixa(a, Items.STONE, 64, origem, destino);
        a.succeedWhen(() -> {
            a.assertValueEqual(conta(a, Items.STONE, destino), 64, "pedras no barril");
            a.assertBlockProperty(ext, EstadoMaquina.PROPRIEDADE, EstadoMaquina.FUNCIONANDO);
        });
    }

    @GameTest(template = "piso_9x9", timeoutTicks = 60)
    public static void semVaporNadaAnda(GameTestHelper a) {
        BlockPos ext = linha(a, 4, Blocks.BARREL, 2, Blocks.BARREL);
        por(a, new BlockPos(0, Y, 4), new ItemStack(Items.STONE, 64));
        pressao(a, ext, 9);
        a.runAfterDelay(40, () -> {
            a.assertValueEqual(conta(a, Items.STONE, new BlockPos(4, Y, 4)), 0, "pedras no destino a 9");
            a.assertBlockProperty(ext, EstadoMaquina.PROPRIEDADE, EstadoMaquina.PARADA);
            a.succeed();
        });
    }

    /** Na máxima da faixa (24) o extrator entrega o dobro do que na mínima (16), no mesmo tempo. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void maisPressaoMaisRapido(GameTestHelper a) {
        a.assertValueEqual(dados().fatorMaximo(), 2.0, "fator_maximo do JSON (o teste conta o dobro)");
        BlockPos baixa = linha(a, 2, Blocks.CHEST, 2, Blocks.CHEST), alta = linha(a, 6, Blocks.CHEST, 2, Blocks.CHEST);
        ItemStack[] muitas = {new ItemStack(Items.STONE, 64), new ItemStack(Items.STONE, 64), new ItemStack(Items.STONE, 64),
                new ItemStack(Items.STONE, 64)};
        por(a, new BlockPos(0, Y, 2), muitas[0].copy(), muitas[1].copy(), muitas[2].copy(), muitas[3].copy());
        por(a, new BlockPos(0, Y, 6), muitas[0].copy(), muitas[1].copy(), muitas[2].copy(), muitas[3].copy());
        pressao(a, baixa, 16);
        pressao(a, alta, 24);
        a.runAfterDelay(80, () -> {
            int b = conta(a, Items.STONE, new BlockPos(4, Y, 2)), m = conta(a, Items.STONE, new BlockPos(4, Y, 6));
            a.assertTrue(b > 0, "a 16 não entregou nada");
            a.assertTrue(m >= 2 * b - dados().itensPorVez() && m <= 2 * b + dados().itensPorVez(),
                    "a 24 entregou " + m + ", a 16 entregou " + b + ": esperado o dobro");
            a.succeed();
        });
    }

    /** Destino cheio: o vapor da rede não cai. Ao lado, a mesma linha com destino vazio gasta `consumo` por entrega. */
    @GameTest(template = "piso_9x9", timeoutTicks = 200)
    public static void gastaSoQuandoEntrega(GameTestHelper a) {
        BlockPos cheia = linha(a, 2, Blocks.BARREL, 2, Blocks.BARREL), vazia = linha(a, 6, Blocks.BARREL, 2, Blocks.BARREL);
        ItemStack[] terra = new ItemStack[27];
        for (int i = 0; i < terra.length; i++) {
            terra[i] = new ItemStack(Items.DIRT, 64);
        }
        por(a, new BlockPos(4, Y, 2), terra);
        por(a, new BlockPos(0, Y, 2), new ItemStack(Items.STONE, 64));
        por(a, new BlockPos(0, Y, 6), new ItemStack(Items.STONE, 64));
        RedeVapor r1 = rede(a, cheia), r2 = rede(a, vazia);
        fixar(r1, 20);
        fixar(r2, 20);
        double antes = r1.vapor(), antes2 = r2.vapor();
        int entregas = 64 / dados().itensPorVez();
        a.succeedWhen(() -> {
            a.assertValueEqual(conta(a, Items.STONE, new BlockPos(4, Y, 6)), 64, "pedras no destino vazio");
            a.assertTrue(Math.abs(rede(a, cheia).vapor() - antes) < 1e-9, "o extrator sem entrega gastou: " + (antes - rede(a, cheia).vapor()));
            a.assertTrue(Math.abs(antes2 - rede(a, vazia).vapor() - entregas * dados().consumo()) < 1e-9,
                    "gasto com " + entregas + " entregas: " + (antes2 - rede(a, vazia).vapor()));
            a.assertValueEqual(conta(a, Items.STONE, new BlockPos(0, Y, 2)), 64, "a origem do destino cheio perdeu pedra");
        });
    }

    /**
     * O primeiro barril (a 1 tubo) tem lugar para 4 pedras; o resto vai para o do fim da linha. Nada sobra nem falta.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 200)
    public static void destinoCheioPassaAVez(GameTestHelper a) {
        BlockPos ext = linha(a, 4, Blocks.BARREL, 3, Blocks.BARREL);
        BlockPos origem = new BlockPos(0, Y, 4), perto = new BlockPos(2, Y, 5), fim = new BlockPos(5, Y, 4);
        a.setBlock(perto, Blocks.BARREL);
        ItemStack[] quase = new ItemStack[27];
        for (int i = 0; i < 26; i++) {
            quase[i] = new ItemStack(Items.DIRT, 64);
        }
        quase[26] = new ItemStack(Items.STONE, 60);
        por(a, perto, quase);
        por(a, origem, new ItemStack(Items.STONE, 20));
        pressao(a, ext, 20);
        somaFixa(a, Items.STONE, 80, origem, perto, fim);
        a.succeedWhen(() -> {
            a.assertValueEqual(conta(a, Items.STONE, perto), 64, "pedras no barril de perto");
            a.assertValueEqual(conta(a, Items.STONE, fim), 16, "pedras no barril do fim");
            a.assertValueEqual(conta(a, Items.DIRT, perto), 26 * 64, "terra no barril de perto");
        });
    }

    /**
     * Ramo com filtro: linha em z=4 com barril sem filtro no fim; no tubo x=3 sai um ramo para z=3 (filtro) e z=2 (barril).
     * Devolve o filtro.
     */
    private static TuboFiltroBE ramo(GameTestHelper a, boolean comFim) {
        BlockPos ext = linha(a, 4, Blocks.BARREL, 3, comFim ? Blocks.BARREL : Blocks.AIR);
        a.setBlock(3, Y, 3, Maquinas.TUBO_FILTRO.get());
        a.setBlock(3, Y, 2, Blocks.BARREL);
        pressao(a, ext, 20);
        return a.getBlockEntity(new BlockPos(3, Y, 3));
    }

    private static final BlockPos ORIGEM = new BlockPos(0, Y, 4), FILTRADO = new BlockPos(3, Y, 2), FIM = new BlockPos(5, Y, 4);

    @GameTest(template = "piso_9x9", timeoutTicks = 200)
    public static void filtroPorItem(GameTestHelper a) {
        TuboFiltroBE f = ramo(a, true);
        f.fantasmas().setItem(0, new ItemStack(Items.RAW_IRON));
        por(a, ORIGEM, new ItemStack(Items.DIRT, 16), new ItemStack(Items.RAW_IRON, 16));
        somaFixa(a, Items.RAW_IRON, 16, ORIGEM, FILTRADO, FIM);
        somaFixa(a, Items.DIRT, 16, ORIGEM, FILTRADO, FIM);
        a.succeedWhen(() -> {
            a.assertValueEqual(conta(a, Items.RAW_IRON, FILTRADO), 16, "ferro no ramo do filtro");
            a.assertValueEqual(conta(a, Items.DIRT, FIM), 16, "terra no fim da linha");
        });
    }

    @GameTest(template = "piso_9x9", timeoutTicks = 200)
    public static void filtroPorTag(GameTestHelper a) {
        TuboFiltroBE f = ramo(a, true);
        f.fantasmas().setItem(0, new ItemStack(Items.RAW_IRON));
        f.alternarModo();
        f.definirTag(ResourceLocation.fromNamespaceAndPath("c", "raw_materials"));
        por(a, ORIGEM, new ItemStack(Items.RAW_IRON, 8), new ItemStack(Items.RAW_COPPER, 8), new ItemStack(Items.DIRT, 8));
        somaFixa(a, Items.RAW_COPPER, 8, ORIGEM, FILTRADO, FIM);
        a.succeedWhen(() -> {
            a.assertValueEqual(conta(a, Items.RAW_IRON, FILTRADO), 8, "ferro no ramo da tag");
            a.assertValueEqual(conta(a, Items.RAW_COPPER, FILTRADO), 8, "cobre no ramo da tag");
            a.assertValueEqual(conta(a, Items.DIRT, FIM), 8, "terra no fim da linha");
        });
    }

    /** Filtro sem nada marcado fecha o ramo: com só ele de destino, nada sai da origem. */
    @GameTest(template = "piso_9x9", timeoutTicks = 60)
    public static void filtroVazioNaoDeixaPassar(GameTestHelper a) {
        ramo(a, false);
        por(a, ORIGEM, new ItemStack(Items.RAW_IRON, 8));
        a.runAfterDelay(40, () -> {
            a.assertValueEqual(conta(a, Items.RAW_IRON, ORIGEM), 8, "ferro na origem");
            a.assertValueEqual(conta(a, Items.RAW_IRON, FILTRADO), 0, "ferro atrás do filtro vazio");
            a.succeed();
        });
    }

    /** Clique, shift-clique, troca pela barra e duplo clique: o jogador não perde nem ganha item; o encaixe marca 1. */
    @GameTest(template = "piso_3x3")
    public static void telaDoFiltroNaoComeItem(GameTestHelper a) {
        BlockPos pos = new BlockPos(1, Y, 1);
        a.setBlock(pos, Maquinas.TUBO_FILTRO.get());
        TuboFiltroBE f = a.getBlockEntity(pos);
        var jogador = a.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        jogador.getInventory().setItem(0, new ItemStack(Items.RAW_IRON, 10));
        var menu = new MenuFiltro(0, jogador.getInventory(), f);
        int barra = menu.slots.size() - 9; // o compartimento 0 da barra rápida
        java.util.function.IntSupplier ferro = () -> jogador.getInventory().countItem(Items.RAW_IRON) + (menu.getCarried().is(Items.RAW_IRON)
                ? menu.getCarried().getCount() : 0);
        menu.clicked(barra, 0, ClickType.PICKUP, jogador); // pega as 10 na mão
        a.assertValueEqual(menu.getCarried().getCount(), 10, "na mão");
        menu.clicked(0, 0, ClickType.PICKUP, jogador); // marca o encaixe 0
        menu.clicked(1, 1, ClickType.PICKUP, jogador); // botão direito no encaixe 1
        menu.clicked(2, 0, ClickType.QUICK_CRAFT, jogador);
        menu.clicked(barra, 0, ClickType.PICKUP, jogador); // devolve à barra
        menu.clicked(barra, 0, ClickType.QUICK_MOVE, jogador); // shift-clique da barra
        menu.clicked(3, 0, ClickType.SWAP, jogador); // tecla 1 sobre o encaixe 3
        menu.clicked(0, 0, ClickType.QUICK_MOVE, jogador); // shift-clique no encaixe
        menu.clicked(barra, 0, ClickType.PICKUP, jogador);
        menu.clicked(barra, 0, ClickType.PICKUP_ALL, jogador); // duplo clique junta o mesmo item
        a.assertValueEqual(ferro.getAsInt(), 10, "ferro do jogador");
        a.assertValueEqual(f.fantasmas().getItem(0).getCount(), 1, "encaixe 0");
        a.assertTrue(f.fantasmas().getItem(0).is(Items.RAW_IRON), "encaixe 0 marcado");
        a.assertValueEqual(f.fantasmas().getItem(1).getCount(), 1, "encaixe 1");
        a.assertTrue(f.fantasmas().getItem(3).isEmpty(), "a troca pela barra marcou o encaixe 3");
        menu.setCarried(ItemStack.EMPTY);
        menu.clicked(1, 0, ClickType.PICKUP, jogador); // mão vazia desmarca
        a.assertTrue(f.fantasmas().getItem(1).isEmpty(), "mão vazia não desmarcou");
        a.assertFalse(f.passa(new ItemStack(Items.RAW_COPPER)), "cobre passou no modo item");
        a.assertTrue(menu.clickMenuButton(jogador, MenuFiltro.MODO), "botão do modo");
        a.assertTrue(f.modoTag(), "não foi para o modo tag");
        menu.clickMenuButton(jogador, MenuFiltro.PROXIMA_TAG);
        a.assertValueEqual(f.tag(), TuboFiltroBE.tags(new ItemStack(Items.RAW_IRON)).get(0), "primeira tag do ferro bruto");
        menu.clickMenuButton(jogador, MenuFiltro.PROXIMA_TAG);
        a.assertValueEqual(f.tag(), TuboFiltroBE.tags(new ItemStack(Items.RAW_IRON)).get(1), "segunda tag do ferro bruto");
        a.succeed();
    }

    /** Revisão: trocar o encaixe 0 no modo tag faz a tela mostrar "Sem tag"; o filtro tem de fechar junto, não seguir a tag antiga. */
    @GameTest(template = "piso_3x3")
    public static void filtroPorTagSegueOPrimeiroEncaixe(GameTestHelper a) {
        BlockPos pos = new BlockPos(1, Y, 1);
        a.setBlock(pos, Maquinas.TUBO_FILTRO.get());
        TuboFiltroBE f = a.getBlockEntity(pos);
        var jogador = a.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var menu = new MenuFiltro(0, jogador.getInventory(), f);
        menu.setCarried(new ItemStack(Items.RAW_IRON));
        menu.clicked(0, 0, ClickType.PICKUP, jogador);
        menu.clickMenuButton(jogador, MenuFiltro.MODO);
        f.definirTag(ResourceLocation.fromNamespaceAndPath("c", "raw_materials"));
        a.assertTrue(f.passa(new ItemStack(Items.RAW_COPPER)), "cobre bruto não passou na tag do ferro bruto");
        menu.setCarried(new ItemStack(Items.DIRT));
        menu.clicked(0, 0, ClickType.PICKUP, jogador); // troca o encaixe 0 por terra
        a.assertTrue(menu.tag() == null, "a tela devia mostrar Sem tag");
        a.assertFalse(f.passa(new ItemStack(Items.RAW_IRON)), "a tela mostra Sem tag e o filtro segue deixando passar ferro bruto");
        a.succeed();
    }

    @GameTest(template = "piso_3x3")
    public static void filtroSalvaECarrega(GameTestHelper a) {
        BlockPos pos = new BlockPos(1, Y, 1);
        a.setBlock(pos, Maquinas.TUBO_FILTRO.get());
        TuboFiltroBE f = a.getBlockEntity(pos);
        f.fantasmas().setItem(4, new ItemStack(Items.RAW_GOLD));
        f.alternarModo();
        f.definirTag(ResourceLocation.fromNamespaceAndPath("c", "raw_materials"));
        var registros = a.getLevel().registryAccess();
        var tag = f.saveWithFullMetadata(registros);
        var lido = (TuboFiltroBE) net.minecraft.world.level.block.entity.BlockEntity.loadStatic(f.getBlockPos(), f.getBlockState(), tag, registros);
        a.assertTrue(lido != null && lido.fantasmas().getItem(4).is(Items.RAW_GOLD), "o item marcado não voltou");
        a.assertTrue(lido.modoTag(), "o modo não voltou");
        a.assertValueEqual(lido.tag(), f.tag(), "tag");
        a.succeed();
    }

    /**
     * Revisão: origem num baú duplo e um tubo que encosta na outra metade, mais perto que o barril do fim. As duas metades
     * são o mesmo inventário: entregar nela não move nada e não pode prender a linha.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 200)
    public static void bauDuploNaoEDestinoDeSiMesmo(GameTestHelper a) {
        BlockPos ext = linha(a, 4, Blocks.CHEST, 4, Blocks.BARREL);
        var bau = Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, Direction.WEST);
        a.setBlock(0, Y, 4, bau.setValue(net.minecraft.world.level.block.ChestBlock.TYPE, net.minecraft.world.level.block.state.properties.ChestType.LEFT));
        a.setBlock(0, Y, 3, bau.setValue(net.minecraft.world.level.block.ChestBlock.TYPE, net.minecraft.world.level.block.state.properties.ChestType.RIGHT));
        a.setBlock(2, Y, 3, Maquinas.TUBO_ITEM.get());
        a.setBlock(1, Y, 3, Maquinas.TUBO_ITEM.get()); // a 3 tubos, encosta na outra metade; o barril está a 4
        BlockPos origem = new BlockPos(0, Y, 4), destino = new BlockPos(6, Y, 4);
        a.assertValueEqual(itens(a, origem).getSlots(), 54, "o baú não ficou duplo");
        por(a, origem, new ItemStack(Items.STONE, 32));
        pressao(a, ext, 20);
        somaFixa(a, Items.STONE, 32, origem, destino);
        a.succeedWhen(() -> a.assertValueEqual(conta(a, Items.STONE, destino), 32, "pedras no barril"));
    }

    /** Linha só com o triturador: a terra fica na origem e não trava; o ferro bruto entra. */
    @GameTest(template = "piso_9x9", timeoutTicks = 200)
    public static void trituradorRecusaTerra(GameTestHelper a) {
        BlockPos ext = linha(a, 4, Blocks.BARREL, 2, Maquinas.TRITURADOR.get());
        BlockPos tri = new BlockPos(4, Y, 4);
        por(a, ORIGEM, new ItemStack(Items.DIRT, 8), new ItemStack(Items.RAW_IRON, 4));
        pressao(a, ext, 20);
        somaFixa(a, Items.RAW_IRON, 4, ORIGEM, tri);
        a.succeedWhen(() -> {
            a.assertValueEqual(conta(a, Items.RAW_IRON, tri), 4, "ferro no triturador");
            a.assertValueEqual(conta(a, Items.DIRT, ORIGEM), 8, "terra na origem");
        });
    }

    /** Extrator virado para o triturador médio: sai o pó da saída; o minério da entrada fica. */
    @GameTest(template = "piso_9x9", timeoutTicks = 200)
    public static void extratorTiraASaidaDoTrituradorMedio(GameTestHelper a) {
        tiraASaida(a, Maquinas.TRITURADOR_MEDIO.get(), new ItemStack(Items.RAW_IRON, 3), new ItemStack(Items.GRAVEL, 4));
    }

    @GameTest(template = "piso_9x9", timeoutTicks = 200)
    public static void extratorTiraASaidaDaFornalhaMedia(GameTestHelper a) {
        tiraASaida(a, Maquinas.FORNALHA_MEDIA.get(), new ItemStack(Items.RAW_IRON, 3), new ItemStack(Items.IRON_INGOT, 4));
    }

    /**
     * Máquina média como origem: o extrator encostado entra na rede dela (mesma faixa). A saída vai para o barril; a
     * entrada nunca sai pelo extrator (a máquina pode processá-la, mas leva mais que a primeira entrega).
     */
    private static void tiraASaida(GameTestHelper a, Block maquina, ItemStack entrada, ItemStack saida) {
        BlockPos ext = linha(a, 4, maquina, 2, Blocks.BARREL);
        BlockPos m = new BlockPos(0, Y, 4), barril = new BlockPos(4, Y, 4);
        MaquinaProcessoBE<?> be = a.getBlockEntity(m);
        ((IItemHandlerModifiable) be.itensDaTela()).setStackInSlot(MaquinaProcessoBE.SAIDA, saida.copy());
        ((IItemHandlerModifiable) be.itensDaTela()).setStackInSlot(MaquinaProcessoBE.ENTRADA, entrada.copy());
        pressao(a, ext, 20);
        a.succeedWhen(() -> {
            a.assertValueEqual(conta(a, saida.getItem(), barril), saida.getCount(), "saída no barril");
            a.assertValueEqual(conta(a, entrada.getItem(), barril), 0, "a entrada saiu pelo extrator");
        });
    }

    /** Matriz de máquinas: o extrator entrega na entrada de cada uma pelo tubo (sem código por máquina). */
    private static void entregaNaEntrada(GameTestHelper a, Block maquina, ItemStack item, int entrada) {
        BlockPos ext = linha(a, 4, Blocks.BARREL, 1, maquina);
        BlockPos m = new BlockPos(3, Y, 4);
        por(a, ORIGEM, item.copy());
        pressao(a, ext, 20);
        somaFixa(a, item.getItem(), item.getCount(), ORIGEM, m);
        a.succeedWhen(() -> a.assertValueEqual(itens(a, m).getStackInSlot(entrada).getCount(), item.getCount(), "na entrada"));
    }

    @GameTest(template = "piso_9x9", timeoutTicks = 100)
    public static void extratorAbasteceOTriturador(GameTestHelper a) {
        entregaNaEntrada(a, Maquinas.TRITURADOR.get(), new ItemStack(Items.RAW_IRON, 5), MaquinaProcessoBE.ENTRADA);
    }

    @GameTest(template = "piso_9x9", timeoutTicks = 100)
    public static void extratorAbasteceAFornalha(GameTestHelper a) {
        entregaNaEntrada(a, Maquinas.FORNALHA.get(), new ItemStack(Items.RAW_IRON, 5), MaquinaProcessoBE.ENTRADA);
    }

    @GameTest(template = "piso_9x9", timeoutTicks = 100)
    public static void extratorAbasteceABancada(GameTestHelper a) {
        entregaNaEntrada(a, Maquinas.BANCADA.get(), new ItemStack(VaporEscama.CARCACA_DE_CALDRAX.get(), 1), MaquinaProcessoBE.ENTRADA);
    }

    @GameTest(template = "piso_9x9", timeoutTicks = 100)
    public static void extratorAbasteceAMontadora(GameTestHelper a) {
        entregaNaEntrada(a, Maquinas.MONTADORA.get(), new ItemStack(VaporEscama.CHIFRE_INCANDESCENTE.get(), 1), 0);
    }

    @GameTest(template = "piso_9x9", timeoutTicks = 100)
    public static void extratorAbasteceABancadaDeAjuste(GameTestHelper a) {
        entregaNaEntrada(a, Maquinas.AJUSTE.get(), TestesMontagem.laminaMontada(), io.github.dyegotkrd.vaporescama.ajuste.BancadaAjusteBE.EQUIPAMENTO);
    }

    /** A caldeira queima um ao receber: o que entrou é o que está no compartimento mais o que acendeu. */
    @GameTest(template = "piso_9x9", timeoutTicks = 100)
    public static void extratorAbasteceACaldeira(GameTestHelper a) {
        BlockPos ext = linha(a, 4, Blocks.BARREL, 1, Maquinas.CALDEIRA.get());
        por(a, ORIGEM, new ItemStack(Items.COAL, 3));
        pressao(a, ext, 20);
        a.succeedWhen(() -> {
            a.assertValueEqual(conta(a, Items.COAL, ORIGEM), 0, "carvão na origem");
            a.assertValueEqual(conta(a, Items.COAL, new BlockPos(3, Y, 4)), 2, "carvão na caldeira (um aceso)");
        });
    }

    /** Inventário do jogo base sem código por bloco: a fornalha recebe por cima o minério na entrada. */
    @GameTest(template = "piso_9x9", timeoutTicks = 100)
    public static void extratorAbasteceAFornalhaDoJogoPorCima(GameTestHelper a) {
        // O tubo sobe e chega à fornalha por cima (a face de cima é a da entrada; a do lado, a do combustível).
        BlockPos ext = linha(a, 4, Blocks.CHEST, 1, Blocks.AIR);
        a.setBlock(2, Y + 1, 4, Maquinas.TUBO_ITEM.get());
        a.setBlock(3, Y + 1, 4, Maquinas.TUBO_ITEM.get());
        BlockPos fornalha = new BlockPos(3, Y, 4);
        a.setBlock(fornalha, Blocks.FURNACE);
        por(a, ORIGEM, new ItemStack(Items.RAW_IRON, 5));
        pressao(a, ext, 20);
        somaFixa(a, Items.RAW_IRON, 5, ORIGEM, fornalha);
        a.succeedWhen(() -> {
            var f = (net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity) a.getBlockEntity(fornalha);
            a.assertValueEqual(f.getItem(0).getCount(), 5, "minério na entrada da fornalha");
        });
    }

    /** Caldeira só recebe: o funil de baixo não tira o carvão; o de cima segue abastecendo. */
    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void funilNaoTiraCarvaoDaCaldeira(GameTestHelper a) {
        BlockPos caldeira = new BlockPos(1, 2, 1), baixo = new BlockPos(1, 1, 1), cima = new BlockPos(1, 3, 1);
        a.setBlock(baixo, Blocks.HOPPER);
        a.setBlock(caldeira, Maquinas.CALDEIRA.get());
        a.setBlock(cima, Blocks.HOPPER);
        por(a, caldeira, new ItemStack(Items.COAL, 8));
        por(a, cima, new ItemStack(Items.COAL, 3));
        a.runAfterDelay(40, () -> {
            a.assertValueEqual(conta(a, Items.COAL, baixo), 0, "o funil de baixo tirou carvão");
            a.assertTrue(conta(a, Items.COAL, cima) < 3, "o funil de cima não abasteceu");
            a.assertValueEqual(conta(a, Items.COAL, baixo, caldeira, cima), 10, "carvão (um aceso)");
            a.succeed();
        });
    }

    /** Extrator virado para a caldeira média (na mesma rede, a 20): não tira o combustível. */
    @GameTest(template = "piso_9x9", timeoutTicks = 60)
    public static void extratorNaoTiraCarvaoDaCaldeira(GameTestHelper a) {
        BlockPos ext = linha(a, 4, Maquinas.CALDEIRA_MEDIA.get(), 2, Blocks.BARREL);
        por(a, ORIGEM, new ItemStack(Items.COAL, 8));
        pressao(a, ext, 20);
        a.runAfterDelay(40, () -> {
            a.assertValueEqual(conta(a, Items.COAL, new BlockPos(4, Y, 4)), 0, "carvão no barril");
            a.succeed();
        });
    }

    /** Tubo do meio quebrado: a linha para em até `recalculo` ticks e nenhum item some; recolocado, volta. */
    @GameTest(template = "piso_9x9", timeoutTicks = 400)
    public static void tuboQuebradoParaENaoSomeItem(GameTestHelper a) {
        BlockPos ext = linha(a, 4, Blocks.CHEST, 3, Blocks.BARREL);
        BlockPos meio = new BlockPos(3, Y, 4), fim = new BlockPos(5, Y, 4);
        ItemStack[] pedras = {new ItemStack(Items.STONE, 64), new ItemStack(Items.STONE, 64), new ItemStack(Items.STONE, 64)};
        por(a, ORIGEM, pedras);
        pressao(a, ext, 20);
        somaFixa(a, Items.STONE, 192, ORIGEM, fim);
        int r = dados().recalculo();
        int[] parou = new int[1];
        a.startSequence()
                .thenWaitUntil(() -> a.assertTrue(conta(a, Items.STONE, fim) > 0, "nada chegou"))
                .thenExecute(() -> a.setBlock(meio, Blocks.AIR))
                .thenIdle(r + 1)
                .thenExecute(() -> parou[0] = conta(a, Items.STONE, fim))
                .thenIdle(40)
                .thenExecute(() -> a.assertValueEqual(conta(a, Items.STONE, fim), parou[0], "entregou com o tubo quebrado"))
                .thenExecute(() -> a.setBlock(meio, Maquinas.TUBO_ITEM.get()))
                .thenWaitUntil(() -> a.assertTrue(conta(a, Items.STONE, fim) > parou[0], "não voltou com o tubo recolocado"))
                .thenSucceed();
    }

    @GameTest(template = "piso_9x9", timeoutTicks = 60)
    public static void estouroQuebraECaiComoItem(GameTestHelper a) {
        BlockPos ext = linha(a, 4, Blocks.BARREL, 1, Blocks.BARREL);
        fixar(rede(a, ext), 30);
        a.succeedWhen(() -> {
            a.assertBlockNotPresent(Maquinas.EXTRATOR.get(), ext);
            a.assertItemEntityPresent(Maquinas.EXTRATOR.get().asItem(), ext, 2);
        });
    }

    /** Extrator do Engenheiro (pressao_extra) aguenta 31; o sem dono estoura a 30. */
    @GameTest(template = "piso_9x9", timeoutTicks = 60)
    public static void extratorDoEngenheiroAguenta31(GameTestHelper a) {
        var eng = TestesRpg.comClasse(a, 0.5, 8.5, "engenheiro");
        a.assertTrue(io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.perk(eng, "pressao_extra") >= 1.5, "o Engenheiro sem pressao_extra");
        BlockPos doEng = new BlockPos(2, Y, 4), semDono = new BlockPos(6, Y, 4);
        extrator(a, doEng, Direction.WEST);
        extrator(a, semDono, Direction.WEST);
        ((io.github.dyegotkrd.vaporescama.maquina.ComDono) a.getBlockEntity(doEng)).definirDono(eng);
        for (BlockPos p : List.of(doEng, semDono)) {
            fixar(rede(a, p), 31);
        }
        a.startSequence()
                .thenWaitUntil(() -> a.assertBlockNotPresent(Maquinas.EXTRATOR.get(), semDono))
                .thenIdle(10)
                .thenExecute(() -> a.assertBlockPresent(Maquinas.EXTRATOR.get(), doEng))
                .thenSucceed();
    }

    private static final String LOTE_DADOS = "vaporescama_dados_extrator";

    @AfterBatch(batch = LOTE_DADOS)
    public static void restaurarDados(ServerLevel nivel) {
        DadosMaquinas.carregar(TestesVapor.arquivosDoMod(nivel));
    }

    /** /reload com 1 item por vez: o extrator já posto passa a levar 1 por entrega (número só no JSON). */
    @GameTest(template = "piso_9x9", timeoutTicks = 100, batch = LOTE_DADOS)
    public static void reloadMudaItensPorVez(GameTestHelper a) {
        var arquivos = TestesVapor.arquivosDoMod(a.getLevel());
        var id = ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "extrator");
        var json = arquivos.get(id).getAsJsonObject().deepCopy();
        json.addProperty("itens_por_vez", 1);
        arquivos.put(id, json);
        DadosMaquinas.carregar(arquivos);
        a.assertValueEqual(dados().itensPorVez(), 1, "o dado novo não carregou");
        BlockPos ext = linha(a, 4, Blocks.BARREL, 2, Blocks.BARREL);
        por(a, ORIGEM, new ItemStack(Items.STONE, 64));
        pressao(a, ext, 24);
        a.runAfterDelay(41, () -> {
            int n = conta(a, Items.STONE, new BlockPos(4, Y, 4));
            a.assertTrue(n >= 1 && n <= 11, "com 1 por vez em 40 ticks a 24 entregou " + n);
            a.succeed();
        });
    }
}
