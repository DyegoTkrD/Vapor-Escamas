package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.ConfigServidor;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.maquina.CaldeiraBE;
import io.github.dyegotkrd.vaporescama.maquina.ConversorBE;
import io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina;
import io.github.dyegotkrd.vaporescama.maquina.MaquinaProcessoBE;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.TrituradorBE;
import io.github.dyegotkrd.vaporescama.som.Sons;
import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.GerenciadorRedes;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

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

    /** PLAN-0007, Fase 4b: o óleo de Caldrax no triturador vira isca (receita só em JSON). */
    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void trituradorFazAIscaDoOleo(GameTestHelper a) {
        a.setBlock(1, 1, 1, Maquinas.TRITURADOR.get());
        TrituradorBE be = a.getBlockEntity(new BlockPos(1, 1, 1));
        // 2 óleos por isca desde o PLAN-0014 (com um só, ver TestesCovil.iscaPedeDoisOleos)
        be.itens().insertItem(TrituradorBE.ENTRADA, new ItemStack(VaporEscama.OLEO_DE_CALDRAX.get(), 2), false);
        a.assertFalse(be.itens().getStackInSlot(TrituradorBE.ENTRADA).isEmpty(), "o triturador recusou o óleo");
        rede(a, 1, 1, 1).adicionar(10);
        // Repõe até 10, não soma: parado, o vapor somado subia até estourar o triturador (revisão do PLAN-0010, rodada 1).
        a.onEachTick(() -> rede(a, 1, 1, 1).adicionar(10 - rede(a, 1, 1, 1).vapor()));
        a.succeedWhen(() -> a.assertTrue(be.itens().getStackInSlot(TrituradorBE.SAIDA).is(VaporEscama.ISCA_DE_CALDRAX.get()), "sem isca na saída"));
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

    /**
     * PLAN-0012, revisão rodada 1: com a pressão sempre acima do limite, a válvula apita em ritmo fixo, um apito a cada
     * {@link Sons#APITO_VALVULA} ticks (o sorteio antigo deixava ~10% de chance de 8 s calada). Lotes reaproveitam a
     * posição: só os sons deste teste, a partir de {@code desde}.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 140)
    public static void valvulaApitaEmRitmoFixo(GameTestHelper a) {
        a.setBlock(1, 1, 1, Maquinas.VALVULA.get());
        a.setBlock(0, 1, 1, Maquinas.TUBO.get());
        int desde = TestesMonstros.SONS.size();
        Vec3 onde = Vec3.atCenterOf(a.absolutePos(new BlockPos(1, 1, 1)));
        List<Long> apitos = new ArrayList<>(); // tick de cada apito
        a.onEachTick(() -> {
            rede(a, 1, 1, 1).adicionar(20); // volume 2: +10 de pressão por tick, sempre acima do limite de 8
            long n = TestesMonstros.SONS.subList(desde, TestesMonstros.SONS.size()).stream()
                    .filter(o -> o.som() == Sons.VALVULA.get() && o.onde().distanceTo(onde) < 0.5).count();
            while (apitos.size() < n) {
                apitos.add(a.getLevel().getGameTime());
            }
        });
        a.succeedWhen(() -> {
            for (int i = 1; i < apitos.size(); i++) {
                a.assertValueEqual(apitos.get(i) - apitos.get(i - 1), (long) Sons.APITO_VALVULA, "ticks entre os apitos " + apitos);
            }
            a.assertTrue(apitos.size() >= 4, "apitos da válvula aberta: " + apitos.size());
        });
    }

    /*
     * Explosão: cada config no seu lote. O @AfterBatch roda também quando um teste do lote falha
     * (GameTestRunner.testFailed -> testCompleted), então a config volta mesmo com falha.
     */
    private static final String LOTE_LIGADA = "vaporescama_explosao_ligada", LOTE_DESLIGADA = "vaporescama_explosao_desligada";
    private static boolean explosaoAntes;

    private static void guardarExplosao(boolean valor) {
        explosaoAntes = ConfigServidor.EXPLOSAO_QUEBRA_BLOCOS.get();
        ConfigServidor.EXPLOSAO_QUEBRA_BLOCOS.set(valor);
    }

    @BeforeBatch(batch = LOTE_LIGADA)
    public static void antesLigada(ServerLevel nivel) {
        guardarExplosao(true);
    }

    @AfterBatch(batch = LOTE_LIGADA)
    public static void depoisLigada(ServerLevel nivel) {
        ConfigServidor.EXPLOSAO_QUEBRA_BLOCOS.set(explosaoAntes);
    }

    @BeforeBatch(batch = LOTE_DESLIGADA)
    public static void antesDesligada(ServerLevel nivel) {
        guardarExplosao(false);
    }

    @AfterBatch(batch = LOTE_DESLIGADA)
    public static void depoisDesligada(ServerLevel nivel) {
        ConfigServidor.EXPLOSAO_QUEBRA_BLOCOS.set(explosaoAntes);
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 40, batch = LOTE_DESLIGADA)
    public static void estouroComExplosaoDesligadaNaoQuebraBlocos(GameTestHelper a) {
        a.setBlock(1, 1, 1, Maquinas.CALDEIRA.get());
        a.setBlock(2, 1, 1, Blocks.STONE);
        rede(a, 1, 1, 1).adicionar(60); // volume 4: pressão 15, acima do estouro (12)
        a.succeedWhen(() -> {
            a.assertBlockNotPresent(Maquinas.CALDEIRA.get(), new BlockPos(1, 1, 1));
            a.assertBlockPresent(Blocks.STONE, new BlockPos(2, 1, 1));
        });
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 40, batch = LOTE_LIGADA)
    public static void estouroComExplosaoLigadaQuebraBlocos(GameTestHelper a) {
        a.setBlock(1, 1, 1, Maquinas.CALDEIRA.get());
        a.setBlock(2, 1, 1, Blocks.DIRT);
        rede(a, 1, 1, 1).adicionar(60);
        a.succeedWhen(() -> {
            a.assertBlockNotPresent(Maquinas.CALDEIRA.get(), new BlockPos(1, 1, 1));
            a.assertBlockNotPresent(Blocks.DIRT, new BlockPos(2, 1, 1));
        });
    }

    /** Caldeira com carvão, pressão 15: some, e fica só a glândula (PLAN-0014, Fase 1). Nos dois lotes de explosão. */
    private static void estouroDevolveSoAGlandula(GameTestHelper a) {
        estouroDevolve(a, 1);
    }

    private static final String LOTE_ESTOURO_ZERO = "vaporescama_dados_estouro_zero";

    @BeforeBatch(batch = LOTE_ESTOURO_ZERO)
    public static void glandulasEstouroZero(ServerLevel nivel) {
        var arquivos = arquivosDoMod(nivel);
        var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "caldeira");
        var caldeira = arquivos.get(id).getAsJsonObject().deepCopy();
        caldeira.addProperty("glandulas_estouro", 0);
        arquivos.put(id, caldeira);
        DadosMaquinas.carregar(arquivos);
    }

    @AfterBatch(batch = LOTE_ESTOURO_ZERO)
    public static void glandulasEstouroDeVolta(ServerLevel nivel) {
        DadosMaquinas.carregar(arquivosDoMod(nivel));
    }

    /** {@code glandulas_estouro} 0 desliga a devolução: o estouro não deixa nada (PLAN-0014, rodada 1). */
    @GameTest(template = "piso_3x3", timeoutTicks = 40, batch = LOTE_ESTOURO_ZERO)
    public static void estouroComGlandulasZeroNaoDevolveNada(GameTestHelper a) {
        a.assertValueEqual(DadosMaquinas.de("caldeira", DadosMaquinas.Caldeira.class).orElseThrow().glandulasEstouro(), 0, "glandulas_estouro do lote");
        estouroDevolve(a, 0);
    }

    private static void estouroDevolve(GameTestHelper a, int esperadas) {
        a.setBlock(1, 1, 1, Maquinas.CALDEIRA.get());
        CaldeiraBE be = a.getBlockEntity(new BlockPos(1, 1, 1));
        be.itens().insertItem(0, new ItemStack(Items.COAL, 8), false);
        rede(a, 1, 1, 1).adicionar(60); // volume 4: pressão 15, acima do estouro (12)
        net.minecraft.world.phys.AABB area = new net.minecraft.world.phys.AABB(a.absolutePos(new BlockPos(1, 1, 1))).inflate(6);
        a.succeedWhen(() -> {
            a.assertBlockNotPresent(Maquinas.CALDEIRA.get(), new BlockPos(1, 1, 1));
            int glandulas = 0, outros = 0;
            for (var item : a.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area)) {
                if (item.getItem().is(Maquinas.GLANDULA_DE_PRESSAO.get())) {
                    glandulas += item.getItem().getCount();
                } else if (item.getItem().is(Items.COAL) || item.getItem().is(Maquinas.CALDEIRA.get().asItem())) {
                    outros += item.getItem().getCount();
                }
            }
            a.assertValueEqual(glandulas, esperadas, "glândulas no chão depois do estouro");
            a.assertValueEqual(outros, 0, "carvão ou caldeira no chão depois do estouro");
        });
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 40, batch = LOTE_DESLIGADA)
    public static void estouroDaCaldeiraDevolveSoAGlandula(GameTestHelper a) {
        estouroDevolveSoAGlandula(a);
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 40, batch = LOTE_LIGADA)
    public static void estouroDaCaldeiraDevolveSoAGlandulaComExplosaoLigada(GameTestHelper a) {
        estouroDevolveSoAGlandula(a);
    }

    /** A conquista que manda pôr a válvula existe e dispara com a caldeira no inventário (PLAN-0014, Fase 1). */
    @GameTest(template = "piso_3x3")
    public static void conquistaDaValvulaExiste(GameTestHelper a) {
        var holder = a.getLevel().getServer().getAdvancements()
                .get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "vapor/caldeira"));
        a.assertTrue(holder != null, "conquista vaporescama:vapor/caldeira não carregou");
        var criterio = holder.value().criteria().get("caldeira");
        a.assertTrue(criterio != null && criterio.triggerInstance()
                instanceof net.minecraft.advancements.critereon.InventoryChangeTrigger.TriggerInstance, "critério não é inventory_changed");
        var gatilho = (net.minecraft.advancements.critereon.InventoryChangeTrigger.TriggerInstance) criterio.triggerInstance();
        var p = a.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        a.assertTrue(gatilho.matches(p.getInventory(), new ItemStack(Maquinas.CALDEIRA.get()), 0, 35, 1), "não dispara com a caldeira");
        a.assertFalse(gatilho.matches(p.getInventory(), new ItemStack(Items.COAL), 0, 35, 1), "dispara com carvão");
        a.assertTrue(holder.value().parent().map(r -> r.getPath().equals("covil/raiz")).orElse(false), "pai não é covil/raiz");
        a.succeed();
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 40, batch = LOTE_LIGADA)
    public static void tuboDestruidoPorExplosaoSaiDaRede(GameTestHelper a) {
        a.setBlock(1, 1, 1, Maquinas.CALDEIRA.get());
        a.setBlock(2, 1, 1, Maquinas.TUBO.get());
        rede(a, 1, 1, 1).adicionar(75); // volume 5: pressão 15
        a.succeedWhen(() -> {
            a.assertBlockNotPresent(Maquinas.TUBO.get(), new BlockPos(2, 1, 1));
            a.assertTrue(rede(a, 2, 1, 1) == null, "a posição do tubo destruído continua numa rede");
        });
    }

    /** Pressão positiva abaixo da mínima (2): o triturador não consome nem avança. */
    @GameTest(template = "piso_3x3", timeoutTicks = 40)
    public static void trituradorParaComPressaoAbaixoDaMinima(GameTestHelper a) {
        a.setBlock(1, 1, 1, Maquinas.TRITURADOR.get());
        a.setBlock(0, 1, 1, Maquinas.TUBO.get());
        TrituradorBE be = a.getBlockEntity(new BlockPos(1, 1, 1));
        be.itens().insertItem(TrituradorBE.ENTRADA, new ItemStack(Items.COBBLESTONE), false);
        rede(a, 1, 1, 1).adicionar(3); // volume 3: pressão 1
        a.runAfterDelay(20, () -> {
            a.assertTrue(rede(a, 1, 1, 1).pressao() > 0, "a rede devia continuar com pressão");
            a.assertValueEqual(rede(a, 1, 1, 1).vapor(), 3.0, "vapor consumido abaixo da mínima");
            a.assertValueEqual(be.progresso(), 0, "progresso abaixo da mínima");
            a.assertBlockProperty(new BlockPos(1, 1, 1), EstadoMaquina.PROPRIEDADE, EstadoMaquina.PARADA);
            a.succeed();
        });
    }

    /** O conversor pede FE ao vizinho pelo lado que encosta nele (o oposto da direção em que o vizinho está). */
    @GameTest(template = "piso_3x3", timeoutTicks = 40)
    public static void conversorEntregaFeAoVizinho(GameTestHelper a) {
        a.setBlock(1, 1, 1, Maquinas.CONVERSOR.get());
        a.setBlock(2, 1, 1, ReceptorFeTeste.BLOCO);
        BlockPos receptor = a.absolutePos(new BlockPos(2, 1, 1));
        ReceptorFeTeste.RECEBIDO.remove(receptor);
        rede(a, 1, 1, 1).adicionar(10);
        a.succeedWhen(() -> {
            var r = ReceptorFeTeste.RECEBIDO.get(receptor);
            a.assertTrue(r != null && r.fe() > 0, "o receptor não recebeu FE");
            Direction esperado = Direction.getNearest(receptor.getX() - a.absolutePos(new BlockPos(1, 1, 1)).getX(), 0,
                    receptor.getZ() - a.absolutePos(new BlockPos(1, 1, 1)).getZ()).getOpposite();
            a.assertValueEqual(r.lado(), esperado, "lado pedido ao receptor");
        });
    }

    /** O vapor muda a cada tick fora da vista do SavedData: a caldeira acesa precisa marcar as redes para salvar. */
    @GameTest(template = "piso_3x3", timeoutTicks = 20, batch = "vaporescama_salvar")
    public static void caldeiraMarcaRedeParaSalvar(GameTestHelper a) {
        a.setBlock(1, 1, 1, Maquinas.CALDEIRA.get());
        CaldeiraBE be = a.getBlockEntity(new BlockPos(1, 1, 1));
        be.itens().insertItem(0, new ItemStack(Items.COAL), false);
        GerenciadorRedes.de(a.getLevel()).setDirty(false);
        a.succeedWhen(() -> a.assertTrue(GerenciadorRedes.de(a.getLevel()).isDirty(), "as redes não foram marcadas para salvar"));
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void conversorTransformaVaporEmFE(GameTestHelper a) {
        a.setBlock(1, 1, 1, Maquinas.CONVERSOR.get());
        rede(a, 1, 1, 1).adicionar(10);
        a.onEachTick(() -> rede(a, 1, 1, 1).adicionar(10 - rede(a, 1, 1, 1).vapor())); // repõe até 10, sem passar
        ConversorBE be = a.getBlockEntity(new BlockPos(1, 1, 1));
        a.succeedWhen(() -> a.assertTrue(be.energia().getEnergyStored() > 0, "sem FE"));
    }

    /** Ler a tela (pressão, faixa, calor) não marca as redes para salvar; só quem mexe no vapor marca. */
    @GameTest(template = "piso_3x3", timeoutTicks = 20, batch = "vaporescama_tela_sem_marcar")
    public static void telaDaCaldeiraApagadaNaoMarcaARede(GameTestHelper a) {
        BlockPos pos = new BlockPos(1, 1, 1);
        a.setBlock(pos, Maquinas.CALDEIRA.get());
        rede(a, 1, 1, 1).adicionar(4);
        CaldeiraBE be = a.getBlockEntity(pos);
        var jogador = a.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var menu = new io.github.dyegotkrd.vaporescama.maquina.MenuMaquina(0, jogador.getInventory(), be, a.absolutePos(pos), a.getLevel());
        // Sem tick no meio: caldeiras acesas de lotes anteriores continuam no mundo e marcam as redes (o SavedData é do nível).
        a.runAfterDelay(5, () -> {
            GerenciadorRedes.de(a.getLevel()).setDirty(false);
            for (int i = 0; i < io.github.dyegotkrd.vaporescama.maquina.MenuMaquina.TOTAL; i++) {
                menu.numero(i);
            }
            menu.broadcastChanges();
            a.assertValueEqual(menu.numero(io.github.dyegotkrd.vaporescama.maquina.MenuMaquina.PRESSAO), 100, "pressão x100");
            a.assertFalse(GerenciadorRedes.de(a.getLevel()).isDirty(), "a tela da caldeira apagada marcou a rede para salvar");
            a.succeed();
        });
    }

    private static final String LOTE_DADOS = "vaporescama_dados_caldeira";

    /** Volta os dados das máquinas aos do mod, mesmo se o teste do lote falhar. */
    @AfterBatch(batch = LOTE_DADOS)
    public static void restaurarDados(ServerLevel nivel) {
        DadosMaquinas.carregar(arquivosDoMod(nivel));
    }

    static java.util.Map<net.minecraft.resources.ResourceLocation, com.google.gson.JsonElement> arquivosDoMod(ServerLevel nivel) {
        java.util.Map<net.minecraft.resources.ResourceLocation, com.google.gson.JsonElement> arquivos = new java.util.HashMap<>();
        net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener.scanDirectory(
                nivel.getServer().getResourceManager(), "maquina", new com.google.gson.Gson(), arquivos);
        return arquivos;
    }

    /** /reload com outra produção: a caldeira já posta refaz a conta na hora e não perde o calor. */
    @GameTest(template = "piso_3x3", timeoutTicks = 60, batch = LOTE_DADOS)
    public static void caldeiraRefazContaQuandoODadoMuda(GameTestHelper a) {
        BlockPos pos = new BlockPos(1, 1, 1);
        a.setBlock(pos, Maquinas.CALDEIRA.get());
        CaldeiraBE be = a.getBlockEntity(pos);
        be.itens().insertItem(0, new ItemStack(Items.COAL), false);
        double[] antes = new double[2];
        a.runAfterDelay(20, () -> {
            var arquivos = arquivosDoMod(a.getLevel());
            var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "caldeira");
            var caldeira = arquivos.get(id).getAsJsonObject().deepCopy();
            caldeira.addProperty("producao", caldeira.get("producao").getAsDouble() * 10);
            arquivos.put(id, caldeira);
            DadosMaquinas.carregar(arquivos);
            antes[0] = be.sim().calor();
            antes[1] = rede(a, 1, 1, 1).vapor();
        });
        a.runAfterDelay(21, () -> {
            var d = DadosMaquinas.de("caldeira", DadosMaquinas.Caldeira.class).orElseThrow();
            double calor = be.sim().calor();
            a.assertTrue(antes[0] > 0 && calor >= antes[0], "o calor não foi mantido: " + antes[0] + " -> " + calor);
            double produzido = rede(a, 1, 1, 1).vapor() - antes[1];
            a.assertTrue(Math.abs(produzido - d.producao() * calor / d.calorMaximo()) < 1e-9,
                    "produção do tick não usou o dado novo: " + produzido);
            a.succeed();
        });
    }

    /** Bloco-entidade salvo sem a tag de energia (ou montado à mão) carrega com o buffer vazio, sem quebrar o chunk. */
    @GameTest(template = "piso_3x3")
    public static void conversorCarregaSemTagDeEnergia(GameTestHelper a) {
        BlockPos pos = new BlockPos(1, 1, 1);
        a.setBlock(pos, Maquinas.CONVERSOR.get());
        ConversorBE be = a.getBlockEntity(pos);
        var registros = a.getLevel().registryAccess();
        var tag = be.saveWithoutMetadata(registros);
        a.assertTrue(tag.contains("energia"), "o conversor devia salvar a energia");
        tag.remove("energia");
        be.loadWithComponents(tag, registros);
        a.assertValueEqual(be.energia().getEnergyStored(), 0, "energia depois de carregar sem a tag");
        a.succeed();
    }

    /** O menu do cliente prevê o clique com o mesmo predicado do servidor: terra não entra no triturador nem na tela. */
    @GameTest(template = "piso_3x3")
    public static void previsaoDoClienteRecusaTerraNoTriturador(GameTestHelper a) {
        var jogador = a.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), a.getLevel().registryAccess());
        buf.writeEnum(io.github.dyegotkrd.vaporescama.maquina.MenuMaquina.Tipo.TRITURADOR);
        var menu = io.github.dyegotkrd.vaporescama.maquina.MenuMaquina.doCliente(0, jogador.getInventory(), buf);
        a.assertFalse(menu.slots.get(TrituradorBE.ENTRADA).mayPlace(new ItemStack(Items.DIRT)), "o cliente aceitou terra na entrada");
        a.assertTrue(menu.slots.get(TrituradorBE.ENTRADA).mayPlace(new ItemStack(Items.COBBLESTONE)), "o cliente recusou pedregulho");
        jogador.getInventory().setItem(0, new ItemStack(Items.DIRT, 5));
        menu.quickMoveStack(jogador, menu.slots.size() - 9); // shift-clique na barra rápida
        a.assertTrue(menu.slots.get(TrituradorBE.ENTRADA).getItem().isEmpty(), "shift-clique pôs terra na entrada, no cliente");
        a.succeed();
    }

    /** FE tirada por outro mod pela capability marca o chunk para salvar; senão recarregar o chunk devolveria a FE. */
    @GameTest(template = "piso_3x3", timeoutTicks = 100, batch = "vaporescama_fe_salvar")
    public static void feTiradaPorOutroModMarcaParaSalvar(GameTestHelper a) {
        BlockPos pos = new BlockPos(1, 1, 1);
        a.setBlock(pos, Maquinas.CONVERSOR.get());
        ConversorBE be = a.getBlockEntity(pos);
        rede(a, 1, 1, 1).adicionar(6); // volume 2: pressão 3; gera até cair abaixo da mínima (2) e para
        var chunk = a.getLevel().getChunkAt(a.absolutePos(pos));
        // A luz do setBlock chega ao chunk pela thread de luz e marca o chunk quando o servidor tem folga: sob carga, ticks
        // depois. Por isso não basta uma janela fixa: espera 3 ticks seguidos sem marca. O conversor que gravasse a cada
        // tick nunca deixaria a janela limpa (PLAN-0014, rodada 1).
        int[] limpos = {-1};
        a.onEachTick(() -> {
            if (limpos[0] >= 0) {
                limpos[0] = chunk.isUnsaved() ? 0 : limpos[0] + 1;
                chunk.setUnsaved(false);
            }
        });
        a.startSequence()
                .thenWaitUntil(() -> a.assertTrue(be.energia().getEnergyStored() > 0 && rede(a, 1, 1, 1).pressao() < 2, "ainda gerando"))
                .thenExecute(() -> {
                    chunk.setUnsaved(false);
                    limpos[0] = 0;
                })
                .thenWaitUntil(() -> a.assertTrue(limpos[0] >= 3, "o conversor parado gravou sem mudar nada"))
                .thenExecute(() -> {
                    var cap = a.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK,
                            a.absolutePos(pos), Direction.UP);
                    chunk.setUnsaved(false); // no mesmo tick: nada assíncrono entra entre a limpeza e a extração
                    a.assertTrue(cap.extractEnergy(10, false) > 0, "nada extraído");
                    a.assertTrue(chunk.isUnsaved(), "FE tirada pela capability não marcou o chunk para salvar");
                })
                .thenSucceed();
    }

    private static double volume(String maquina) {
        return DadosMaquinas.de(maquina).orElseThrow().volume();
    }

    /** O mesmo vapor numa rede com tanque dá pressão menor: vapor ÷ (volume do tubo + volume do tanque). */
    @GameTest(template = "piso_3x3")
    public static void tanqueBaixaAPressao(GameTestHelper a) {
        a.setBlock(0, 1, 0, Maquinas.TUBO.get());
        rede(a, 0, 1, 0).adicionar(10);
        a.assertValueEqual(rede(a, 0, 1, 0).pressao(), 10 / volume("tubo"), "pressão do tubo sozinho");
        a.setBlock(0, 1, 2, Maquinas.TUBO.get());
        a.setBlock(1, 1, 2, Maquinas.TANQUE.get());
        rede(a, 0, 1, 2).adicionar(10);
        double esperada = 10 / (volume("tubo") + volume("tanque_vapor"));
        a.assertTrue(Math.abs(rede(a, 0, 1, 2).pressao() - esperada) < 1e-9, "pressão com tanque: " + rede(a, 0, 1, 2).pressao());
        a.assertTrue(rede(a, 0, 1, 2).pressao() < rede(a, 0, 1, 0).pressao(), "o tanque devia baixar a pressão");
        a.setBlock(2, 1, 0, Maquinas.TANQUE.get()); // isolado: rede própria, pressão 0
        a.assertTrue(rede(a, 2, 1, 0) != null && rede(a, 2, 1, 0).pressao() == 0, "tanque isolado");
        a.succeed();
    }

    /** Quebrar o tanque solta só a parte dele: sobra o vapor da rede menos pressão × volume do tanque. */
    @GameTest(template = "piso_3x3")
    public static void quebrarTanqueSoltaSuaParte(GameTestHelper a) {
        a.setBlock(0, 1, 1, Maquinas.TUBO.get());
        a.setBlock(1, 1, 1, Maquinas.TANQUE.get());
        rede(a, 0, 1, 1).adicionar(34);
        double pressao = rede(a, 0, 1, 1).pressao();
        a.setBlock(1, 1, 1, Blocks.AIR);
        a.assertTrue(rede(a, 1, 1, 1) == null, "a posição do tanque devia sair da rede");
        double esperado = 34 - pressao * volume("tanque_vapor");
        a.assertTrue(Math.abs(rede(a, 0, 1, 1).vapor() - esperado) < 1e-9, "vapor que sobrou: " + rede(a, 0, 1, 1).vapor());
        a.succeed();
    }

    private static final BlockPos FORNALHA = new BlockPos(1, 1, 1);

    private static io.github.dyegotkrd.vaporescama.maquina.FornalhaBE fornalha(GameTestHelper a, ItemStack entrada) {
        a.setBlock(FORNALHA, Maquinas.FORNALHA.get());
        io.github.dyegotkrd.vaporescama.maquina.FornalhaBE be = a.getBlockEntity(FORNALHA);
        if (!entrada.isEmpty()) {
            a.assertTrue(be.itens().insertItem(MaquinaProcessoBE.ENTRADA, entrada, false).isEmpty(), "a entrada recusou " + entrada);
        }
        return be;
    }

    /** Pressão 5 (faixa 2 a 9), reposta a cada tick. */
    private static void vaporNaFaixa(GameTestHelper a) {
        rede(a, 1, 1, 1).adicionar(10);
        a.onEachTick(() -> rede(a, 1, 1, 1).adicionar(10 - rede(a, 1, 1, 1).vapor()));
    }

    private static DadosMaquinas.Fornalha dadosFornalha() {
        return DadosMaquinas.de("fornalha_vapor", DadosMaquinas.Fornalha.class).orElseThrow();
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void fornalhaFundeComVapor(GameTestHelper a) {
        var be = fornalha(a, new ItemStack(Items.RAW_IRON));
        vaporNaFaixa(a);
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.SAIDA).is(Items.IRON_INGOT), "sem lingote na saída");
            a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.ENTRADA).isEmpty(), "o minério devia ter saído da entrada");
        });
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 40)
    public static void fornalhaParaAbaixoDaFaixa(GameTestHelper a) {
        var be = fornalha(a, new ItemStack(Items.RAW_IRON));
        rede(a, 1, 1, 1).adicionar(2); // volume 2: pressão 1, abaixo da mínima 2
        a.runAfterDelay(20, () -> {
            a.assertValueEqual(be.progresso(), 0, "progresso abaixo da faixa");
            a.assertValueEqual(rede(a, 1, 1, 1).vapor(), 2.0, "vapor gasto abaixo da faixa");
            a.assertBlockProperty(FORNALHA, EstadoMaquina.PROPRIEDADE, EstadoMaquina.PARADA);
            a.succeed();
        });
    }

    @GameTest(template = "piso_3x3")
    public static void fornalhaRecusaItemSemReceita(GameTestHelper a) {
        var be = fornalha(a, ItemStack.EMPTY);
        ItemStack sobra = be.itens().insertItem(MaquinaProcessoBE.ENTRADA, new ItemStack(Items.DIRT), false);
        a.assertTrue(sobra.is(Items.DIRT) && sobra.getCount() == 1, "terra entrou na fornalha");
        a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.ENTRADA).isEmpty(), "entrada devia continuar vazia");
        a.succeed();
    }

    /** Receita de 200 ticks (ferro bruto) com fator 2: o lingote sai em 100 ticks, não em 200. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void fornalhaMaisRapidaQueADoJogo(GameTestHelper a) {
        var be = fornalha(a, new ItemStack(Items.RAW_IRON));
        int receita = a.getLevel().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMELTING,
                new net.minecraft.world.item.crafting.SingleRecipeInput(new ItemStack(Items.RAW_IRON)), a.getLevel()).orElseThrow()
                .value().getCookingTime();
        int esperado = (int) Math.round(receita / dadosFornalha().fatorVelocidade());
        a.assertTrue(esperado < receita, "o fator do JSON devia acelerar a fundição");
        vaporNaFaixa(a);
        // Conta os ticks de trabalho da fornalha (o progresso), não os do teste: o lingote sai no tick em que o progresso
        // chegaria a `esperado`, então o último progresso visto com a saída vazia é esperado − 1 (PLAN-0014, rodada 1).
        int[] ultimo = {0};
        a.onEachTick(() -> {
            if (be.itens().getStackInSlot(MaquinaProcessoBE.SAIDA).isEmpty()) {
                ultimo[0] = be.progresso();
            }
        });
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.SAIDA).is(Items.IRON_INGOT), "ainda sem lingote");
            a.assertValueEqual(ultimo[0], esperado - 1, "ticks de trabalho antes do lingote (esperado " + esperado + ")");
        });
    }

    /** Ouro bruto dá 1 de experiência na fornalha do jogo: a fornalha a vapor solta o mesmo, como orbe. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void fornalhaSoltaXp(GameTestHelper a) {
        var be = fornalha(a, new ItemStack(Items.RAW_GOLD));
        vaporNaFaixa(a);
        var caixa = new net.minecraft.world.phys.AABB(a.absolutePos(FORNALHA)).inflate(2);
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.SAIDA).is(Items.GOLD_INGOT), "ainda sem lingote");
            int xp = a.getLevel().getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, caixa).stream()
                    .mapToInt(net.minecraft.world.entity.ExperienceOrb::getValue).sum();
            a.assertValueEqual(xp, 1, "experiência solta");
        });
    }

    /** Acima da máxima: funde, gasta consumo × fator_vazamento por tick e o bloco mostra perigo. */
    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void fornalhaVazandoGastaMais(GameTestHelper a) {
        var be = fornalha(a, new ItemStack(Items.RAW_IRON, 8));
        double cheio = 22; // volume 2: pressão 11, entre a máxima (9) e o estouro (12)
        double[] ultimo = {-1};
        rede(a, 1, 1, 1).adicionar(cheio - rede(a, 1, 1, 1).vapor());
        // Repõe até o cheio a cada tick e espera o estado (revisão do PLAN-0010, rodada 1): o prazo fixo de 10 ticks
        // falhava com "gasto 0.0" nas rodadas em que a fornalha demorava a trabalhar.
        a.onEachTick(() -> {
            ultimo[0] = cheio - rede(a, 1, 1, 1).vapor();
            rede(a, 1, 1, 1).adicionar(ultimo[0]);
        });
        a.succeedWhen(() -> {
            var d = dadosFornalha();
            a.assertBlockProperty(FORNALHA, EstadoMaquina.PROPRIEDADE, EstadoMaquina.PERIGO);
            a.assertTrue(be.progresso() > 0, "vazando também devia fundir");
            a.assertTrue(Math.abs(ultimo[0] - d.consumo() * d.fatorVazamento()) < 1e-9, "gasto do tick vazando: " + ultimo[0]);
        });
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void telaDaFornalhaEntregaOProduto(GameTestHelper a) {
        var be = fornalha(a, new ItemStack(Items.RAW_IRON));
        vaporNaFaixa(a);
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.SAIDA).is(Items.IRON_INGOT), "ainda sem lingote");
            var jogador = a.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            var menu = new io.github.dyegotkrd.vaporescama.maquina.MenuMaquina(0, jogador.getInventory(), be, a.absolutePos(FORNALHA), a.getLevel());
            a.assertFalse(menu.slots.get(MaquinaProcessoBE.SAIDA).mayPlace(new ItemStack(Items.RAW_IRON)), "a saída aceitou item");
            a.assertFalse(menu.slots.get(MaquinaProcessoBE.ENTRADA).mayPlace(new ItemStack(Items.DIRT)), "a entrada aceitou terra pela tela");
            menu.quickMoveStack(jogador, MaquinaProcessoBE.SAIDA);
            a.assertTrue(jogador.getInventory().contains(new ItemStack(Items.IRON_INGOT)), "o lingote não foi para o jogador");
            a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.SAIDA).isEmpty(), "a saída devia esvaziar");
        });
    }

    /** Funil (capability de itens): entra na entrada o que funde; terra não; nada sai da entrada. */
    @GameTest(template = "piso_3x3")
    public static void funilAbasteceAFornalha(GameTestHelper a) {
        fornalha(a, ItemStack.EMPTY);
        var itens = a.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                a.absolutePos(FORNALHA), Direction.UP);
        a.assertTrue(itens != null, "a fornalha não expõe itens");
        a.assertTrue(itens.insertItem(MaquinaProcessoBE.ENTRADA, new ItemStack(Items.RAW_IRON, 3), false).isEmpty(), "o funil não pôs o minério");
        a.assertTrue(itens.insertItem(MaquinaProcessoBE.ENTRADA, new ItemStack(Items.DIRT), false).is(Items.DIRT), "o funil pôs terra");
        a.assertTrue(itens.insertItem(MaquinaProcessoBE.SAIDA, new ItemStack(Items.RAW_IRON), false).is(Items.RAW_IRON), "o funil pôs na saída");
        a.assertTrue(itens.extractItem(MaquinaProcessoBE.ENTRADA, 1, false).isEmpty(), "o funil tirou da entrada");
        a.assertValueEqual(itens.getStackInSlot(MaquinaProcessoBE.ENTRADA).getCount(), 3, "minério na entrada");
        a.succeed();
    }

    /** Entrada ocupada por outro item: o clique com minério não põe nada e devolve a interação ao padrão (abre a tela). */
    @GameTest(template = "piso_3x3")
    public static void cliqueQueNaoEntraAbreATela(GameTestHelper a) {
        var be = fornalha(a, new ItemStack(Items.SAND));
        var jogador = a.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        ItemStack mao = new ItemStack(Items.RAW_IRON, 5);
        jogador.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, mao);
        BlockPos abs = a.absolutePos(FORNALHA);
        var alvo = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(abs), Direction.UP, abs, false);
        var resultado = a.getLevel().getBlockState(abs).useItemOn(mao, a.getLevel(), jogador, net.minecraft.world.InteractionHand.MAIN_HAND, alvo);
        a.assertValueEqual(resultado, net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION, "resultado do clique");
        a.assertValueEqual(jogador.getMainHandItem().getCount(), 5, "minério na mão");
        a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.ENTRADA).is(Items.SAND), "a entrada mudou");
        a.succeed();
    }

    /** Trocar o item da entrada no meio zera o progresso; o funil pondo mais do mesmo item não zera. */
    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void trocarAEntradaZeraOProgresso(GameTestHelper a) {
        var be = fornalha(a, new ItemStack(Items.RAW_IRON));
        vaporNaFaixa(a);
        a.startSequence()
                .thenWaitUntil(() -> a.assertTrue(be.progresso() >= 10, "ainda sem progresso"))
                .thenExecute(() -> {
                    int antes = be.progresso();
                    be.itens().insertItem(MaquinaProcessoBE.ENTRADA, new ItemStack(Items.RAW_IRON), false);
                    a.assertValueEqual(be.progresso(), antes, "mais do mesmo item zerou o progresso");
                    ((net.neoforged.neoforge.items.IItemHandlerModifiable) be.itensDaTela())
                            .setStackInSlot(MaquinaProcessoBE.ENTRADA, new ItemStack(Items.RAW_GOLD));
                    a.assertValueEqual(be.progresso(), 0, "progresso depois de trocar o item");
                })
                .thenSucceed();
    }

    /** Ferro bruto dá 0,7: o primeiro não solta orbe, o segundo solta 1 e sobra 0,4, que sobrevive a salvar e carregar. */
    @GameTest(template = "piso_3x3", timeoutTicks = 400)
    public static void fornalhaAcumulaXpFracionado(GameTestHelper a) {
        var be = fornalha(a, new ItemStack(Items.RAW_IRON, 2));
        vaporNaFaixa(a);
        var caixa = new net.minecraft.world.phys.AABB(a.absolutePos(FORNALHA)).inflate(2);
        java.util.function.IntSupplier xp = () -> a.getLevel().getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, caixa)
                .stream().mapToInt(net.minecraft.world.entity.ExperienceOrb::getValue).sum();
        a.startSequence()
                .thenWaitUntil(() -> a.assertValueEqual(be.itens().getStackInSlot(MaquinaProcessoBE.SAIDA).getCount(), 1, "lingotes"))
                .thenExecute(() -> {
                    a.assertValueEqual(xp.getAsInt(), 0, "orbe depois do primeiro ferro");
                    a.assertTrue(Math.abs(be.experienciaGuardada() - 0.7f) < 1e-4, "fração guardada: " + be.experienciaGuardada());
                })
                .thenWaitUntil(() -> a.assertValueEqual(be.itens().getStackInSlot(MaquinaProcessoBE.SAIDA).getCount(), 2, "lingotes"))
                .thenExecute(() -> {
                    a.assertValueEqual(xp.getAsInt(), 1, "orbe depois do segundo ferro");
                    a.assertTrue(Math.abs(be.experienciaGuardada() - 0.4f) < 1e-4, "fração guardada: " + be.experienciaGuardada());
                    var registros = a.getLevel().registryAccess();
                    var tag = be.saveWithoutMetadata(registros);
                    be.loadWithComponents(new net.minecraft.nbt.CompoundTag(), registros);
                    a.assertTrue(be.experienciaGuardada() == 0, "carregar vazio devia zerar");
                    be.loadWithComponents(tag, registros);
                    a.assertTrue(Math.abs(be.experienciaGuardada() - 0.4f) < 1e-4, "fração depois de carregar: " + be.experienciaGuardada());
                })
                .thenSucceed();
    }

    /** Saída cheia: não começa outro item nem gasta vapor. */
    @GameTest(template = "piso_3x3", timeoutTicks = 40)
    public static void fornalhaComSaidaCheiaNaoComeca(GameTestHelper a) {
        var be = fornalha(a, new ItemStack(Items.RAW_IRON));
        ((net.neoforged.neoforge.items.IItemHandlerModifiable) be.itensDaTela()).setStackInSlot(MaquinaProcessoBE.SAIDA, new ItemStack(Items.IRON_INGOT, 64));
        rede(a, 1, 1, 1).adicionar(10);
        a.runAfterDelay(20, () -> {
            a.assertValueEqual(be.progresso(), 0, "progresso com a saída cheia");
            a.assertValueEqual(rede(a, 1, 1, 1).vapor(), 10.0, "vapor gasto com a saída cheia");
            a.assertBlockProperty(FORNALHA, EstadoMaquina.PROPRIEDADE, EstadoMaquina.PARADA);
            a.succeed();
        });
    }

    /** No estouro a fornalha quebra e solta a entrada, a saída e o próprio bloco. */
    @GameTest(template = "piso_3x3", timeoutTicks = 40)
    public static void fornalhaEstouraESoltaOsItens(GameTestHelper a) {
        var be = fornalha(a, new ItemStack(Items.RAW_IRON, 3));
        ((net.neoforged.neoforge.items.IItemHandlerModifiable) be.itensDaTela()).setStackInSlot(MaquinaProcessoBE.SAIDA, new ItemStack(Items.IRON_INGOT, 5));
        rede(a, 1, 1, 1).adicionar(30); // volume 2: pressão 15, acima do estouro (12)
        var caixa = new net.minecraft.world.phys.AABB(a.absolutePos(FORNALHA)).inflate(3);
        a.succeedWhen(() -> {
            a.assertBlockNotPresent(Maquinas.FORNALHA.get(), FORNALHA);
            var itens = a.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, caixa);
            java.util.function.ToIntFunction<net.minecraft.world.item.Item> conta = item -> itens.stream()
                    .filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
            a.assertValueEqual(conta.applyAsInt(Items.RAW_IRON), 3, "minério solto");
            a.assertValueEqual(conta.applyAsInt(Items.IRON_INGOT), 5, "lingotes soltos");
            a.assertValueEqual(conta.applyAsInt(Maquinas.FORNALHA.get().asItem()), 1, "a própria fornalha");
        });
    }

    private static final String LOTE_RECEITAS = "vaporescama_receitas";
    private static java.util.List<net.minecraft.world.item.crafting.RecipeHolder<?>> receitasAntes;

    @AfterBatch(batch = LOTE_RECEITAS)
    public static void restaurarReceitas(ServerLevel nivel) {
        if (receitasAntes != null) {
            nivel.getRecipeManager().replaceRecipes(receitasAntes);
        }
    }

    /** A receita do item some (/reload de um pacote de dados): a fornalha nota, zera o progresso e para. */
    @GameTest(template = "piso_3x3", timeoutTicks = 200, batch = LOTE_RECEITAS)
    public static void receitaRemovidaZeraOProgresso(GameTestHelper a) {
        var be = fornalha(a, new ItemStack(Items.RAW_IRON));
        vaporNaFaixa(a);
        var receitas = a.getLevel().getRecipeManager();
        a.startSequence()
                .thenWaitUntil(() -> a.assertTrue(be.progresso() >= 10, "ainda sem progresso"))
                .thenExecute(() -> {
                    receitasAntes = java.util.List.copyOf(receitas.getRecipes());
                    var id = receitas.getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMELTING,
                            new net.minecraft.world.item.crafting.SingleRecipeInput(new ItemStack(Items.RAW_IRON)), a.getLevel()).orElseThrow().id();
                    receitas.replaceRecipes(receitasAntes.stream().filter(h -> !h.id().equals(id)).toList());
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    a.assertValueEqual(be.progresso(), 0, "progresso depois de a receita sumir");
                    a.assertBlockProperty(FORNALHA, EstadoMaquina.PROPRIEDADE, EstadoMaquina.PARADA);
                })
                .thenSucceed();
    }

    private static final String LOTE_DADOS_TANQUE = "vaporescama_dados_tanque";

    @AfterBatch(batch = LOTE_DADOS_TANQUE)
    public static void restaurarDadosTanque(ServerLevel nivel) {
        DadosMaquinas.carregar(arquivosDoMod(nivel));
    }

    /** Nova carga com outro volume de tanque (como o /reload): o tanque já posto ganha o volume novo, com o vapor mantido. */
    @GameTest(template = "piso_3x3", batch = LOTE_DADOS_TANQUE)
    public static void tanqueGanhaVolumeNovoNoReload(GameTestHelper a) {
        a.setBlock(0, 1, 1, Maquinas.TUBO.get());
        a.setBlock(1, 1, 1, Maquinas.TANQUE.get());
        rede(a, 0, 1, 1).adicionar(17);
        var arquivos = arquivosDoMod(a.getLevel());
        var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "tanque_vapor");
        var tanque = arquivos.get(id).getAsJsonObject().deepCopy();
        double novo = tanque.get("volume").getAsDouble() * 2;
        tanque.addProperty("volume", novo);
        arquivos.put(id, tanque);
        DadosMaquinas.carregar(arquivos);
        a.assertTrue(Math.abs(rede(a, 0, 1, 1).volume() - (volume("tubo") + novo)) < 1e-9, "volume depois da carga: " + rede(a, 0, 1, 1).volume());
        a.assertValueEqual(rede(a, 0, 1, 1).vapor(), 17.0, "vapor depois da carga");
        a.succeed();
    }

    // ---- PLAN-0022: teto do tubo. Lote próprio: o tick do teto é de todas as redes do nível. ----

    private static final String LOTE_TETO = "vaporescama_teto";

    /** Repõe o vapor da rede em {@code pos} até a pressão dada, a cada tick (a rede vaza e o teste segura a pressão). */
    private static void segurarPressao(GameTestHelper a, BlockPos pos, double pressao) {
        a.onEachTick(() -> {
            RedeVapor r = rede(a, pos.getX(), pos.getY(), pos.getZ());
            if (r != null) {
                r.adicionar(pressao * r.volume() - r.vapor());
            }
        });
    }

    private static int itensNoChao(GameTestHelper a, BlockPos pos, net.minecraft.world.item.Item item) {
        var area = new net.minecraft.world.phys.AABB(a.absolutePos(pos)).inflate(3);
        return a.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area).stream()
                .filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
    }

    /**
     * Tubos comuns a 20 (teto 15): depois de {@code ticks_estouro} ticks seguidos acima, um tubo quebra e cai como item,
     * e o manômetro do outro lado sai da rede da fonte (o tanque faz de caldeira: não estoura).
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 200, batch = LOTE_TETO)
    public static void tuboComumEstouraAcimaDoTeto(GameTestHelper a) {
        BlockPos fonte = new BlockPos(0, 1, 1), tubo = new BlockPos(1, 1, 1), fim = new BlockPos(2, 1, 1);
        a.setBlock(fonte, Maquinas.TANQUE.get());
        a.setBlock(tubo, Maquinas.TUBO.get());
        a.setBlock(fim, Maquinas.MANOMETRO.get());
        int ticks = DadosMaquinas.de("tubo", DadosMaquinas.Tubo.class).orElseThrow().ticksEstouro();
        long inicio = a.getTick();
        segurarPressao(a, fonte, 20);
        a.succeedWhen(() -> {
            a.assertBlockNotPresent(Maquinas.TUBO.get(), tubo);
            a.assertTrue(a.getTick() - inicio >= ticks - 1, "estourou cedo: " + (a.getTick() - inicio) + " ticks");
            a.assertValueEqual(itensNoChao(a, tubo, Maquinas.TUBO.get().asItem()), 1, "tubos no chão");
            a.assertTrue(rede(a, 0, 1, 1) != rede(a, 2, 1, 1), "o manômetro continua na rede da fonte");
        });
    }

    /** Tubo reforçado (teto 33) a 30: o dobro do prazo de estouro sem quebrar nada. */
    @GameTest(template = "piso_3x3", timeoutTicks = 260, batch = LOTE_TETO)
    public static void tuboReforcadoAguentaATrinta(GameTestHelper a) {
        BlockPos fonte = new BlockPos(0, 1, 1), tubo = new BlockPos(1, 1, 1);
        a.setBlock(fonte, Maquinas.TANQUE.get());
        a.setBlock(tubo, Maquinas.TUBO_REFORCADO.get());
        a.setBlock(2, 1, 1, Maquinas.MANOMETRO.get());
        segurarPressao(a, fonte, 30);
        int ticks = DadosMaquinas.de("tubo_reforcado", DadosMaquinas.Tubo.class).orElseThrow().ticksEstouro();
        a.runAfterDelay(2 * ticks + 10, () -> {
            a.assertBlockPresent(Maquinas.TUBO_REFORCADO.get(), tubo);
            a.assertTrue(rede(a, 0, 1, 1) == rede(a, 2, 1, 1), "a rede reforçada se partiu");
            a.succeed();
        });
    }

    /**
     * O {@code pressao_extra} do Engenheiro não vale no tubo (PLAN-0017): tubo comum posto por um Engenheiro no 10, a
     * 16, vaza e chia como qualquer outro.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 40, batch = LOTE_TETO)
    public static void perkNaoValeNoTubo(GameTestHelper a) {
        var eng = TestesRpg.comClasse(a, 0.5, 0.5, "engenheiro");
        a.assertTrue(io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.perk(eng, "pressao_extra") >= 1, "o Engenheiro sem pressao_extra");
        BlockPos tubo = new BlockPos(1, 2, 1);
        a.setBlock(1, 1, 1, Blocks.STONE);
        TestesRpg.colocar(a, eng, new ItemStack(Maquinas.TUBO.get()), new BlockPos(1, 1, 1));
        a.assertBlockPresent(Maquinas.TUBO.get(), tubo);
        a.setBlock(2, 2, 1, Maquinas.MANOMETRO.get());
        RedeVapor r = rede(a, 1, 2, 1);
        r.adicionar(16 * r.volume());
        double antes = r.vapor();
        int desde = TestesMonstros.SONS.size();
        Vec3 onde = Vec3.atCenterOf(a.absolutePos(tubo));
        a.succeedWhen(() -> {
            a.assertTrue(rede(a, 1, 2, 1).vapor() < antes, "o tubo do Engenheiro não vazou a 16");
            a.assertTrue(TestesMonstros.SONS.subList(desde, TestesMonstros.SONS.size()).stream()
                    .anyMatch(o -> o.som() == Sons.VALVULA.get() && o.onde().distanceTo(onde) < 0.5), "o tubo não chiou");
        });
    }

    private static final String LOTE_DADOS_TUBO = "vaporescama_dados_tubo";

    @AfterBatch(batch = LOTE_DADOS_TUBO)
    public static void restaurarDadosTubo(ServerLevel nivel) {
        DadosMaquinas.carregar(arquivosDoMod(nivel));
    }

    /** /reload com o teto do tubo em 20: a rede a 18, que vazava, para de vazar sem trocar bloco; a 21, vaza. */
    @GameTest(template = "piso_3x3", timeoutTicks = 40, batch = LOTE_DADOS_TUBO)
    public static void reloadMudaOTetoDoTubo(GameTestHelper a) {
        a.setBlock(0, 1, 1, Maquinas.TANQUE.get());
        a.setBlock(1, 1, 1, Maquinas.TUBO.get());
        RedeVapor r = rede(a, 1, 1, 1);
        r.adicionar(18 * r.volume());
        double[] vapor = {r.vapor()};
        a.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    a.assertTrue(rede(a, 1, 1, 1).vapor() < vapor[0], "a 18 com teto 15 não vazou");
                    var arquivos = arquivosDoMod(a.getLevel());
                    var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "tubo");
                    var tubo = arquivos.get(id).getAsJsonObject().deepCopy();
                    tubo.addProperty("teto", 20);
                    arquivos.put(id, tubo);
                    DadosMaquinas.carregar(arquivos);
                    vapor[0] = rede(a, 1, 1, 1).vapor();
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    a.assertValueEqual(rede(a, 1, 1, 1).vapor(), vapor[0], "vapor com teto 20");
                    RedeVapor rr = rede(a, 1, 1, 1);
                    rr.adicionar(21 * rr.volume() - rr.vapor()); // acima do teto novo volta a vazar: o teto é 20, não "nenhum"
                    vapor[0] = rr.vapor();
                })
                .thenIdle(2)
                .thenExecute(() -> a.assertTrue(rede(a, 1, 1, 1).vapor() < vapor[0], "a 21 com teto 20 não vazou"))
                .thenSucceed();
    }

    // ---- PLAN-0022, Fase 2: válvula e manômetro reforçados ----

    /** A válvula reforçada (limite 23) fica fechada a 20 e abre a 24, voltando ao limite. */
    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void valvulaReforcadaAbreSoAcimaDoLimite(GameTestHelper a) {
        BlockPos valvula = new BlockPos(1, 1, 1);
        a.setBlock(valvula, Maquinas.VALVULA_REFORCADA.get());
        a.setBlock(0, 1, 1, Maquinas.TUBO_REFORCADO.get());
        RedeVapor r = rede(a, 1, 1, 1);
        r.adicionar(20 * r.volume());
        double limite = DadosMaquinas.de("valvula_reforcada", DadosMaquinas.Valvula.class).orElseThrow().limite();
        a.startSequence()
                .thenIdle(15)
                .thenExecute(() -> {
                    a.assertBlockProperty(valvula, io.github.dyegotkrd.vaporescama.maquina.ValvulaBlock.ABERTA, false);
                    a.assertValueEqual(rede(a, 1, 1, 1).pressao(), 20.0, "pressão a 20 com a válvula reforçada");
                    rede(a, 1, 1, 1).adicionar(4 * rede(a, 1, 1, 1).volume());
                })
                .thenWaitUntil(() -> a.assertTrue(rede(a, 1, 1, 1).pressao() <= limite + 1e-9, "a válvula reforçada não aliviou a 24"))
                .thenExecute(() -> a.assertBlockProperty(valvula, io.github.dyegotkrd.vaporescama.maquina.ValvulaBlock.ABERTA, true))
                .thenSucceed();
    }

    /** A 20, quem não vê o número lê "na faixa" no manômetro reforçado (16 a 24) e "acima" no do tier 1 (2 a 9). */
    @GameTest(template = "piso_9x9")
    public static void manometroReforcadoLeAFaixaMedia(GameTestHelper a) {
        var comum = Jogadores.sobrevivencia(a, 4.5, 8.5);
        a.setBlock(1, 1, 1, Maquinas.MANOMETRO_REFORCADO.get());
        a.setBlock(7, 1, 7, Maquinas.MANOMETRO.get());
        for (int[] c : new int[][] {{1, 1}, {7, 7}}) {
            ((io.github.dyegotkrd.vaporescama.maquina.ComDono) a.getBlockEntity(new BlockPos(c[0], 1, c[1]))).definirDono(comum);
            RedeVapor r = rede(a, c[0], 1, c[1]);
            r.adicionar(20 * r.volume());
        }
        java.util.function.Function<BlockPos, String> chave = p -> ((net.minecraft.network.chat.contents.TranslatableContents)
                io.github.dyegotkrd.vaporescama.maquina.ManometroBlock.leitura(a.getLevel(), a.absolutePos(p), comum).getContents()).getKey();
        a.assertValueEqual(chave.apply(new BlockPos(1, 1, 1)), "vaporescama.manometro.faixa.ok", "manômetro reforçado a 20");
        a.assertValueEqual(chave.apply(new BlockPos(7, 1, 7)), "vaporescama.manometro.faixa.alta", "manômetro do tier 1 a 20");
        a.succeed();
    }

    // ---- PLAN-0022, Fase 3: redutor ----

    /** Pressão da rede em {@code pos}; NaN sem rede (máquina estourada), para o teste falhar em vez de derrubar o servidor. */
    private static double pressaoOuNaN(GameTestHelper a, BlockPos pos) {
        RedeVapor r = rede(a, pos.getX(), pos.getY(), pos.getZ());
        return r == null ? Double.NaN : r.pressao();
    }

    private static void redutor(GameTestHelper a, BlockPos pos, Direction frente) {
        a.setBlock(pos, Maquinas.REDUTOR.get().defaultBlockState().setValue(io.github.dyegotkrd.vaporescama.maquina.RedutorBlock.FRENTE, frente));
    }

    /**
     * Rede reforçada a 20 → redutor → triturador comum (faixa 2 a 9, estouro 12): o lado fraco chega a 8 e nunca passa,
     * o triturador trabalha e o redutor separa as redes.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void redutorEntregaASaidaAoTrituradorComum(GameTestHelper a) {
        BlockPos forte = new BlockPos(0, 1, 1), triturador = new BlockPos(2, 1, 1);
        a.setBlock(forte, Maquinas.TUBO_REFORCADO.get());
        redutor(a, new BlockPos(1, 1, 1), Direction.EAST);
        a.setBlock(triturador, Maquinas.TRITURADOR.get());
        TrituradorBE be = a.getBlockEntity(triturador);
        a.assertTrue(rede(a, 0, 1, 1) != rede(a, 2, 1, 1), "o redutor juntou as redes");
        double saida = DadosMaquinas.de("redutor", DadosMaquinas.Redutor.class).orElseThrow().saida();
        segurarPressao(a, forte, 20);
        a.onEachTick(() -> {
            RedeVapor fraca = rede(a, 2, 1, 1); // nula se o triturador estourou
            a.assertTrue(fraca != null && fraca.pressao() <= saida + 1e-9, "o lado fraco passou da saída: " + (fraca == null ? "estourou" : fraca.pressao()));
        });
        // Primeiro sem consumo: o lado fraco chega à saída e fica nela; depois o triturador trabalha com ela.
        a.startSequence()
                .thenWaitUntil(() -> a.assertValueEqual(pressaoOuNaN(a, triturador), saida, "pressão do lado fraco"))
                .thenIdle(20)
                .thenExecute(() -> {
                    a.assertValueEqual(pressaoOuNaN(a, triturador), saida, "pressão do lado fraco depois de 20 ticks");
                    be.itens().insertItem(TrituradorBE.ENTRADA, new ItemStack(Items.COBBLESTONE, 64), false);
                })
                .thenWaitUntil(() -> a.assertBlockProperty(triturador, EstadoMaquina.PROPRIEDADE, EstadoMaquina.FUNCIONANDO))
                .thenSucceed();
    }

    /** Ao contrário (frente para a rede forte): nada passa, o triturador fica parado. */
    @GameTest(template = "piso_3x3", timeoutTicks = 40)
    public static void redutorNaoPassaAoContrario(GameTestHelper a) {
        BlockPos forte = new BlockPos(0, 1, 1);
        a.setBlock(forte, Maquinas.TUBO_REFORCADO.get());
        redutor(a, new BlockPos(1, 1, 1), Direction.WEST);
        a.setBlock(2, 1, 1, Maquinas.TRITURADOR.get());
        segurarPressao(a, forte, 20);
        a.runAfterDelay(30, () -> {
            a.assertValueEqual(rede(a, 2, 1, 1).vapor(), 0.0, "vapor do lado das costas");
            a.succeed();
        });
    }

    // ---- PLAN-0022, Fase 4: caldeira média e coração de pressão ----

    /** Caldeira média acesa, em rede reforçada com a válvula reforçada: passa de 16, que a caldeira do tier 1 não alcança. */
    @GameTest(template = "piso_3x3", timeoutTicks = 400)
    public static void caldeiraMediaPassaDe16(GameTestHelper a) {
        a.setBlock(0, 1, 1, Maquinas.CALDEIRA_MEDIA.get());
        a.setBlock(1, 1, 1, Maquinas.TUBO_REFORCADO.get());
        a.setBlock(2, 1, 1, Maquinas.VALVULA_REFORCADA.get());
        CaldeiraBE be = a.getBlockEntity(new BlockPos(0, 1, 1));
        be.itens().insertItem(0, new ItemStack(Items.COAL, 8), false);
        a.succeedWhen(() -> {
            a.assertTrue(pressaoOuNaN(a, new BlockPos(1, 1, 1)) > 16, "pressão não passou de 16: " + pressaoOuNaN(a, new BlockPos(1, 1, 1)));
            a.assertBlockProperty(new BlockPos(0, 1, 1), EstadoMaquina.PROPRIEDADE, EstadoMaquina.FUNCIONANDO);
        });
    }

    /** Caldeira média acima do estouro (30): some e devolve só o coração de pressão, nenhuma glândula. */
    @GameTest(template = "piso_3x3", timeoutTicks = 40, batch = LOTE_DESLIGADA)
    public static void estouroDaCaldeiraMediaDevolveOCoracao(GameTestHelper a) {
        BlockPos pos = new BlockPos(1, 1, 1);
        a.setBlock(pos, Maquinas.CALDEIRA_MEDIA.get());
        CaldeiraBE be = a.getBlockEntity(pos);
        be.itens().insertItem(0, new ItemStack(Items.COAL, 8), false);
        RedeVapor r = rede(a, 1, 1, 1);
        r.adicionar(31 * r.volume());
        int esperados = DadosMaquinas.de("caldeira_media", DadosMaquinas.Caldeira.class).orElseThrow().glandulasEstouro();
        a.succeedWhen(() -> {
            a.assertBlockNotPresent(Maquinas.CALDEIRA_MEDIA.get(), pos);
            a.assertValueEqual(itensNoChao(a, pos, Maquinas.CORACAO_DE_PRESSAO.get()), esperados, "corações no chão");
            a.assertValueEqual(itensNoChao(a, pos, Maquinas.GLANDULA_DE_PRESSAO.get()), 0, "glândulas no chão");
            a.assertValueEqual(itensNoChao(a, pos, Items.COAL) + itensNoChao(a, pos, Maquinas.CALDEIRA_MEDIA.get().asItem()), 0, "carvão ou caldeira no chão");
        });
    }

    // ---- PLAN-0022, Fase 5: triturador médio e fornalha média ----

    /** Triturador médio a 9 (a máxima do tier 1): abaixo da mínima 16, fica parado e não gasta vapor. */
    @GameTest(template = "piso_3x3", timeoutTicks = 40)
    public static void trituradorMedioParaNaBaixaPressao(GameTestHelper a) {
        BlockPos pos = new BlockPos(1, 1, 1);
        a.setBlock(pos, Maquinas.TRITURADOR_MEDIO.get());
        TrituradorBE be = a.getBlockEntity(pos);
        be.itens().insertItem(TrituradorBE.ENTRADA, new ItemStack(Items.RAW_IRON), false);
        RedeVapor r = rede(a, 1, 1, 1);
        r.adicionar(9 * r.volume());
        a.runAfterDelay(20, () -> {
            a.assertValueEqual(be.progresso(), 0, "progresso a 9");
            a.assertValueEqual(rede(a, 1, 1, 1).pressao(), 9.0, "pressão a 9");
            a.assertBlockProperty(pos, EstadoMaquina.PROPRIEDADE, EstadoMaquina.PARADA);
            a.succeed();
        });
    }

    /**
     * Triturador médio a 20 com ferro bruto: pronto em {@code duracao} (50) ticks de trabalho, gastando
     * {@code consumo × duracao} (75) de vapor, contra 100 ticks e 100 de vapor do comum.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void trituradorMedioNaFaixaTrituraNoDobro(GameTestHelper a) {
        BlockPos pos = new BlockPos(1, 1, 1);
        a.setBlock(pos, Maquinas.TRITURADOR_MEDIO.get());
        TrituradorBE be = a.getBlockEntity(pos);
        var d = DadosMaquinas.de("triturador_medio", DadosMaquinas.Triturador.class).orElseThrow();
        var comum = DadosMaquinas.de("triturador", DadosMaquinas.Triturador.class).orElseThrow();
        a.assertTrue(d.duracao() * 2 == comum.duracao(), "o médio não é o dobro do comum no JSON: o teste não prova a regra");
        RedeVapor r = rede(a, 1, 1, 1);
        r.adicionar(20 * r.volume());
        double[] gasto = {0};
        int[] ticks = {0};
        a.onEachTick(() -> { // repõe a 20 e soma o que o triturador tirou desde o último tick
            RedeVapor rr = rede(a, 1, 1, 1);
            a.assertTrue(rr != null, "o triturador médio estourou a 20");
            double falta = 20 * rr.volume() - rr.vapor();
            if (falta > 1e-9) {
                gasto[0] += falta;
                ticks[0]++;
            }
            rr.adicionar(falta);
        });
        be.itens().insertItem(TrituradorBE.ENTRADA, new ItemStack(Items.RAW_IRON), false);
        a.succeedWhen(() -> {
            a.assertFalse(be.itens().getStackInSlot(TrituradorBE.SAIDA).isEmpty(), "ainda triturando");
            // O que o triturador tirou depois da última reposição (se o tick dele veio depois do onEachTick) também conta.
            RedeVapor rr = rede(a, 1, 1, 1);
            a.assertTrue(rr != null, "o triturador médio estourou a 20");
            double falta = 20 * rr.volume() - rr.vapor();
            int total = ticks[0] + (falta > 1e-9 ? 1 : 0);
            a.assertValueEqual(total, d.duracao(), "ticks de trabalho do triturador médio");
            a.assertTrue(Math.abs(gasto[0] + Math.max(0, falta) - d.consumo() * d.duracao()) < 1e-6, "vapor gasto: " + (gasto[0] + Math.max(0, falta)));
        });
    }

    /** Fornalha média a 20: funde e é mais rápida que a comum (fator de velocidade do JSON). */
    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void fornalhaMediaFundeNaFaixa(GameTestHelper a) {
        BlockPos pos = new BlockPos(1, 1, 1);
        a.setBlock(pos, Maquinas.FORNALHA_MEDIA.get());
        io.github.dyegotkrd.vaporescama.maquina.FornalhaBE be = a.getBlockEntity(pos);
        var d = DadosMaquinas.de("fornalha_media", DadosMaquinas.Fornalha.class).orElseThrow();
        segurarPressao(a, pos, 20);
        int[] ticks = {0};
        a.onEachTick(() -> {
            if (be.progresso() > 0) {
                ticks[0]++;
            }
        });
        be.itens().insertItem(MaquinaProcessoBE.ENTRADA, new ItemStack(Items.RAW_IRON), false);
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.SAIDA).is(Items.IRON_INGOT), "sem lingote");
            int esperado = (int) Math.round(200 / d.fatorVelocidade()); // fundição do ferro bruto: 200 ticks no jogo
            a.assertTrue(ticks[0] <= esperado, "a fornalha média levou " + ticks[0] + " ticks; esperado até " + esperado);
        });
    }

    /**
     * O {@code pressao_extra} do Engenheiro vale na máquina média (PLAN-0017): a 31, o triturador médio dele fica
     * (estouro 30 + 3) e o sem dono estoura (30).
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 60, batch = LOTE_DESLIGADA)
    public static void trituradorMedioDoEngenheiroAguenta31(GameTestHelper a) {
        var eng = TestesRpg.comClasse(a, 0.5, 8.5, "engenheiro");
        a.assertTrue(io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.perk(eng, "pressao_extra") >= 1.5, "o Engenheiro sem pressao_extra");
        BlockPos doEng = new BlockPos(2, 1, 4), semDono = new BlockPos(6, 1, 4);
        a.setBlock(doEng, Maquinas.TRITURADOR_MEDIO.get());
        a.setBlock(semDono, Maquinas.TRITURADOR_MEDIO.get());
        ((io.github.dyegotkrd.vaporescama.maquina.ComDono) a.getBlockEntity(doEng)).definirDono(eng);
        for (BlockPos p : List.of(doEng, semDono)) {
            RedeVapor r = rede(a, p.getX(), p.getY(), p.getZ());
            r.adicionar(31 * r.volume());
        }
        a.startSequence()
                .thenWaitUntil(() -> a.assertBlockNotPresent(Maquinas.TRITURADOR_MEDIO.get(), semDono))
                .thenIdle(10)
                .thenExecute(() -> a.assertBlockPresent(Maquinas.TRITURADOR_MEDIO.get(), doEng))
                .thenSucceed();
    }
}
