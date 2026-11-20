package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.fluido.BombaBlock;
import io.github.dyegotkrd.vaporescama.fluido.TanqueFluidoBE;
import io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina;
import io.github.dyegotkrd.vaporescama.maquina.LavadoraBE;
import io.github.dyegotkrd.vaporescama.maquina.MaquinaProcessoBE;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.ReceitaLavadora;
import io.github.dyegotkrd.vaporescama.mundo.Minerios;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.List;

/** Fluido, bomba e lavadora (PLAN-0026). */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesFluido {
    private TestesFluido() {}

    private static final IFluidHandler.FluidAction FAZ = IFluidHandler.FluidAction.EXECUTE;

    private static RedeVapor rede(GameTestHelper a, BlockPos p) {
        return GerenciadorRedes.de(a.getLevel()).rede(a.absolutePos(p));
    }

    /** Repõe o vapor da rede em {@code pos} até a pressão dada, a cada tick. */
    private static void segurarPressao(GameTestHelper a, BlockPos pos, double pressao) {
        a.onEachTick(() -> {
            RedeVapor r = rede(a, pos);
            if (r != null) {
                r.adicionar(pressao * r.volume() - r.vapor());
            }
        });
    }

    private static IFluidHandler fluido(GameTestHelper a, BlockPos pos) {
        IFluidHandler h = a.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, a.absolutePos(pos), null);
        a.assertTrue(h != null, "sem capacidade de fluido em " + pos);
        return h;
    }

    private static int mb(GameTestHelper a, BlockPos pos) {
        return fluido(a, pos).getFluidInTank(0).getAmount();
    }

    private static FluidStack agua(int mb) {
        return new FluidStack(Fluids.WATER, mb);
    }

    private static void bomba(GameTestHelper a, BlockPos pos, Direction frente) {
        a.setBlock(pos, Maquinas.BOMBA.get().defaultBlockState().setValue(BombaBlock.FRENTE, frente));
    }

    private static int passagem() {
        var d = DadosMaquinas.de("bomba", DadosMaquinas.Bomba.class).orElseThrow();
        return d.vazao() * d.intervalo();
    }

    private static ItemInteractionResult clicar(GameTestHelper a, net.minecraft.world.entity.player.Player jogador, BlockPos pos) {
        BlockPos abs = a.absolutePos(pos);
        var alvo = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
        return a.getLevel().getBlockState(abs).useItemOn(jogador.getMainHandItem(), a.getLevel(), jogador, InteractionHand.MAIN_HAND, alvo);
    }

    // ---- Fase 1: tanque de fluido ----

    private static final BlockPos MEIO = new BlockPos(1, 1, 1);

    /** O balde de água enche o tanque (1.000 mB) e o balde vazio tira de volta. */
    @GameTest(template = "piso_3x3")
    public static void tanqueGuardaAguaDoBalde(GameTestHelper a) {
        a.setBlock(MEIO, Maquinas.TANQUE_FLUIDO.get());
        var jogador = a.makeMockPlayer(GameType.SURVIVAL);
        jogador.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        a.assertTrue(clicar(a, jogador, MEIO).consumesAction(), "o clique com balde de água não agiu");
        a.assertValueEqual(mb(a, MEIO), 1000, "mB depois do balde");
        a.assertTrue(jogador.getMainHandItem().is(Items.BUCKET), "o balde não esvaziou: " + jogador.getMainHandItem());
        clicar(a, jogador, MEIO);
        a.assertValueEqual(mb(a, MEIO), 0, "mB depois do balde vazio");
        a.assertTrue(jogador.getMainHandItem().is(Items.WATER_BUCKET), "o balde vazio não encheu: " + jogador.getMainHandItem());
        a.succeed();
    }

    /** Enche até a {@code capacidade} do JSON e para; o que sobra não entra. */
    @GameTest(template = "piso_3x3")
    public static void tanqueNaoPassaDaCapacidade(GameTestHelper a) {
        a.setBlock(MEIO, Maquinas.TANQUE_FLUIDO.get());
        int capacidade = DadosMaquinas.de("tanque_fluido", DadosMaquinas.TanqueFluido.class).orElseThrow().capacidade();
        var h = fluido(a, MEIO);
        a.assertValueEqual(h.getTankCapacity(0), capacidade, "capacidade exposta");
        a.assertValueEqual(h.fill(agua(capacidade + 4000), FAZ), capacidade, "mB que entraram");
        a.assertValueEqual(h.fill(agua(1), FAZ), 0, "mB que entraram no tanque cheio");
        a.assertValueEqual(mb(a, MEIO), capacidade, "mB no tanque");
        a.succeed();
    }

    /** O fluido sobrevive a salvar e carregar o bloco-entidade. */
    @GameTest(template = "piso_3x3")
    public static void tanqueSalvaECarrega(GameTestHelper a) {
        a.setBlock(MEIO, Maquinas.TANQUE_FLUIDO.get());
        TanqueFluidoBE be = a.getBlockEntity(MEIO);
        be.fluido().fill(agua(3000), FAZ);
        var registros = a.getLevel().registryAccess();
        var tag = be.saveWithoutMetadata(registros);
        be.loadWithComponents(new net.minecraft.nbt.CompoundTag(), registros);
        a.assertValueEqual(be.fluido().getFluidAmount(), 0, "carregar vazio devia zerar");
        be.loadWithComponents(tag, registros);
        a.assertValueEqual(be.fluido().getFluidAmount(), 3000, "mB depois de carregar");
        a.assertTrue(be.fluido().getFluid().is(Fluids.WATER), "fluido depois de carregar: " + be.fluido().getFluid());
        a.succeed();
    }

    /** Água dentro: lava não entra, nem pela capacidade nem pelo balde. */
    @GameTest(template = "piso_3x3")
    public static void tanqueRecusaSegundoFluido(GameTestHelper a) {
        a.setBlock(MEIO, Maquinas.TANQUE_FLUIDO.get());
        var h = fluido(a, MEIO);
        h.fill(agua(500), FAZ);
        a.assertValueEqual(h.fill(new FluidStack(Fluids.LAVA, 1000), FAZ), 0, "mB de lava que entraram");
        var jogador = a.makeMockPlayer(GameType.SURVIVAL);
        jogador.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LAVA_BUCKET));
        clicar(a, jogador, MEIO);
        a.assertTrue(jogador.getMainHandItem().is(Items.LAVA_BUCKET), "o balde de lava esvaziou");
        a.assertValueEqual(mb(a, MEIO), 500, "mB no tanque");
        a.assertTrue(h.getFluidInTank(0).is(Fluids.WATER), "o fluido mudou");
        a.succeed();
    }

    private static final String LOTE_DADOS_TANQUE = "vaporescama_dados_tanque_fluido";

    @AfterBatch(batch = LOTE_DADOS_TANQUE)
    public static void restaurarDadosTanque(ServerLevel nivel) {
        DadosMaquinas.carregar(TestesVapor.arquivosDoMod(nivel));
    }

    private static void carregarCom(GameTestHelper a, String maquina, String campo, int valor) {
        var arquivos = TestesVapor.arquivosDoMod(a.getLevel());
        var id = ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, maquina);
        var json = arquivos.get(id).getAsJsonObject().deepCopy();
        json.addProperty(campo, valor);
        arquivos.put(id, json);
        DadosMaquinas.carregar(arquivos);
    }

    /**
     * Nova carga com capacidade menor (como o /reload): o tanque já posto passa a dizer a nova, não enche mais e não
     * perde o que já tinha; de volta à do mod, enche de novo.
     */
    @GameTest(template = "piso_3x3", batch = LOTE_DADOS_TANQUE)
    public static void capacidadeNovaNoReload(GameTestHelper a) {
        a.setBlock(MEIO, Maquinas.TANQUE_FLUIDO.get());
        var h = fluido(a, MEIO);
        h.fill(agua(10000), FAZ);
        carregarCom(a, "tanque_fluido", "capacidade", 4000);
        a.assertValueEqual(h.getTankCapacity(0), 4000, "capacidade depois da carga");
        a.assertValueEqual(h.fill(agua(1000), FAZ), 0, "entrou acima da capacidade nova");
        a.assertValueEqual(mb(a, MEIO), 10000, "o tanque perdeu fluido na carga");
        DadosMaquinas.carregar(TestesVapor.arquivosDoMod(a.getLevel()));
        a.assertValueEqual(h.fill(agua(1000), FAZ), 1000, "não encheu de volta com a capacidade do mod");
        a.succeed();
    }

    // ---- Fase 2: tubo e bomba ----

    /** A fonte de água fica num buraco do piso, sem escorrer; a bomba em cima dela olha para cima. */
    private static void fonteDebaixo(GameTestHelper a, BlockPos bomba) {
        a.setBlock(bomba.below(), Blocks.WATER);
        bomba(a, bomba, Direction.UP);
    }

    /** Costas numa fonte de água, frente num tanque: o tanque enche de {@code vazao × intervalo} por passagem e a fonte fica. */
    @GameTest(template = "piso_3x3", timeoutTicks = 100)
    public static void bombaTiraAguaDaFonte(GameTestHelper a) {
        BlockPos bomba = MEIO, tanque = MEIO.above();
        fonteDebaixo(a, bomba);
        a.setBlock(tanque, Maquinas.TANQUE_FLUIDO.get());
        segurarPressao(a, bomba, 20);
        a.succeedWhen(() -> {
            a.assertTrue(mb(a, tanque) >= 2 * passagem(), "mB no tanque: " + mb(a, tanque));
            a.assertTrue(a.getLevel().getFluidState(a.absolutePos(bomba.below())).isSourceOfType(Fluids.WATER), "a fonte sumiu");
            a.assertBlockProperty(bomba, EstadoMaquina.PROPRIEDADE, EstadoMaquina.FUNCIONANDO);
        });
    }

    /** Tanque cheio atrás da bomba, três tubos, tanque vazio na ponta: a água anda pelo tubo e a soma não muda. */
    @GameTest(template = "piso_9x9", timeoutTicks = 100)
    public static void bombaEncheTanquePeloTubo(GameTestHelper a) {
        BlockPos origem = new BlockPos(1, 1, 4), bomba = new BlockPos(2, 1, 4), fim = new BlockPos(6, 1, 4);
        a.setBlock(origem, Maquinas.TANQUE_FLUIDO.get());
        bomba(a, bomba, Direction.EAST);
        for (int x = 3; x <= 5; x++) {
            a.setBlock(new BlockPos(x, 1, 4), Maquinas.TUBO_FLUIDO.get());
        }
        a.setBlock(fim, Maquinas.TANQUE_FLUIDO.get());
        fluido(a, origem).fill(agua(1000), FAZ);
        segurarPressao(a, bomba, 20);
        a.succeedWhen(() -> {
            a.assertTrue(mb(a, fim) >= 2 * passagem(), "mB na ponta: " + mb(a, fim));
            a.assertValueEqual(mb(a, origem) + mb(a, fim), 1000, "soma dos dois tanques");
        });
    }

    /** A 9 (abaixo da mínima 16): não move nada nem gasta vapor. */
    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void bombaParadaAbaixoDaFaixa(GameTestHelper a) {
        BlockPos bomba = MEIO, tanque = MEIO.above();
        fonteDebaixo(a, bomba);
        a.setBlock(tanque, Maquinas.TANQUE_FLUIDO.get());
        RedeVapor r = rede(a, bomba);
        r.adicionar(9 * r.volume());
        a.runAfterDelay(40, () -> {
            a.assertValueEqual(mb(a, tanque), 0, "mB a 9");
            a.assertValueEqual(rede(a, bomba).pressao(), 9.0, "pressão a 9");
            a.assertBlockProperty(bomba, EstadoMaquina.PROPRIEDADE, EstadoMaquina.PARADA);
            a.succeed();
        });
    }

    /** Dois tanques no mesmo tubo: cada passagem dá metade a cada um. */
    @GameTest(template = "piso_3x3", timeoutTicks = 100)
    public static void bombaRepartePorDoisTanques(GameTestHelper a) {
        BlockPos bomba = MEIO, tubo = MEIO.above();
        fonteDebaixo(a, bomba);
        a.setBlock(tubo, Maquinas.TUBO_FLUIDO.get());
        BlockPos t1 = new BlockPos(0, 2, 1), t2 = new BlockPos(2, 2, 1);
        a.setBlock(t1, Maquinas.TANQUE_FLUIDO.get());
        a.setBlock(t2, Maquinas.TANQUE_FLUIDO.get());
        segurarPressao(a, bomba, 20);
        a.startSequence()
                .thenWaitUntil(() -> a.assertTrue(mb(a, t1) + mb(a, t2) > 0, "nada chegou"))
                .thenExecute(() -> {
                    a.assertValueEqual(mb(a, t1) + mb(a, t2), passagem(), "soma da primeira passagem");
                    a.assertValueEqual(mb(a, t1), mb(a, t2), "partes dos dois tanques");
                })
                .thenSucceed();
    }

    private static final String LOTE_DADOS_BOMBA = "vaporescama_dados_bomba";

    @AfterBatch(batch = LOTE_DADOS_BOMBA)
    public static void restaurarDadosBomba(ServerLevel nivel) {
        DadosMaquinas.carregar(TestesVapor.arquivosDoMod(nivel));
    }

    /**
     * Com {@code alcance} 3 no dado (carga como o /reload): o tanque no 3º tubo enche, o do 4º fica vazio. Tanque
     * atrás da bomba como origem.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 100, batch = LOTE_DADOS_BOMBA)
    public static void bombaRespeitaOAlcance(GameTestHelper a) {
        carregarCom(a, "bomba", "alcance", 3);
        BlockPos origem = new BlockPos(1, 1, 4), bomba = new BlockPos(2, 1, 4);
        a.setBlock(origem, Maquinas.TANQUE_FLUIDO.get());
        bomba(a, bomba, Direction.EAST);
        for (int x = 3; x <= 6; x++) {
            a.setBlock(new BlockPos(x, 1, 4), Maquinas.TUBO_FLUIDO.get());
        }
        BlockPos noTerceiro = new BlockPos(5, 1, 5), noQuarto = new BlockPos(6, 1, 5);
        a.setBlock(noTerceiro, Maquinas.TANQUE_FLUIDO.get());
        a.setBlock(noQuarto, Maquinas.TANQUE_FLUIDO.get());
        fluido(a, origem).fill(agua(4000), FAZ);
        segurarPressao(a, bomba, 20);
        a.startSequence()
                .thenWaitUntil(() -> a.assertTrue(mb(a, noTerceiro) >= 2 * passagem(), "o tanque do 3º tubo não encheu: " + mb(a, noTerceiro)))
                .thenExecute(() -> a.assertValueEqual(mb(a, noQuarto), 0, "mB no tanque do 4º tubo, além do alcance"))
                .thenSucceed();
    }

    /** Tanque para tanque: o que sai de um entra no outro, nada some nem aparece. */
    @GameTest(template = "piso_3x3", timeoutTicks = 100)
    public static void bombaTiraDeUmTanqueEPoeEmOutro(GameTestHelper a) {
        BlockPos origem = new BlockPos(0, 1, 1), bomba = MEIO, destino = new BlockPos(2, 1, 1);
        a.setBlock(origem, Maquinas.TANQUE_FLUIDO.get());
        bomba(a, bomba, Direction.EAST);
        a.setBlock(destino, Maquinas.TANQUE_FLUIDO.get());
        fluido(a, origem).fill(agua(250), FAZ);
        segurarPressao(a, bomba, 20);
        a.onEachTick(() -> a.assertValueEqual(mb(a, origem) + mb(a, destino), 250, "soma dos dois tanques"));
        a.succeedWhen(() -> a.assertValueEqual(mb(a, destino), 250, "mB no destino"));
    }

    /**
     * Os tubos dão a volta e encostam no tanque de origem: ele não é destino. A primeira passagem inteira vai ao
     * destino (com a origem como destino, ela levaria metade de volta).
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 100)
    public static void bombaNaoDevolveParaAOrigem(GameTestHelper a) {
        BlockPos origem = new BlockPos(0, 1, 1), bomba = MEIO, destino = new BlockPos(2, 1, 2);
        a.setBlock(origem, Maquinas.TANQUE_FLUIDO.get());
        bomba(a, bomba, Direction.EAST);
        for (BlockPos t : List.of(new BlockPos(2, 1, 1), new BlockPos(2, 1, 0), new BlockPos(1, 1, 0), new BlockPos(0, 1, 0))) {
            a.setBlock(t, Maquinas.TUBO_FLUIDO.get());
        }
        a.setBlock(destino, Maquinas.TANQUE_FLUIDO.get());
        fluido(a, origem).fill(agua(1000), FAZ);
        segurarPressao(a, bomba, 20);
        // Confere no primeiro tick com água no destino: depois, a origem como destino somaria o mesmo em duas passagens.
        a.startSequence()
                .thenWaitUntil(() -> a.assertTrue(mb(a, destino) > 0, "nada chegou"))
                .thenExecute(() -> {
                    a.assertValueEqual(mb(a, destino), passagem(), "mB no destino depois da primeira passagem");
                    a.assertValueEqual(mb(a, origem), 1000 - passagem(), "mB na origem depois da primeira passagem");
                })
                .thenSucceed();
    }

    /**
     * Tubo de fluido e tubo de vapor lado a lado não se ligam (nos dois sentidos) e o de fluido não entra na rede; o
     * de fluido liga no tanque de fluido e em outro tubo de fluido.
     */
    @GameTest(template = "piso_3x3")
    public static void tuboDeFluidoNaoLigaEmTuboDeVapor(GameTestHelper a) {
        BlockPos fluido1 = new BlockPos(0, 1, 1), vapor = MEIO, fluido2 = new BlockPos(2, 1, 1), tanque = new BlockPos(0, 1, 2),
                fluido3 = new BlockPos(0, 1, 0);
        a.setBlock(fluido1, Maquinas.TUBO_FLUIDO.get());
        a.setBlock(vapor, Maquinas.TUBO.get()); // o de fluido 1 se atualiza ao lado do de vapor
        a.setBlock(fluido2, Maquinas.TUBO_FLUIDO.get()); // o de vapor se atualiza ao lado do de fluido 2
        a.setBlock(tanque, Maquinas.TANQUE_FLUIDO.get());
        a.setBlock(fluido3, Maquinas.TUBO_FLUIDO.get());
        a.assertBlockProperty(fluido1, PipeBlock.EAST, false);
        a.assertBlockProperty(vapor, PipeBlock.EAST, false);
        a.assertBlockProperty(fluido1, PipeBlock.SOUTH, true);
        a.assertBlockProperty(fluido1, PipeBlock.NORTH, true);
        a.assertTrue(rede(a, fluido1) == null && rede(a, fluido2) == null, "o tubo de fluido entrou numa rede de vapor");
        a.assertTrue(rede(a, vapor) != null && rede(a, vapor).volume() == DadosMaquinas.de("tubo").orElseThrow().volume(),
                "a rede do tubo de vapor tem mais que ele");
        a.succeed();
    }

    // ---- Fase 3: lavadora ----

    private static LavadoraBE lavadora(GameTestHelper a, ItemStack entrada, int agua) {
        a.setBlock(MEIO, Maquinas.LAVADORA.get());
        LavadoraBE be = a.getBlockEntity(MEIO);
        if (!entrada.isEmpty()) {
            a.assertTrue(be.itens().insertItem(MaquinaProcessoBE.ENTRADA, entrada, false).isEmpty(), "a entrada recusou " + entrada);
        }
        if (agua > 0) {
            a.assertValueEqual(be.fluido().fill(agua(agua), FAZ), agua, "mB postos no tanque");
        }
        return be;
    }

    private static DadosMaquinas.Lavadora dadosLavadora() {
        return DadosMaquinas.de("lavadora", DadosMaquinas.Lavadora.class).orElseThrow();
    }

    /** 1 ferro bruto + 250 mB de água a 20: 3 pós de ferro (o triturador dá 2). */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void lavadoraRendeTresPos(GameTestHelper a) {
        var be = lavadora(a, new ItemStack(Items.RAW_IRON), 250);
        segurarPressao(a, MEIO, 20);
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.SAIDA).is(Minerios.POS_DO_JOGO_BASE.get(0).po().get()), "sem pó de ferro");
            a.assertValueEqual(be.itens().getStackInSlot(MaquinaProcessoBE.SAIDA).getCount(), 3, "pós de ferro");
        });
    }

    /** Os 8 metais (os 3 do jogo base e os 5 do mod, inclusive os 2 do tier 2) têm receita: bruto + água → 3 pós. */
    @GameTest(template = "piso_3x3")
    public static void lavadoraTemReceitaParaOsOitoMetais(GameTestHelper a) {
        var receitas = a.getLevel().getRecipeManager();
        List<ItemStack[]> pares = new java.util.ArrayList<>();
        Minerios.TODOS.forEach(m -> pares.add(new ItemStack[]{new ItemStack(m.bruto().get()), new ItemStack(m.po().get(), 3)}));
        Item[] brutos = {Items.RAW_IRON, Items.RAW_COPPER, Items.RAW_GOLD};
        for (int i = 0; i < brutos.length; i++) {
            pares.add(new ItemStack[]{new ItemStack(brutos[i]), new ItemStack(Minerios.POS_DO_JOGO_BASE.get(i).po().get(), 3)});
        }
        a.assertValueEqual(pares.size(), 8, "metais");
        for (ItemStack[] p : pares) {
            var r = receitas.getRecipeFor(Maquinas.TIPO_LAVADORA.get(), new ReceitaLavadora.Entrada(p[0], agua(1)), a.getLevel());
            a.assertTrue(r.isPresent(), "sem receita para " + p[0]);
            a.assertTrue(ItemStack.matches(r.get().value().resultado(), p[1]), p[0] + " rende " + r.get().value().resultado());
            a.assertTrue(receitas.getRecipeFor(Maquinas.TIPO_LAVADORA.get(), new ReceitaLavadora.Entrada(p[0], new FluidStack(Fluids.LAVA, 1)), a.getLevel()).isEmpty(),
                    p[0] + " tem receita com lava");
        }
        a.succeed();
    }

    /** Tanque com 249 mB (a receita pede 250): parada, progresso 0, vapor intacto. */
    @GameTest(template = "piso_3x3", timeoutTicks = 40)
    public static void lavadoraSemAguaNaoComeca(GameTestHelper a) {
        var be = lavadora(a, new ItemStack(Items.RAW_IRON), 249);
        RedeVapor r = rede(a, MEIO);
        r.adicionar(20 * r.volume());
        a.runAfterDelay(20, () -> {
            a.assertValueEqual(be.progresso(), 0, "progresso com 249 mB");
            a.assertValueEqual(rede(a, MEIO).pressao(), 20.0, "vapor gasto sem água");
            a.assertValueEqual(be.fluido().getFluidAmount(), 249, "mB");
            a.assertBlockProperty(MEIO, EstadoMaquina.PROPRIEDADE, EstadoMaquina.PARADA);
            a.succeed();
        });
    }

    /** Um ferro com 1.000 mB: depois do primeiro pó o tanque tem 750, e não gasta mais parada. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void lavadoraGastaAAguaDaReceita(GameTestHelper a) {
        var be = lavadora(a, new ItemStack(Items.RAW_IRON), 1000);
        segurarPressao(a, MEIO, 20);
        a.startSequence()
                .thenWaitUntil(() -> a.assertFalse(be.itens().getStackInSlot(MaquinaProcessoBE.SAIDA).isEmpty(), "ainda lavando"))
                .thenExecute(() -> a.assertValueEqual(be.fluido().getFluidAmount(), 750, "mB depois de um ferro"))
                .thenIdle(20)
                .thenExecute(() -> a.assertValueEqual(be.fluido().getFluidAmount(), 750, "mB parada, sem entrada"))
                .thenSucceed();
    }

    /** A 9 (rede do tier 1): parada, mesmo com água. */
    @GameTest(template = "piso_3x3", timeoutTicks = 40)
    public static void lavadoraParadaAbaixoDaFaixa(GameTestHelper a) {
        var be = lavadora(a, new ItemStack(Items.RAW_IRON), 1000);
        RedeVapor r = rede(a, MEIO);
        r.adicionar(9 * r.volume());
        a.runAfterDelay(20, () -> {
            a.assertValueEqual(be.progresso(), 0, "progresso a 9");
            a.assertValueEqual(rede(a, MEIO).pressao(), 9.0, "pressão a 9");
            a.assertBlockProperty(MEIO, EstadoMaquina.PROPRIEDADE, EstadoMaquina.PARADA);
            a.succeed();
        });
    }

    /** 64 pós na saída: não começa, não gasta água nem vapor. */
    @GameTest(template = "piso_3x3", timeoutTicks = 40)
    public static void lavadoraComSaidaCheiaNaoComeca(GameTestHelper a) {
        var be = lavadora(a, new ItemStack(Items.RAW_IRON), 1000);
        ((IItemHandlerModifiable) be.itensDaTela()).setStackInSlot(MaquinaProcessoBE.SAIDA,
                new ItemStack(Minerios.POS_DO_JOGO_BASE.get(0).po().get(), 64));
        RedeVapor r = rede(a, MEIO);
        r.adicionar(20 * r.volume());
        a.runAfterDelay(20, () -> {
            a.assertValueEqual(be.progresso(), 0, "progresso com a saída cheia");
            a.assertValueEqual(rede(a, MEIO).pressao(), 20.0, "vapor gasto com a saída cheia");
            a.assertValueEqual(be.fluido().getFluidAmount(), 1000, "mB");
            a.succeed();
        });
    }

    /** Entre a máxima (24) e o estouro (30): lava e gasta {@code consumo × fator_vazamento} por tick. */
    @GameTest(template = "piso_3x3", timeoutTicks = 100)
    public static void lavadoraVazandoGastaMais(GameTestHelper a) {
        var be = lavadora(a, new ItemStack(Items.RAW_IRON, 8), 4000);
        double cheio = 27 * rede(a, MEIO).volume();
        double[] ultimo = {-1};
        rede(a, MEIO).adicionar(cheio - rede(a, MEIO).vapor());
        a.onEachTick(() -> {
            ultimo[0] = cheio - rede(a, MEIO).vapor();
            rede(a, MEIO).adicionar(ultimo[0]);
        });
        a.succeedWhen(() -> {
            var d = dadosLavadora();
            a.assertBlockProperty(MEIO, EstadoMaquina.PROPRIEDADE, EstadoMaquina.PERIGO);
            a.assertTrue(be.progresso() > 0, "vazando também devia lavar");
            a.assertTrue(Math.abs(ultimo[0] - d.consumo() * d.fatorVazamento()) < 1e-9, "gasto do tick vazando: " + ultimo[0]);
        });
    }

    /** No estouro a lavadora quebra e solta a entrada, a saída e o próprio bloco; o fluido se perde. */
    @GameTest(template = "piso_3x3", timeoutTicks = 40)
    public static void lavadoraEstouraESoltaOsItens(GameTestHelper a) {
        var be = lavadora(a, new ItemStack(Items.RAW_IRON, 3), 1000);
        var po = Minerios.POS_DO_JOGO_BASE.get(0).po().get();
        ((IItemHandlerModifiable) be.itensDaTela()).setStackInSlot(MaquinaProcessoBE.SAIDA, new ItemStack(po, 5));
        RedeVapor r = rede(a, MEIO);
        r.adicionar(31 * r.volume());
        var caixa = new net.minecraft.world.phys.AABB(a.absolutePos(MEIO)).inflate(3);
        a.succeedWhen(() -> {
            a.assertBlockNotPresent(Maquinas.LAVADORA.get(), MEIO);
            var itens = a.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, caixa);
            java.util.function.ToIntFunction<net.minecraft.world.item.Item> conta = item -> itens.stream()
                    .filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
            a.assertValueEqual(conta.applyAsInt(Items.RAW_IRON), 3, "brutos soltos");
            a.assertValueEqual(conta.applyAsInt(po), 5, "pós soltos");
            a.assertValueEqual(conta.applyAsInt(Maquinas.LAVADORA.get().asItem()), 1, "a própria lavadora");
        });
    }

    /** Item sem receita na lavadora (pedregulho, que o triturador aceita) não entra. */
    @GameTest(template = "piso_3x3")
    public static void lavadoraRecusaItemSemReceita(GameTestHelper a) {
        var be = lavadora(a, ItemStack.EMPTY, 1000);
        a.assertTrue(be.itens().insertItem(MaquinaProcessoBE.ENTRADA, new ItemStack(Items.COBBLESTONE), false).is(Items.COBBLESTONE),
                "a lavadora aceitou pedregulho");
        a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.ENTRADA).isEmpty(), "a entrada mudou");
        a.succeed();
    }

    /**
     * No meio da lavagem, a água sai e entra lava: o progresso zera e a lavadora para (lava não tem receita com ferro).
     * Mais água da mesma não zera.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void trocarOFluidoZeraOProgresso(GameTestHelper a) {
        var be = lavadora(a, new ItemStack(Items.RAW_IRON), 1000);
        segurarPressao(a, MEIO, 20);
        a.startSequence()
                .thenWaitUntil(() -> a.assertTrue(be.progresso() >= 10, "ainda sem progresso"))
                .thenExecute(() -> {
                    int antes = be.progresso();
                    be.fluido().fill(agua(500), FAZ);
                    a.assertValueEqual(be.progresso(), antes, "mais água zerou o progresso");
                    be.fluido().drain(Integer.MAX_VALUE, FAZ);
                    be.fluido().fill(new FluidStack(Fluids.LAVA, 1000), FAZ);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    a.assertValueEqual(be.progresso(), 0, "progresso depois de trocar o fluido");
                    a.assertBlockProperty(MEIO, EstadoMaquina.PROPRIEDADE, EstadoMaquina.PARADA);
                    a.assertValueEqual(be.fluido().getFluidAmount(), 1000, "a lava foi gasta");
                })
                .thenSucceed();
    }

    /** Funil e cano de outro mod: o bruto entra na entrada, pedregulho não, nada entra na saída; a água entra pela capacidade. */
    @GameTest(template = "piso_3x3")
    public static void funilAbasteceALavadora(GameTestHelper a) {
        lavadora(a, ItemStack.EMPTY, 0);
        var itens = a.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, a.absolutePos(MEIO), Direction.UP);
        a.assertTrue(itens != null, "a lavadora não expõe itens");
        a.assertTrue(itens.insertItem(MaquinaProcessoBE.ENTRADA, new ItemStack(Items.RAW_COPPER, 3), false).isEmpty(), "o funil não pôs o bruto");
        a.assertTrue(itens.insertItem(MaquinaProcessoBE.ENTRADA, new ItemStack(Items.COBBLESTONE), false).is(Items.COBBLESTONE), "o funil pôs pedregulho");
        a.assertTrue(itens.insertItem(MaquinaProcessoBE.SAIDA, new ItemStack(Items.RAW_COPPER), false).is(Items.RAW_COPPER), "o funil pôs na saída");
        a.assertTrue(itens.extractItem(MaquinaProcessoBE.ENTRADA, 1, false).isEmpty(), "o funil tirou da entrada");
        a.assertValueEqual(fluido(a, MEIO).fill(agua(1000), FAZ), 1000, "mB que entraram pela capacidade");
        a.assertValueEqual(fluido(a, MEIO).getTankCapacity(0), dadosLavadora().tanque(), "capacidade do tanque da lavadora");
        a.succeed();
    }

    // ---- PLAN-0030: gás e minério 4x ----

    private static FluidStack gas(int mb) {
        return new FluidStack(io.github.dyegotkrd.vaporescama.fluido.Gases.REAGENTE.get(), mb);
    }

    /** O tanque de fluido do PLAN-0026 guarda o gás e devolve pela capacidade, sem mudança nele. */
    @GameTest(template = "piso_3x3")
    public static void tanqueGuardaGas(GameTestHelper a) {
        a.setBlock(MEIO, Maquinas.TANQUE_FLUIDO.get());
        var h = fluido(a, MEIO);
        a.assertValueEqual(h.fill(gas(1000), FAZ), 1000, "mB de gás que entraram");
        FluidStack tirado = h.drain(400, FAZ);
        a.assertTrue(tirado.getFluid() == gas(1).getFluid(), "saiu outro fluido: " + tirado);
        a.assertValueEqual(tirado.getAmount(), 400, "mB de gás tirados");
        a.assertValueEqual(mb(a, MEIO), 600, "mB que ficaram");
        a.succeed();
    }

    /** Gás dentro: água não entra. */
    @GameTest(template = "piso_3x3")
    public static void tanqueComGasRecusaAgua(GameTestHelper a) {
        a.setBlock(MEIO, Maquinas.TANQUE_FLUIDO.get());
        var h = fluido(a, MEIO);
        h.fill(gas(500), FAZ);
        a.assertValueEqual(h.fill(agua(1000), FAZ), 0, "mB de água que entraram no tanque com gás");
        a.assertTrue(h.getFluidInTank(0).getFluid() == gas(1).getFluid(), "o fluido mudou");
        a.succeed();
    }

    /** Clique com balde vazio no tanque com gás: o balde segue vazio e o tanque não muda (o gás não tem balde). */
    @GameTest(template = "piso_3x3")
    public static void baldeNaoPegaGas(GameTestHelper a) {
        a.setBlock(MEIO, Maquinas.TANQUE_FLUIDO.get());
        fluido(a, MEIO).fill(gas(1000), FAZ);
        var jogador = a.makeMockPlayer(GameType.SURVIVAL);
        jogador.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        clicar(a, jogador, MEIO);
        a.assertTrue(jogador.getMainHandItem().is(Items.BUCKET) && jogador.getMainHandItem().getCount() == 1,
                "o balde mudou: " + jogador.getMainHandItem());
        a.assertValueEqual(mb(a, MEIO), 1000, "mB no tanque depois do balde");
        a.succeed();
    }

    /** Tanque com gás atrás da bomba, três tubos, tanque vazio na ponta: o gás anda como a água e a soma não muda. */
    @GameTest(template = "piso_9x9", timeoutTicks = 100)
    public static void bombaLevaGasPeloTubo(GameTestHelper a) {
        BlockPos origem = new BlockPos(1, 1, 4), bomba = new BlockPos(2, 1, 4), fim = new BlockPos(6, 1, 4);
        a.setBlock(origem, Maquinas.TANQUE_FLUIDO.get());
        bomba(a, bomba, Direction.EAST);
        for (int x = 3; x <= 5; x++) {
            a.setBlock(new BlockPos(x, 1, 4), Maquinas.TUBO_FLUIDO.get());
        }
        a.setBlock(fim, Maquinas.TANQUE_FLUIDO.get());
        fluido(a, origem).fill(gas(1000), FAZ);
        segurarPressao(a, bomba, 20);
        a.succeedWhen(() -> {
            a.assertTrue(mb(a, fim) >= 2 * passagem(), "mB de gás na ponta: " + mb(a, fim));
            a.assertTrue(fluido(a, fim).getFluidInTank(0).getFluid() == gas(1).getFluid(), "chegou outro fluido");
            a.assertValueEqual(mb(a, origem) + mb(a, fim), 1000, "soma dos dois tanques");
        });
    }

    /** O gás está na tag comum de gases, é mais leve que o ar e não tem balde nem bloco. */
    @GameTest(template = "piso_3x3")
    public static void gasEstaNaTagDeGases(GameTestHelper a) {
        var f = io.github.dyegotkrd.vaporescama.fluido.Gases.REAGENTE.get();
        a.assertTrue(f.defaultFluidState().is(net.neoforged.neoforge.common.Tags.Fluids.GASEOUS), "o gás fora de c:gaseous");
        a.assertTrue(f.getFluidType().getDensity() < 0, "o gás não é mais leve que o ar");
        a.assertTrue(f.getBucket() == Items.AIR, "o gás tem balde: " + f.getBucket());
        a.assertTrue(f.defaultFluidState().createLegacyBlock().isAir(), "o gás tem bloco no mundo");
        a.succeed();
    }

    /** 1 ferro bruto + 100 mB de gás a 20: 4 pós de ferro (a água dá 3) e o tanque vazio. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void lavadoraComGasRendeQuatroPos(GameTestHelper a) {
        var be = lavadora(a, new ItemStack(Items.RAW_IRON), 0);
        a.assertValueEqual(be.fluido().fill(gas(100), FAZ), 100, "mB de gás postos");
        segurarPressao(a, MEIO, 20);
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.SAIDA).is(Minerios.POS_DO_JOGO_BASE.get(0).po().get()), "sem pó de ferro");
            a.assertValueEqual(be.itens().getStackInSlot(MaquinaProcessoBE.SAIDA).getCount(), 4, "pós de ferro com gás");
            a.assertValueEqual(be.fluido().getFluidAmount(), 0, "mB de gás depois");
        });
    }

    /** Um ferro com 1.000 mB de gás: depois do primeiro pó o tanque tem 1.000 menos a dose da receita, e fica. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void lavadoraComGasGastaADose(GameTestHelper a) {
        var be = lavadora(a, new ItemStack(Items.RAW_IRON), 0);
        be.fluido().fill(gas(1000), FAZ);
        var receita = a.getLevel().getRecipeManager().getRecipeFor(Maquinas.TIPO_LAVADORA.get(),
                new ReceitaLavadora.Entrada(new ItemStack(Items.RAW_IRON), gas(1)), a.getLevel()).orElseThrow().value();
        int dose = receita.fluido().getAmount();
        a.assertTrue(dose > 0 && dose < 1000, "dose da receita de gás: " + dose);
        segurarPressao(a, MEIO, 20);
        a.startSequence()
                .thenWaitUntil(() -> a.assertFalse(be.itens().getStackInSlot(MaquinaProcessoBE.SAIDA).isEmpty(), "ainda lavando"))
                .thenExecute(() -> a.assertValueEqual(be.fluido().getFluidAmount(), 1000 - dose, "mB de gás depois de um ferro"))
                .thenIdle(20)
                .thenExecute(() -> a.assertValueEqual(be.fluido().getFluidAmount(), 1000 - dose, "mB parada, sem entrada"))
                .thenSucceed();
    }

    /** Gás 1 mB abaixo da dose: parada, progresso 0, gás intacto. */
    @GameTest(template = "piso_3x3", timeoutTicks = 40)
    public static void lavadoraSemGasBastanteNaoComeca(GameTestHelper a) {
        var be = lavadora(a, new ItemStack(Items.RAW_IRON), 0);
        int dose = a.getLevel().getRecipeManager().getRecipeFor(Maquinas.TIPO_LAVADORA.get(),
                new ReceitaLavadora.Entrada(new ItemStack(Items.RAW_IRON), gas(1)), a.getLevel()).orElseThrow().value().fluido().getAmount();
        be.fluido().fill(gas(dose - 1), FAZ);
        RedeVapor r = rede(a, MEIO);
        r.adicionar(20 * r.volume());
        a.runAfterDelay(20, () -> {
            a.assertValueEqual(be.progresso(), 0, "progresso com gás abaixo da dose");
            a.assertValueEqual(be.fluido().getFluidAmount(), dose - 1, "mB de gás");
            a.succeed();
        });
    }

    /**
     * A cadeia inteira: 1 reagente na bancada do tier 2 → gás no tanque dela → bomba (costas na bancada) → tubos →
     * lavadora com 10 ferros brutos: 40 pós e os dois tanques vazios.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 1800)
    public static void cadeiaDoReagenteAteOsQuatroPos(GameTestHelper a) {
        BlockPos bancada = new BlockPos(1, 1, 4), bomba = new BlockPos(2, 1, 4), lav = new BlockPos(5, 1, 4);
        a.setBlock(bancada, Maquinas.BANCADA_MEDIA.get());
        io.github.dyegotkrd.vaporescama.dissecacao.BancadaBE b = a.getBlockEntity(bancada);
        a.assertTrue(b.itens().insertItem(MaquinaProcessoBE.ENTRADA, new ItemStack(Maquinas.REAGENTE.get()), false).isEmpty(), "a bancada recusou o reagente");
        bomba(a, bomba, Direction.EAST);
        for (int x = 3; x <= 4; x++) {
            a.setBlock(new BlockPos(x, 1, 4), Maquinas.TUBO_FLUIDO.get());
        }
        a.setBlock(lav, Maquinas.LAVADORA.get());
        LavadoraBE l = a.getBlockEntity(lav);
        a.assertTrue(l.itens().insertItem(MaquinaProcessoBE.ENTRADA, new ItemStack(Items.RAW_IRON, 10), false).isEmpty(), "a lavadora recusou os brutos");
        segurarPressao(a, bancada, 20);
        segurarPressao(a, bomba, 20); // a mesma rede da bancada, se encostadas; repor de novo não soma nada
        segurarPressao(a, lav, 20);
        var po = Minerios.POS_DO_JOGO_BASE.get(0).po().get();
        a.succeedWhen(() -> {
            a.assertTrue(l.itens().getStackInSlot(MaquinaProcessoBE.ENTRADA).isEmpty(), "brutos ainda na lavadora");
            a.assertTrue(l.itens().getStackInSlot(MaquinaProcessoBE.SAIDA).is(po), "sem pó de ferro");
            a.assertValueEqual(l.itens().getStackInSlot(MaquinaProcessoBE.SAIDA).getCount(), 40, "pós de ferro de 1 reagente");
            a.assertValueEqual(l.fluido().getFluidAmount(), 0, "mB de gás na lavadora");
            a.assertValueEqual(b.tanque().getFluidAmount(), 0, "mB de gás na bancada");
        });
    }
}
