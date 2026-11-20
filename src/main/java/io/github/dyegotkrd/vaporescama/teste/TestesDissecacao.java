package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.dissecacao.BancadaBE;
import io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula;
import io.github.dyegotkrd.vaporescama.dissecacao.ReceitaDissecacao;
import io.github.dyegotkrd.vaporescama.entidade.Caldrax;
import io.github.dyegotkrd.vaporescama.fluido.Gases;
import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina;
import io.github.dyegotkrd.vaporescama.maquina.MaquinaProcessoBE;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.vapor.GerenciadorRedes;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** Bancada de Dissecação, carcaça e primeira glândula (PLAN-0007, Fase 1). */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesDissecacao {
    private TestesDissecacao() {}

    private static final BlockPos BANCADA = new BlockPos(1, 1, 1);

    private static RedeVapor rede(GameTestHelper a) {
        return GerenciadorRedes.de(a.getLevel()).rede(a.absolutePos(BANCADA));
    }

    private static BancadaBE bancada(GameTestHelper a, ItemStack entrada) {
        a.setBlock(BANCADA, Maquinas.BANCADA.get());
        BancadaBE be = a.getBlockEntity(BANCADA);
        be.itens().insertItem(MaquinaProcessoBE.ENTRADA, entrada, false);
        return be;
    }

    private static void vaporNaFaixa(GameTestHelper a) {
        rede(a).adicionar(10); // volume 2: pressão 5, dentro da faixa 2–9
        a.onEachTick(() -> rede(a).adicionar(10 - rede(a).vapor()));
    }

    private static ItemStack carcaca() {
        return new ItemStack(VaporEscama.CARCACA_DE_CALDRAX.get());
    }

    private static List<ItemStack> saidas(BancadaBE be) {
        List<ItemStack> l = new ArrayList<>();
        for (int i = 0; i < BancadaBE.SAIDAS; i++) {
            l.add(be.itens().getStackInSlot(MaquinaProcessoBE.SAIDA + i));
        }
        return l;
    }

    private static int conta(List<ItemStack> pilhas, ItemStack item) {
        return pilhas.stream().filter(p -> ItemStack.isSameItem(p, item)).mapToInt(ItemStack::getCount).sum();
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void bancadaSemVaporNaoDisseca(GameTestHelper a) {
        BancadaBE be = bancada(a, carcaca());
        a.runAfterDelay(40, () -> {
            a.assertValueEqual(be.progresso(), 0, "progresso sem vapor");
            a.assertTrue(saidas(be).stream().allMatch(ItemStack::isEmpty), "saiu algo sem vapor");
            a.assertBlockProperty(BANCADA, EstadoMaquina.PROPRIEDADE, EstadoMaquina.PARADA);
            a.succeed();
        });
    }

    /** Com vapor na faixa, a carcaça vira o que a receita do JSON diz: glândula, escamas e óleo. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void bancadaComVaporDissecaACarcaca(GameTestHelper a) {
        BancadaBE be = bancada(a, carcaca());
        vaporNaFaixa(a);
        ReceitaDissecacao receita = a.getLevel().getRecipeManager()
                .byKey(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "dissecacao/caldrax")).orElseThrow().value() instanceof ReceitaDissecacao r
                ? r : null;
        a.assertTrue(receita != null, "receita da carcaça não carregou");
        a.assertTrue(receita.resultados().stream().anyMatch(r -> r.is(Maquinas.GLANDULA_DE_PRESSAO.get())), "a carcaça não rende a glândula");
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.ENTRADA).isEmpty(), "a carcaça ainda está na entrada");
            for (ItemStack r : receita.resultados()) {
                a.assertValueEqual(conta(saidas(be), r), r.getCount(), r.getItem().toString());
            }
        });
    }

    /** As três saídas ocupadas por outra coisa: o resultado não cabe, nada começa e o vapor fica. */
    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void bancadaComSaidasCheiasNaoComeca(GameTestHelper a) {
        BancadaBE be = bancada(a, carcaca());
        var tela = (net.neoforged.neoforge.items.IItemHandlerModifiable) be.itensDaTela();
        for (int i = 0; i < BancadaBE.SAIDAS; i++) {
            tela.setStackInSlot(MaquinaProcessoBE.SAIDA + i, new ItemStack(Items.STONE, 64));
        }
        rede(a).adicionar(10);
        a.runAfterDelay(20, () -> {
            a.assertValueEqual(be.progresso(), 0, "progresso com as saídas cheias");
            a.assertTrue(Math.abs(rede(a).vapor() - 10) < 1e-9, "gastou vapor sem trabalhar: " + rede(a).vapor());
            a.succeed();
        });
    }

    // ------------------------------------------------------------ tier mínimo, num lote com receitas a mais

    private static final String LOTE_TIER = "vaporescama_dissecacao_tier";
    private static List<RecipeHolder<?>> receitasAntes;

    /** Receita de tier 2 para a carne podre (só ela) e outra de tier 2 para a carcaça, que rende diamante. */
    @BeforeBatch(batch = LOTE_TIER)
    public static void receitasDeTier2(ServerLevel nivel) {
        var receitas = nivel.getRecipeManager();
        receitasAntes = List.copyOf(receitas.getRecipes());
        List<RecipeHolder<?>> novas = new ArrayList<>(receitasAntes);
        novas.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "teste_tier2_carne"),
                new ReceitaDissecacao(Ingredient.of(Items.ROTTEN_FLESH), List.of(new ItemStack(Items.LEATHER)), 2)));
        novas.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "teste_tier2_carcaca"),
                new ReceitaDissecacao(Ingredient.of(VaporEscama.CARCACA_DE_CALDRAX.get()), List.of(new ItemStack(Items.DIAMOND)), 2)));
        receitas.replaceRecipes(novas);
    }

    @AfterBatch(batch = LOTE_TIER)
    public static void restaurarReceitas(ServerLevel nivel) {
        nivel.getRecipeManager().replaceRecipes(receitasAntes);
    }

    /** A bancada de tier 1 ignora a receita de tier 2: a carne podre fica, a carcaça sai pela receita de tier 1. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300, batch = LOTE_TIER)
    public static void receitaDeTier2EIgnorada(GameTestHelper a) {
        BancadaBE be = bancada(a, new ItemStack(Items.ROTTEN_FLESH));
        a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.ENTRADA).is(Items.ROTTEN_FLESH), "a entrada recusou a carne (tem receita, de tier 2)");
        vaporNaFaixa(a);
        a.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    a.assertValueEqual(be.progresso(), 0, "progresso na receita de tier 2");
                    var tela = (net.neoforged.neoforge.items.IItemHandlerModifiable) be.itensDaTela();
                    tela.setStackInSlot(MaquinaProcessoBE.ENTRADA, carcaca());
                })
                .thenWaitUntil(() -> a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.ENTRADA).isEmpty(), "carcaça na entrada"))
                .thenExecute(() -> {
                    a.assertValueEqual(conta(saidas(be), new ItemStack(Items.DIAMOND)), 0, "diamantes da receita de tier 2");
                    a.assertTrue(conta(saidas(be), new ItemStack(Maquinas.GLANDULA_DE_PRESSAO.get())) > 0, "sem a glândula da receita de tier 1");
                })
                .thenSucceed();
    }

    /** PLAN-0030: a do tier 2 faz a receita de tier 2 da carne podre. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300, batch = LOTE_TIER)
    public static void bancadaT2FazReceitaDeTier2(GameTestHelper a) {
        BancadaBE be = bancadaMedia(a, new ItemStack(Items.ROTTEN_FLESH));
        pressao(a, 20);
        a.succeedWhen(() -> a.assertValueEqual(conta(saidas(be), new ItemStack(Items.LEATHER)), 1, "couro da receita de tier 2"));
    }

    /** PLAN-0030: a carcaça tem receita de tier 1 (glândula) e de tier 2 (diamante): a do tier 2 faz a de tier 2. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300, batch = LOTE_TIER)
    public static void bancadaT2EscolheAMaiorTier(GameTestHelper a) {
        BancadaBE be = bancadaMedia(a, carcaca());
        pressao(a, 20);
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.ENTRADA).isEmpty(), "carcaça na entrada");
            a.assertValueEqual(conta(saidas(be), new ItemStack(Items.DIAMOND)), 1, "diamantes da receita de tier 2");
            a.assertValueEqual(conta(saidas(be), new ItemStack(Maquinas.GLANDULA_DE_PRESSAO.get())), 0, "glândulas da receita de tier 1");
        });
    }

    // ------------------------------------------------------------ bancada do tier 2 (PLAN-0030)

    private static final IFluidHandler.FluidAction FAZ = IFluidHandler.FluidAction.EXECUTE;

    private static BancadaBE bancadaMedia(GameTestHelper a, ItemStack entrada) {
        a.setBlock(BANCADA, Maquinas.BANCADA_MEDIA.get());
        BancadaBE be = a.getBlockEntity(BANCADA);
        if (!entrada.isEmpty()) {
            a.assertTrue(be.itens().insertItem(MaquinaProcessoBE.ENTRADA, entrada, false).isEmpty(), "a entrada recusou " + entrada);
        }
        return be;
    }

    /** Segura a rede da bancada na pressão dada (repõe o vapor a cada tick). */
    private static void pressao(GameTestHelper a, double p) {
        rede(a).adicionar(p * rede(a).volume() - rede(a).vapor());
        a.onEachTick(() -> rede(a).adicionar(p * rede(a).volume() - rede(a).vapor()));
    }

    private static FluidStack gas(int mb) {
        return new FluidStack(Gases.REAGENTE.get(), mb);
    }

    /** O reagente na bancada do tier 2, a 20: sai a quantidade de gás da receita no tanque e a entrada fica vazia. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void reagenteViraGasNaBancadaT2(GameTestHelper a) {
        BancadaBE be = bancadaMedia(a, new ItemStack(Maquinas.REAGENTE.get()));
        int mb = receitaDoReagente(a).fluido().getAmount();
        a.assertTrue(receitaDoReagente(a).fluido().is(Gases.REAGENTE.get()), "a receita do reagente não rende o gás");
        pressao(a, 20);
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.ENTRADA).isEmpty(), "o reagente ainda está na entrada");
            a.assertValueEqual(be.tanque().getFluidAmount(), mb, "mB de gás no tanque da bancada");
            a.assertTrue(be.tanque().getFluid().is(Gases.REAGENTE.get()), "fluido no tanque: " + be.tanque().getFluid());
            a.assertTrue(saidas(be).stream().allMatch(ItemStack::isEmpty), "saiu item de uma receita só de fluido");
        });
    }

    private static ReceitaDissecacao receitaDoReagente(GameTestHelper a) {
        return (ReceitaDissecacao) a.getLevel().getRecipeManager()
                .byKey(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "dissecacao/reagente")).orElseThrow().value();
    }

    /**
     * O reagente na bancada do tier 1, com vapor na faixa: entra (tem receita, de tier 2) e não anda; também prova que
     * a do tier 1 ignora receita com fluido (o caso bancadaT1IgnoraReceitaComFluido do plano).
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void reagenteNaBancadaT1NaoFazNada(GameTestHelper a) {
        BancadaBE be = bancada(a, new ItemStack(Maquinas.REAGENTE.get()));
        a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.ENTRADA).is(Maquinas.REAGENTE.get()), "a bancada do tier 1 recusou o reagente");
        a.assertTrue(be.fluido() == null, "a bancada do tier 1 expõe tanque");
        vaporNaFaixa(a);
        a.runAfterDelay(40, () -> {
            a.assertValueEqual(be.progresso(), 0, "progresso do reagente na bancada do tier 1");
            a.assertBlockProperty(BANCADA, EstadoMaquina.PROPRIEDADE, EstadoMaquina.PARADA);
            a.succeed();
        });
    }

    /**
     * A carcaça do sapo-alambique (PLAN-0028) na bancada do tier 2 rende o reagente (receita de tier 2); na do tier 1,
     * não anda.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void carcacaDoSapoRendeReagenteNaBancadaT2(GameTestHelper a) {
        var carcaca = new ItemStack(io.github.dyegotkrd.vaporescama.entidade.Mobs.CARCACA_DE_SAPO_ALAMBIQUE.get());
        var receita = (ReceitaDissecacao) a.getLevel().getRecipeManager()
                .byKey(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "dissecacao/sapo_alambique")).orElseThrow().value();
        a.assertValueEqual(receita.tierMinimo(), 2, "tier da receita da carcaça do sapo");
        BancadaBE be = bancadaMedia(a, carcaca);
        pressao(a, 20);
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.ENTRADA).isEmpty(), "a carcaça ainda está na entrada");
            a.assertTrue(conta(saidas(be), new ItemStack(Maquinas.REAGENTE.get())) >= 1, "sem reagente da carcaça do sapo");
        });
    }

    /** A carcaça do Caldrax (receita de tier 1) na bancada do tier 2: rende o mesmo que na do tier 1. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void bancadaT2FazReceitaDeTier1(GameTestHelper a) {
        BancadaBE be = bancadaMedia(a, carcaca());
        pressao(a, 20);
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.ENTRADA).isEmpty(), "a carcaça ainda está na entrada");
            a.assertTrue(conta(saidas(be), new ItemStack(Maquinas.GLANDULA_DE_PRESSAO.get())) > 0, "sem a glândula da receita de tier 1");
            a.assertValueEqual(be.tanque().getFluidAmount(), 0, "mB no tanque");
        });
    }

    /** Tanque com 1 mB a menos que o espaço para a receita: o gás não cabe, não começa, não gasta vapor. */
    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void bancadaT2ComTanqueCheioNaoComeca(GameTestHelper a) {
        BancadaBE be = bancadaMedia(a, new ItemStack(Maquinas.REAGENTE.get()));
        int livre = DadosMaquinas.de("bancada_de_dissecacao_media", DadosMaquinas.Bancada.class).orElseThrow().tanque()
                - receitaDoReagente(a).fluido().getAmount() + 1;
        a.assertValueEqual(be.tanque().fill(gas(livre), FAZ), livre, "mB postos no tanque");
        rede(a).adicionar(20 * rede(a).volume());
        a.runAfterDelay(20, () -> {
            a.assertValueEqual(be.progresso(), 0, "progresso com o tanque sem espaço");
            a.assertValueEqual(rede(a).pressao(), 20.0, "vapor gasto com o tanque sem espaço");
            a.assertValueEqual(be.tanque().getFluidAmount(), livre, "mB no tanque");
            a.succeed();
        });
    }

    /** Água no tanque da bancada e a receita rende gás: não começa. */
    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void bancadaT2ComOutroFluidoNoTanqueNaoComeca(GameTestHelper a) {
        BancadaBE be = bancadaMedia(a, new ItemStack(Maquinas.REAGENTE.get()));
        be.tanque().fill(new FluidStack(Fluids.WATER, 100), FAZ);
        pressao(a, 20);
        a.runAfterDelay(20, () -> {
            a.assertValueEqual(be.progresso(), 0, "progresso com água no tanque");
            a.assertValueEqual(be.tanque().getFluidAmount(), 100, "mB no tanque");
            a.succeed();
        });
    }

    /** A 9 (rede do tier 1): parada. */
    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void bancadaT2ParadaNaPressaoDoTier1(GameTestHelper a) {
        BancadaBE be = bancadaMedia(a, new ItemStack(Maquinas.REAGENTE.get()));
        pressao(a, 9);
        a.runAfterDelay(20, () -> {
            a.assertValueEqual(be.progresso(), 0, "progresso a 9");
            a.assertBlockProperty(BANCADA, EstadoMaquina.PROPRIEDADE, EstadoMaquina.PARADA);
            a.succeed();
        });
    }

    /** A capacidade de fluido da bancada só deixa tirar: nem gás nem água entram; tirar funciona. */
    @GameTest(template = "piso_3x3")
    public static void ninguemPoeFluidoNaBancada(GameTestHelper a) {
        BancadaBE be = bancadaMedia(a, ItemStack.EMPTY);
        var h = a.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, a.absolutePos(BANCADA), Direction.UP);
        a.assertTrue(h != null, "a bancada do tier 2 não expõe o tanque");
        a.assertValueEqual(h.fill(gas(1000), FAZ), 0, "mB de gás postos de fora");
        a.assertValueEqual(h.fill(new FluidStack(Fluids.WATER, 1000), FAZ), 0, "mB de água postos de fora");
        be.tanque().fill(gas(500), FAZ);
        a.assertValueEqual(h.drain(200, FAZ).getAmount(), 200, "mB tirados de fora");
        a.assertValueEqual(be.tanque().getFluidAmount(), 300, "mB que ficaram");
        a.succeed();
    }

    /** O gás do tanque da bancada sobrevive a salvar e carregar. */
    @GameTest(template = "piso_3x3")
    public static void tanqueDaBancadaSalvaECarrega(GameTestHelper a) {
        BancadaBE be = bancadaMedia(a, ItemStack.EMPTY);
        be.tanque().fill(gas(2500), FAZ);
        var registros = a.getLevel().registryAccess();
        var tag = be.saveWithoutMetadata(registros);
        be.loadWithComponents(new net.minecraft.nbt.CompoundTag(), registros);
        a.assertValueEqual(be.tanque().getFluidAmount(), 0, "carregar vazio devia zerar");
        be.loadWithComponents(tag, registros);
        a.assertValueEqual(be.tanque().getFluidAmount(), 2500, "mB depois de carregar");
        a.assertTrue(be.tanque().getFluid().is(Gases.REAGENTE.get()), "fluido depois de carregar: " + be.tanque().getFluid());
        a.succeed();
    }

    // ------------------------------------------------------------ drop e primeira glândula

    private static ServerPlayer jogador(GameTestHelper a) {
        ServerPlayer p = a.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        Vec3 pos = a.absoluteVec(new Vec3(4.5, 1, 8));
        p.moveTo(pos.x, pos.y, pos.z, 0, 0);
        return p;
    }

    /**
     * Caldrax sem IA com a vida do JSON (PLAN-0014, rodada 1): sem isso ele fica com os 20 de vida padrão do jogo, e
     * um golpe de 1 dava exatos 5%, a contribuição mínima, por acaso.
     */
    private static Caldrax caldrax(GameTestHelper a) {
        Caldrax c = a.spawn(VaporEscama.CALDRAX.get(), new Vec3(4.5, 1, 4.5));
        c.setNoAi(true);
        double vida = DadosMonstro.de(Caldrax.ID).orElseThrow().vida();
        c.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(vida);
        c.setHealth((float) vida);
        return c;
    }

    /** Golpe de uma vez e meia a contribuição mínima: quem bateu fica elegível ao drop, com folga. */
    private static void golpe(GameTestHelper a, Caldrax c, ServerPlayer p) {
        double minima = io.github.dyegotkrd.vaporescama.ConfigServidor.CONTRIBUICAO_MINIMA.get();
        c.invulnerableTime = 0; // golpes em ticks diferentes: na invulnerabilidade o golpe não tiraria vida
        c.hurt(a.getLevel().damageSources().playerAttack(p), (float) Math.max(1, c.getMaxHealth() * minima * 1.5));
        a.assertTrue(io.github.dyegotkrd.vaporescama.combate.Regras.contribuiu(c.danoTotal(p.getUUID()), c.getMaxHealth(), minima),
                "o golpe não passou da contribuição mínima: " + c.danoTotal(p.getUUID()));
    }

    private static void matar(GameTestHelper a, ServerPlayer p) {
        Caldrax c = caldrax(a);
        golpe(a, c, p);
        c.die(a.getLevel().damageSources().generic()); // kill() passaria pelo teto de dano
    }

    /** A primeira morte dá a glândula (glandula_primeira_morte) e a carcaça; a segunda, só a carcaça. Sem óleo direto. */
    @GameTest(template = "piso_9x9", timeoutTicks = 60)
    public static void primeiraMorteDaAGlandulaESegundaNao(GameTestHelper a) {
        ServerPlayer p = jogador(a);
        int primeira = (int) DadosMonstro.de(Caldrax.ID).orElseThrow().numero("glandula_primeira_morte");
        a.assertTrue(primeira > 0, "glandula_primeira_morte desligada no JSON: o teste não prova nada");
        a.assertFalse(MarcaGlandula.recebeu(p), "jogador novo já marcado");
        matar(a, p);
        a.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    var inv = p.getInventory();
                    a.assertValueEqual(inv.countItem(Maquinas.GLANDULA_DE_PRESSAO.get()), primeira, "glândulas na primeira morte");
                    a.assertValueEqual(inv.countItem(VaporEscama.CARCACA_DE_CALDRAX.get()), 1, "carcaças na primeira morte");
                    a.assertValueEqual(inv.countItem(VaporEscama.OLEO_DE_CALDRAX.get()), 0, "óleo direto do drop");
                    a.assertTrue(MarcaGlandula.recebeu(p), "a marca não ficou");
                    matar(a, p);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    a.assertValueEqual(p.getInventory().countItem(Maquinas.GLANDULA_DE_PRESSAO.get()), primeira, "glândulas depois da segunda morte");
                    a.assertValueEqual(p.getInventory().countItem(VaporEscama.CARCACA_DE_CALDRAX.get()), 2, "carcaças depois da segunda morte");
                })
                .thenSucceed();
    }

    /** A marca sobrevive à morte do jogador (copyOnDeath): renascido, não ganha outra glândula. */
    @GameTest(template = "piso_9x9")
    public static void marcaDaGlandulaSobreviveAMorteDoJogador(GameTestHelper a) {
        ServerPlayer p = jogador(a);
        p.setData(MarcaGlandula.RECEBIDA, true);
        ServerPlayer renascido = a.getLevel().getServer().getPlayerList().respawn(p, false, Entity.RemovalReason.KILLED);
        a.assertTrue(renascido != p, "o respawn devolveu o mesmo jogador: o teste não prova a cópia");
        a.assertTrue(MarcaGlandula.recebeu(renascido), "a marca se perdeu na morte");
        a.succeed();
    }

    private static ServerPlayer jogadorEm(GameTestHelper a, double x, double z) {
        ServerPlayer p = jogador(a);
        Vec3 pos = a.absoluteVec(new Vec3(x, 1, z));
        p.moveTo(pos.x, pos.y, pos.z);
        return p;
    }

    private static int noChao(GameTestHelper a, Caldrax c, net.minecraft.world.item.Item item) {
        return a.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, c.getBoundingBox().inflate(4),
                e -> e.getItem().is(item)).stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    /** PLAN-0014 (pergunta 2, opção b): a primeira morte do Caldrax de cada jogador dá uma isca; a segunda, não. */
    @GameTest(template = "piso_9x9")
    public static void primeiraMorteDaUmaIscaSoUmaVez(GameTestHelper a) {
        ServerPlayer p = jogadorEm(a, 1.5, 8);
        var isca = VaporEscama.ISCA_DE_CALDRAX.get();
        for (int i = 0; i < 2; i++) {
            Caldrax c = caldrax(a);
            golpe(a, c, p);
            c.die(a.getLevel().damageSources().generic());
            a.assertValueEqual(p.getInventory().countItem(isca), 1, "iscas depois da morte " + (i + 1));
        }
        a.assertTrue(p.getData(MarcaGlandula.ISCA_RECEBIDA), "a marca da isca não ficou");
        a.succeed();
    }

    /** Revisão, rodada 1: no mesmo abate, A (já marcado) e B (novo) bateram, C não: só B recebe a glândula. */
    @GameTest(template = "piso_9x9")
    public static void abateComMarcadoNovoEQuemNaoBateu(GameTestHelper a) {
        ServerPlayer pa = jogadorEm(a, 1.5, 8), pb = jogadorEm(a, 7.5, 8), pc = jogadorEm(a, 4.5, 8);
        pa.setData(MarcaGlandula.RECEBIDA, true);
        Caldrax c = caldrax(a);
        golpe(a, c, pa);
        golpe(a, c, pb);
        c.die(a.getLevel().damageSources().generic());
        var g = Maquinas.GLANDULA_DE_PRESSAO.get();
        var carcaca = VaporEscama.CARCACA_DE_CALDRAX.get();
        a.assertValueEqual(pa.getInventory().countItem(g), 0, "glândulas de A (já marcado)");
        a.assertValueEqual(pa.getInventory().countItem(carcaca), 1, "carcaça de A");
        a.assertValueEqual(pb.getInventory().countItem(g), 1, "glândulas de B (novo)");
        a.assertValueEqual(pb.getInventory().countItem(carcaca), 1, "carcaça de B");
        a.assertTrue(pc.getInventory().isEmpty(), "C, que não bateu, recebeu algo");
        a.assertFalse(MarcaGlandula.recebeu(pc), "C ficou marcado");
        a.succeed();
    }

    /**
     * Revisão, rodada 1: jogador morto na hora do abate: a rolagem e a glândula caem no chão; a marca não é gasta.
     * A isca grátis não cai (PLAN-0014, rodada 1) e a marca dela também fica livre.
     */
    @GameTest(template = "piso_9x9")
    public static void jogadorMortoNaHoraDoAbate(GameTestHelper a) {
        ServerPlayer p = jogador(a);
        Caldrax c = caldrax(a);
        golpe(a, c, p);
        p.setHealth(0);
        p.die(a.getLevel().damageSources().generic());
        a.assertFalse(p.isAlive(), "o jogador não morreu");
        c.die(a.getLevel().damageSources().generic());
        a.assertValueEqual(noChao(a, c, VaporEscama.CARCACA_DE_CALDRAX.get()), 1, "carcaça no chão");
        a.assertValueEqual(noChao(a, c, Maquinas.GLANDULA_DE_PRESSAO.get()), 1, "glândula no chão");
        a.assertFalse(MarcaGlandula.recebeu(p), "a marca foi gasta com o jogador morto");
        a.assertTrue(DadosMonstro.de(Caldrax.ID).orElseThrow().numero("isca_primeira_morte") > 0, "isca_primeira_morte desligada: o teste não prova nada");
        a.assertValueEqual(noChao(a, c, VaporEscama.ISCA_DE_CALDRAX.get()), 0, "iscas no chão para o jogador morto");
        a.assertFalse(p.getData(MarcaGlandula.ISCA_RECEBIDA), "a marca da isca foi gasta com o jogador morto");
        a.succeed();
    }

    /** Revisão, rodada 1: quem bateu e saiu do servidor tem a rolagem no chão; a glândula e a isca garantidas não caem (outro a pegaria). */
    @GameTest(template = "piso_9x9")
    public static void jogadorAusenteTemARolagemNoChao(GameTestHelper a) {
        ServerPlayer p = jogador(a);
        Caldrax c = caldrax(a);
        golpe(a, c, p);
        a.getLevel().getServer().getPlayerList().remove(p);
        a.assertTrue(a.getLevel().getPlayerByUUID(p.getUUID()) == null, "o jogador ainda está no mundo");
        c.die(a.getLevel().damageSources().generic());
        a.assertValueEqual(noChao(a, c, VaporEscama.CARCACA_DE_CALDRAX.get()), 1, "carcaça no chão");
        a.assertValueEqual(noChao(a, c, Maquinas.GLANDULA_DE_PRESSAO.get()), 0, "glândula no chão para o ausente");
        a.assertValueEqual(noChao(a, c, VaporEscama.ISCA_DE_CALDRAX.get()), 0, "iscas no chão para o ausente");
        a.succeed();
    }

    /** PLAN-0014, rodada 1: só um tapa abaixo da contribuição mínima e a morte por outra causa: uma rolagem no chão. */
    @GameTest(template = "piso_9x9")
    public static void semElegivelARolagemCaiNoChao(GameTestHelper a) {
        ServerPlayer p = jogador(a);
        Caldrax c = caldrax(a);
        double minima = io.github.dyegotkrd.vaporescama.ConfigServidor.CONTRIBUICAO_MINIMA.get();
        a.assertTrue(minima * c.getMaxHealth() > 1, "contribuição mínima abaixo de 1 de dano: o teste não prova nada");
        c.hurt(a.getLevel().damageSources().playerAttack(p), 1);
        c.die(a.getLevel().damageSources().generic());
        a.assertValueEqual(noChao(a, c, VaporEscama.CARCACA_DE_CALDRAX.get()), 1, "carcaça no chão");
        a.assertTrue(p.getInventory().isEmpty(), "o tapa recebeu algo");
        a.assertFalse(MarcaGlandula.recebeu(p), "o tapa gastou a marca da glândula");
        a.succeed();
    }

    /** PLAN-0014, rodada 1: a morte do Caldrax marca o covil como visitado para quem bateu, mesmo longe do núcleo. */
    @GameTest(template = "piso_9x9")
    public static void morteMarcaOCovilVisitadoParaQuemBateu(GameTestHelper a) {
        ServerPlayer bateu = jogadorEm(a, 1.5, 8), olhou = jogadorEm(a, 7.5, 8);
        Caldrax c = caldrax(a);
        BlockPos covil = a.absolutePos(new BlockPos(4, 1, 4)).offset(200, 0, 0); // núcleo longe: o raio não marca ninguém
        c.definirCovil(covil);
        golpe(a, c, bateu);
        c.die(a.getLevel().damageSources().generic());
        a.assertTrue(io.github.dyegotkrd.vaporescama.covil.BussolaItem.visitou(bateu, covil), "quem bateu não ficou com o covil visitado");
        a.assertFalse(io.github.dyegotkrd.vaporescama.covil.BussolaItem.visitou(olhou, covil), "quem não bateu ficou com o covil visitado");
        a.succeed();
    }
}
