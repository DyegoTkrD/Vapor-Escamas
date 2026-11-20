package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamentos;
import io.github.dyegotkrd.vaporescama.forja.ForjaBE;
import io.github.dyegotkrd.vaporescama.forja.ReceitaForja;
import io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.MenuMaquina;
import io.github.dyegotkrd.vaporescama.mundo.Minerios;
import io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador;
import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.GerenciadorRedes;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.List;

/** Forja a vapor (PLAN-0041, seção 6 do plano): molde + lingotes → parte, na faixa média. */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesForja {
    private TestesForja() {}

    static final BlockPos FORJA = new BlockPos(1, 1, 1);

    private static RedeVapor rede(GameTestHelper a) {
        return GerenciadorRedes.de(a.getLevel()).rede(a.absolutePos(FORJA));
    }

    private static DadosMaquinas.Forja dados() {
        return DadosMaquinas.de("forja_a_vapor", DadosMaquinas.Forja.class).orElseThrow();
    }

    private static Item prata() {
        return Minerios.PRATA_LUNAR.lingote().get();
    }

    private static ForjaBE forja(GameTestHelper a, ItemStack molde, ItemStack lingote) {
        a.setBlock(FORJA, Maquinas.FORJA.get());
        ForjaBE be = a.getBlockEntity(FORJA);
        var tela = (IItemHandlerModifiable) be.itensDaTela();
        tela.setStackInSlot(ForjaBE.MOLDE, molde);
        tela.setStackInSlot(ForjaBE.LINGOTE, lingote);
        return be;
    }

    private static ItemStack molde(Item m) {
        return new ItemStack(m);
    }

    /** Repõe o vapor até a pressão pedida a cada tick (no meio da faixa média: 20). */
    private static void pressao(GameTestHelper a, double p) {
        Runnable repor = () -> {
            var r = rede(a);
            if (r != null) r.adicionar(p * r.volume() - r.vapor());
        };
        repor.run();
        a.onEachTick(repor);
    }

    private static double meioDaFaixa() {
        return (dados().faixa().minima() + dados().faixa().maxima()) / 2;
    }

    /** Pressão posta uma vez: depois de 30 ticks, sem progresso, sem lingote gasto e sem vapor gasto. */
    private static void naoComeca(GameTestHelper a, ForjaBE be, double p, String caso) {
        rede(a).adicionar(p * rede(a).volume() - rede(a).vapor());
        double vapor = rede(a).vapor();
        int lingotes = be.itens().getStackInSlot(ForjaBE.LINGOTE).getCount();
        a.runAfterDelay(30, () -> {
            a.assertValueEqual(be.progresso(), 0.0, "progresso com " + caso);
            a.assertValueEqual(be.itens().getStackInSlot(ForjaBE.LINGOTE).getCount(), lingotes, "lingotes gastos com " + caso);
            a.assertTrue(Math.abs(rede(a).vapor() - vapor) < 1e-9, "gastou vapor com " + caso + ": " + vapor + " → " + rede(a).vapor());
            a.succeed();
        });
    }

    /** (1) Molde de chassi + 4 pratas a 20: o chassi de prata lunar na saída, 0 pratas e o molde no lugar. */
    @GameTest(template = "piso_3x3", timeoutTicks = 400)
    public static void forjaOChassi(GameTestHelper a) {
        ForjaBE be = forja(a, molde(Equipamentos.MOLDE_DE_CHASSI.get()), new ItemStack(prata(), 4));
        pressao(a, meioDaFaixa());
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(ForjaBE.SAIDA).is(Equipamentos.CHASSI_DE_PRATA_LUNAR.get()), "saída: " + be.itens().getStackInSlot(ForjaBE.SAIDA));
            a.assertTrue(be.itens().getStackInSlot(ForjaBE.LINGOTE).isEmpty(), "sobrou lingote: " + be.itens().getStackInSlot(ForjaBE.LINGOTE));
            a.assertTrue(be.itens().getStackInSlot(ForjaBE.MOLDE).is(Equipamentos.MOLDE_DE_CHASSI.get()), "o molde sumiu");
        });
    }

    /** (2) Molde de pomo + 3 pratas: um pomo e sobram 2; com a saída esvaziada pelo funil, faz o segundo e sobra 1. */
    @GameTest(template = "piso_3x3", timeoutTicks = 600)
    public static void sobraLingoteEFazOSegundo(GameTestHelper a) {
        ForjaBE be = forja(a, molde(Equipamentos.MOLDE_DE_POMO.get()), new ItemStack(prata(), 3));
        pressao(a, meioDaFaixa());
        a.startSequence()
                .thenWaitUntil(() -> a.assertTrue(be.itens().getStackInSlot(ForjaBE.SAIDA).is(Equipamentos.POMO_DE_PRATA_LUNAR.get()), "sem o primeiro pomo"))
                .thenExecute(() -> {
                    a.assertValueEqual(be.itens().getStackInSlot(ForjaBE.LINGOTE).getCount(), 2, "pratas depois do primeiro pomo");
                    a.assertTrue(be.itens().extractItem(ForjaBE.SAIDA, 64, false).is(Equipamentos.POMO_DE_PRATA_LUNAR.get()), "o funil não tirou o pomo");
                })
                .thenWaitUntil(() -> a.assertTrue(be.itens().getStackInSlot(ForjaBE.SAIDA).is(Equipamentos.POMO_DE_PRATA_LUNAR.get()), "sem o segundo pomo"))
                .thenExecute(() -> {
                    a.assertValueEqual(be.itens().getStackInSlot(ForjaBE.LINGOTE).getCount(), 1, "pratas depois do segundo pomo");
                    a.assertTrue(be.itens().getStackInSlot(ForjaBE.MOLDE).is(Equipamentos.MOLDE_DE_POMO.get()), "o molde sumiu");
                })
                .thenSucceed();
    }

    /** (3) Molde de chassi + 3 pratas (a receita pede 4): não começa, não gasta vapor. */
    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void lingoteAMenosNaoComeca(GameTestHelper a) {
        naoComeca(a, forja(a, molde(Equipamentos.MOLDE_DE_CHASSI.get()), new ItemStack(prata(), 3)), meioDaFaixa(), "3 pratas");
    }

    /** (4) Saída ocupada: não começa. */
    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void saidaOcupadaNaoComeca(GameTestHelper a) {
        ForjaBE be = forja(a, molde(Equipamentos.MOLDE_DE_CHASSI.get()), new ItemStack(prata(), 4));
        ((IItemHandlerModifiable) be.itensDaTela()).setStackInSlot(ForjaBE.SAIDA, new ItemStack(Equipamentos.POMO_DE_PRATA_LUNAR.get()));
        naoComeca(a, be, meioDaFaixa(), "saída ocupada");
    }

    /** (5) A 9, pressão do tier 1, a forja fica parada: é máquina da faixa média. */
    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void abaixoDaFaixaMediaFicaParada(GameTestHelper a) {
        ForjaBE be = forja(a, molde(Equipamentos.MOLDE_DE_CHASSI.get()), new ItemStack(prata(), 4));
        naoComeca(a, be, 9, "pressão 9");
        a.runAfterDelay(29, () -> a.assertBlockProperty(FORJA, EstadoMaquina.PROPRIEDADE, EstadoMaquina.PARADA));
    }

    /**
     * (6) Funil: por cima, cada item no seu compartimento (como o funil do jogo, compartimento a compartimento); um segundo
     * molde não entra; por baixo sai só a parte, nunca o molde nem o lingote.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 20)
    public static void funilPoeCadaUmNoSeuEtiraSoAParte(GameTestHelper a) {
        ForjaBE be = forja(a, ItemStack.EMPTY, ItemStack.EMPTY);
        var funil = be.itens();
        a.assertTrue(ItemHandlerHelper.insertItem(funil, new ItemStack(prata(), 4), false).isEmpty(), "o funil não pôs as pratas");
        a.assertTrue(ItemHandlerHelper.insertItem(funil, molde(Equipamentos.MOLDE_DE_CHASSI.get()), false).isEmpty(), "o funil não pôs o molde");
        a.assertTrue(funil.getStackInSlot(ForjaBE.MOLDE).is(Equipamentos.MOLDE_DE_CHASSI.get()), "molde fora do lugar: " + funil.getStackInSlot(ForjaBE.MOLDE));
        a.assertValueEqual(funil.getStackInSlot(ForjaBE.LINGOTE).getCount(), 4, "pratas no compartimento do lingote");
        // O mesmo molde: empilharia no compartimento se o molde não fosse de um só por pilha.
        a.assertFalse(ItemHandlerHelper.insertItem(funil, molde(Equipamentos.MOLDE_DE_CHASSI.get()), false).isEmpty(), "um segundo molde entrou");
        a.assertFalse(ItemHandlerHelper.insertItem(funil, molde(Equipamentos.MOLDE_DE_POMO.get()), false).isEmpty(), "um molde de outra forma entrou");
        a.assertTrue(funil.insertItem(ForjaBE.SAIDA, new ItemStack(prata()), false).is(prata()), "o funil pôs na saída");
        a.assertTrue(funil.extractItem(ForjaBE.MOLDE, 1, false).isEmpty(), "o funil tirou o molde");
        a.assertTrue(funil.extractItem(ForjaBE.LINGOTE, 1, false).isEmpty(), "o funil tirou o lingote");
        ((IItemHandlerModifiable) be.itensDaTela()).setStackInSlot(ForjaBE.SAIDA, new ItemStack(Equipamentos.CHASSI_DE_PRATA_LUNAR.get()));
        a.assertTrue(funil.extractItem(ForjaBE.SAIDA, 1, false).is(Equipamentos.CHASSI_DE_PRATA_LUNAR.get()), "o funil não tirou a parte");
        a.succeed();
    }

    /** (7) Acima do estouro a forja quebra e solta o molde, os lingotes e a saída. */
    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void estouroSoltaOsItens(GameTestHelper a) {
        ForjaBE be = forja(a, molde(Equipamentos.MOLDE_DE_CHASSI.get()), new ItemStack(prata(), 3));
        ((IItemHandlerModifiable) be.itensDaTela()).setStackInSlot(ForjaBE.SAIDA, new ItemStack(Equipamentos.POMO_DE_PRATA_LUNAR.get()));
        pressao(a, dados().faixa().estouro() + 1);
        a.succeedWhen(() -> {
            a.assertBlockNotPresent(Maquinas.FORJA.get(), FORJA);
            var soltos = a.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(a.absolutePos(FORJA)).inflate(3)).stream().map(e -> e.getItem()).toList();
            java.util.function.ToIntFunction<Item> conta = i -> soltos.stream().filter(s -> s.is(i)).mapToInt(ItemStack::getCount).sum();
            a.assertValueEqual(conta.applyAsInt(Equipamentos.MOLDE_DE_CHASSI.get()), 1, "molde solto");
            a.assertValueEqual(conta.applyAsInt(prata()), 3, "pratas soltas");
            a.assertValueEqual(conta.applyAsInt(Equipamentos.POMO_DE_PRATA_LUNAR.get()), 1, "pomo solto");
        });
    }

    /** (8) Só lingotes: não começa. O compartimento do lingote recusa o graveto, que não é entrada de receita da forja. */
    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void semMoldeNaoComecaEGravetoERecusado(GameTestHelper a) {
        ForjaBE be = forja(a, ItemStack.EMPTY, new ItemStack(prata(), 4));
        a.assertFalse(be.itens().isItemValid(ForjaBE.LINGOTE, new ItemStack(Items.STICK)), "o lingote aceitou graveto");
        a.assertFalse(be.itens().isItemValid(ForjaBE.MOLDE, new ItemStack(prata())), "o molde aceitou prata");
        a.assertFalse(be.itens().isItemValid(ForjaBE.LINGOTE, molde(Equipamentos.MOLDE_DE_CHASSI.get())), "o lingote aceitou molde");
        naoComeca(a, be, meioDaFaixa(), "sem molde");
    }

    /** (9) Tirar o molde no meio: o progresso zera e nada é gasto. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void tirarOMoldeZeraOProgresso(GameTestHelper a) {
        ForjaBE be = forja(a, molde(Equipamentos.MOLDE_DE_CHASSI.get()), new ItemStack(prata(), 4));
        pressao(a, meioDaFaixa());
        a.startSequence()
                .thenWaitUntil(() -> a.assertTrue(be.progresso() >= 10, "ainda sem progresso"))
                .thenExecute(() -> ((IItemHandlerModifiable) be.itensDaTela()).setStackInSlot(ForjaBE.MOLDE, ItemStack.EMPTY))
                .thenIdle(2)
                .thenExecute(() -> {
                    a.assertValueEqual(be.progresso(), 0.0, "progresso sem o molde");
                    a.assertValueEqual(be.itens().getStackInSlot(ForjaBE.LINGOTE).getCount(), 4, "pratas sem o molde");
                    a.assertTrue(be.itens().getStackInSlot(ForjaBE.SAIDA).isEmpty(), "saída sem o molde");
                })
                .thenSucceed();
    }

    /** Fase 1, passo 5: o shift-clique leva o molde ao compartimento do molde e o lingote ao do lingote; nada vai à saída. */
    @GameTest(template = "piso_3x3", timeoutTicks = 20)
    public static void shiftCliquePoeCadaUmNoSeu(GameTestHelper a) {
        ForjaBE be = forja(a, ItemStack.EMPTY, ItemStack.EMPTY);
        var jogador = a.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        jogador.getInventory().setItem(0, new ItemStack(prata(), 5));
        jogador.getInventory().setItem(1, molde(Equipamentos.MOLDE_DE_GUARDA.get()));
        var menu = new MenuMaquina(0, jogador.getInventory(), be, a.absolutePos(FORJA), a.getLevel());
        int barra = menu.slots.size() - 9;
        menu.quickMoveStack(jogador, barra);
        menu.quickMoveStack(jogador, barra + 1);
        a.assertValueEqual(be.itensDaTela().getStackInSlot(ForjaBE.LINGOTE).getCount(), 5, "pratas no lingote");
        a.assertTrue(be.itensDaTela().getStackInSlot(ForjaBE.MOLDE).is(Equipamentos.MOLDE_DE_GUARDA.get()), "molde: " + be.itensDaTela().getStackInSlot(ForjaBE.MOLDE));
        a.assertTrue(be.itensDaTela().getStackInSlot(ForjaBE.SAIDA).isEmpty(), "algo foi à saída");
        // O menu do cliente prevê o clique com os predicados do MenuMaquina.Tipo.FORJA, os mesmos do servidor.
        var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), a.getLevel().registryAccess());
        buf.writeEnum(MenuMaquina.Tipo.FORJA);
        var cliente = MenuMaquina.doCliente(0, jogador.getInventory(), buf);
        a.assertTrue(cliente.slots.get(ForjaBE.MOLDE).mayPlace(molde(Equipamentos.MOLDE_DE_POMO.get())), "o cliente recusou o molde no molde");
        a.assertFalse(cliente.slots.get(ForjaBE.MOLDE).mayPlace(new ItemStack(prata())), "o cliente aceitou prata no molde");
        a.assertTrue(cliente.slots.get(ForjaBE.LINGOTE).mayPlace(new ItemStack(prata())), "o cliente recusou prata no lingote");
        a.assertFalse(cliente.slots.get(ForjaBE.LINGOTE).mayPlace(molde(Equipamentos.MOLDE_DE_POMO.get())), "o cliente aceitou molde no lingote");
        a.succeed();
    }

    /** Fase 3: tirar o chassi da saída dá {@code processado:forja_a_vapor/<parte>} uma vez só. */
    @GameTest(template = "piso_3x3", timeoutTicks = 20)
    public static void tirarAParteDaAChaveUmaVez(GameTestHelper a) {
        ForjaBE be = forja(a, ItemStack.EMPTY, ItemStack.EMPTY);
        var saida = (IItemHandlerModifiable) be.itensDaTela();
        ServerPlayer p = Jogadores.sobrevivencia(a, 0.5, 0.5);
        String chave = "processado:forja_a_vapor/chassi_de_prata_lunar";
        for (int i = 0; i < 2; i++) {
            saida.setStackInSlot(ForjaBE.SAIDA, new ItemStack(Equipamentos.CHASSI_DE_PRATA_LUNAR.get()));
            new MenuMaquina(0, p.getInventory(), be, a.absolutePos(FORJA), a.getLevel()).clicked(ForjaBE.SAIDA, 0, ClickType.QUICK_MOVE, p);
        }
        a.assertValueEqual(ProgressoJogador.de(p).chaves().stream().filter(chave::equals).count(), 1L, "vezes da chave em " + ProgressoJogador.de(p).chaves());
        a.succeed();
    }

    // ------------------------------------------------------------ (10) /reload das receitas, num lote próprio

    private static final String LOTE_RECEITAS = "vaporescama_forja_receitas";
    private static List<RecipeHolder<?>> receitasAntes;

    @AfterBatch(batch = LOTE_RECEITAS)
    public static void restaurarReceitas(ServerLevel nivel) {
        if (receitasAntes != null) {
            nivel.getRecipeManager().replaceRecipes(receitasAntes);
        }
    }

    /** (10) A receita do chassi trocada no meio (o mesmo id, outro resultado): a forja faz o novo, sem mexer no inventário. */
    @GameTest(template = "piso_3x3", timeoutTicks = 600, batch = LOTE_RECEITAS)
    public static void receitaTrocadaValeSemMexerNoInventario(GameTestHelper a) {
        ForjaBE be = forja(a, molde(Equipamentos.MOLDE_DE_CHASSI.get()), new ItemStack(prata(), 4));
        pressao(a, meioDaFaixa());
        var receitas = a.getLevel().getRecipeManager();
        var id = ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "forja/chassi_de_prata_lunar");
        a.startSequence()
                .thenWaitUntil(() -> a.assertTrue(be.progresso() >= 10, "ainda sem progresso"))
                .thenExecute(() -> {
                    receitasAntes = List.copyOf(receitas.getRecipes());
                    var velha = (ReceitaForja) receitas.byKey(id).orElseThrow().value();
                    List<RecipeHolder<?>> novas = new ArrayList<>(receitasAntes.stream().filter(h -> !h.id().equals(id)).toList());
                    novas.add(new RecipeHolder<>(id, new ReceitaForja(velha.molde(), velha.entrada(), velha.quantidade(),
                            new ItemStack(Equipamentos.GUARDA_DE_PRATA_LUNAR.get()))));
                    receitas.replaceRecipes(novas);
                })
                .thenWaitUntil(() -> a.assertFalse(be.itens().getStackInSlot(ForjaBE.SAIDA).isEmpty(), "saída vazia"))
                .thenExecute(() -> a.assertTrue(be.itens().getStackInSlot(ForjaBE.SAIDA).is(Equipamentos.GUARDA_DE_PRATA_LUNAR.get()),
                        "saída depois da troca: " + be.itens().getStackInSlot(ForjaBE.SAIDA)))
                .thenSucceed();
    }
}
