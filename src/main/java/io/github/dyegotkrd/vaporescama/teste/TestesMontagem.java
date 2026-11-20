package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.equipamento.Componentes;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamento;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamentos;
import io.github.dyegotkrd.vaporescama.equipamento.ParteArma;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.montagem.MontadoraBE;
import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.GerenciadorRedes;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.List;

/** Montadora a vapor e armas montadas (PLAN-0009, Fase 2). */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesMontagem {
    private TestesMontagem() {}

    private static final BlockPos MONTADORA = new BlockPos(0, 1, 0);

    /** Lâmina montada como a montadora faz: chifre, chassi de ferro e graveto. */
    public static ItemStack laminaMontada() {
        return montada(Equipamentos.LAMINA.get(), VaporEscama.CHIFRE_INCANDESCENTE.get(), Equipamentos.CHASSI.get(), Items.STICK);
    }

    /** Martelo montado: ponta da cauda, chassi de ferro e graveto. */
    public static ItemStack marteloMontado() {
        return montada(Equipamentos.MARTELO.get(), VaporEscama.PONTA_DE_CAUDA.get(), Equipamentos.CHASSI.get(), Items.STICK);
    }

    public static ItemStack montada(Item arma, Item... partes) {
        ItemStack r = new ItemStack(arma);
        r.set(Componentes.PARTES.get(), java.util.Arrays.stream(partes).map(Item::builtInRegistryHolder).map(h -> (Holder<Item>) h).toList());
        return r;
    }

    private static RedeVapor rede(GameTestHelper a, BlockPos pos) {
        return GerenciadorRedes.de(a.getLevel()).rede(a.absolutePos(pos));
    }

    static MontadoraBE montadora(GameTestHelper a, BlockPos pos, Item... partes) {
        a.setBlock(pos, Maquinas.MONTADORA.get());
        MontadoraBE be = a.getBlockEntity(pos);
        var tela = (IItemHandlerModifiable) be.itensDaTela();
        for (int i = 0; i < partes.length; i++) {
            if (partes[i] != null) {
                tela.setStackInSlot(i, new ItemStack(partes[i], 2));
            }
        }
        return be;
    }

    /** Mantém a pressão da rede da máquina em {@code pressao} no começo de cada tick. */
    static void pressao(GameTestHelper a, BlockPos pos, double pressao) {
        RedeVapor r = rede(a, pos);
        r.adicionar(pressao * r.volume() - r.vapor());
        a.onEachTick(() -> rede(a, pos).adicionar(pressao * rede(a, pos).volume() - rede(a, pos).vapor()));
    }

    private static DadosMaquinas.Montadora dados() {
        return DadosMaquinas.de("montadora", DadosMaquinas.Montadora.class).orElseThrow();
    }

    /** Chifre, chassi e graveto de cima para baixo, com vapor: sai a lâmina com as três partes, uma unidade de cada gasta. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void montadoraMontaALamina(GameTestHelper a) {
        MontadoraBE be = montadora(a, MONTADORA, VaporEscama.CHIFRE_INCANDESCENTE.get(), Equipamentos.CHASSI.get(), Items.STICK);
        pressao(a, MONTADORA, 5);
        a.succeedWhen(() -> {
            ItemStack saida = be.itens().getStackInSlot(MontadoraBE.SAIDA);
            a.assertTrue(saida.is(Equipamentos.LAMINA.get()), "saída: " + saida);
            List<Holder<Item>> partes = saida.get(Componentes.PARTES.get());
            a.assertValueEqual(partes, List.of(VaporEscama.CHIFRE_INCANDESCENTE.get().builtInRegistryHolder(),
                    Equipamentos.CHASSI.get().builtInRegistryHolder(), Items.STICK.builtInRegistryHolder()), "partes da lâmina");
            for (int i = 0; i < 3; i++) {
                a.assertValueEqual(be.itens().getStackInSlot(i).getCount(), 1, "sobra no compartimento " + i);
            }
            a.assertValueEqual(Equipamento.corte(saida), 2, "corte da lâmina montada (o da cabeça)");
        });
    }

    private static void naoComeca(GameTestHelper a, MontadoraBE be, String caso) {
        pressao(a, MONTADORA, 5);
        a.runAfterDelay(30, () -> {
            a.assertValueEqual(be.progresso(), 0.0, "progresso com " + caso);
            for (int i = 0; i < MontadoraBE.PARTES; i++) {
                ItemStack p = be.itens().getStackInSlot(i);
                a.assertTrue(p.isEmpty() || p.getCount() == 2, "gastou parte com " + caso);
            }
            a.succeed();
        });
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void montadoraNaoComecaComOrdemTrocada(GameTestHelper a) {
        naoComeca(a, montadora(a, MONTADORA, Equipamentos.CHASSI.get(), VaporEscama.CHIFRE_INCANDESCENTE.get(), Items.STICK), "ordem trocada");
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void montadoraNaoComecaComBuraco(GameTestHelper a) {
        naoComeca(a, montadora(a, MONTADORA, VaporEscama.CHIFRE_INCANDESCENTE.get(), null, Equipamentos.CHASSI.get(), Items.STICK), "buraco");
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void montadoraNaoComecaComSaidaOcupada(GameTestHelper a) {
        MontadoraBE be = montadora(a, MONTADORA, VaporEscama.CHIFRE_INCANDESCENTE.get(), Equipamentos.CHASSI.get(), Items.STICK);
        ((IItemHandlerModifiable) be.itensDaTela()).setStackInSlot(MontadoraBE.SAIDA, laminaMontada());
        naoComeca(a, be, "saída ocupada");
    }

    /** Sem vapor não monta. Item sem parte_arma não entra no compartimento. */
    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void montadoraSemVaporNaoMontaERecusaItemQueNaoEParte(GameTestHelper a) {
        MontadoraBE be = montadora(a, MONTADORA, VaporEscama.CHIFRE_INCANDESCENTE.get(), Equipamentos.CHASSI.get(), Items.STICK);
        a.assertValueEqual(be.itens().insertItem(3, new ItemStack(Items.DIAMOND), false).getCount(), 1, "diamante aceito como parte");
        a.assertValueEqual(be.itens().insertItem(MontadoraBE.SAIDA, new ItemStack(Items.STICK), false).getCount(), 1, "funil pôs na saída");
        a.runAfterDelay(30, () -> {
            a.assertValueEqual(be.progresso(), 0.0, "progresso sem vapor");
            a.succeed();
        });
    }

    /**
     * Na máxima da faixa a montagem leva duracao / fator_maximo ticks; na mínima, duracao (PLAN-0009, "Pressão acelera").
     * A montadora de um Engenheiro na máxima leva o mesmo tempo: o pressao_extra não estica a curva (PLAN-0017).
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 400)
    public static void pressaoMaximaMontaEmMetadeDoTempo(GameTestHelper a) {
        BlockPos outra = new BlockPos(2, 1, 2), doEng = new BlockPos(2, 1, 0); // não encostam: redes separadas
        MontadoraBE min = montadora(a, MONTADORA, VaporEscama.CHIFRE_INCANDESCENTE.get(), Equipamentos.CHASSI.get(), Items.STICK);
        MontadoraBE max = montadora(a, outra, VaporEscama.CHIFRE_INCANDESCENTE.get(), Equipamentos.CHASSI.get(), Items.STICK);
        MontadoraBE eng = montadora(a, doEng, VaporEscama.CHIFRE_INCANDESCENTE.get(), Equipamentos.CHASSI.get(), Items.STICK);
        ServerPlayer engenheiro = TestesRpg.comClasse(a, 0.5, 2.5, "engenheiro");
        eng.definirDono(engenheiro);
        a.assertTrue(eng.perk("pressao_extra") > 0, "a montadora do Engenheiro sem pressao_extra: o teste não prova nada");
        var d = dados();
        a.assertTrue(d.fatorMaximo() > 1, "fator_maximo 1 no JSON: o teste não prova nada");
        pressao(a, MONTADORA, d.faixa().minima());
        pressao(a, outra, d.faixa().maxima());
        pressao(a, doEng, d.faixa().maxima());
        long inicio = a.getTick();
        long[] fim = {-1, -1, -1};
        MontadoraBE[] todas = {min, max, eng};
        a.onEachTick(() -> {
            for (int i = 0; i < 3; i++) {
                if (fim[i] < 0 && !todas[i].itens().getStackInSlot(MontadoraBE.SAIDA).isEmpty()) fim[i] = a.getTick() - inicio;
            }
        });
        a.succeedWhen(() -> {
            a.assertTrue(fim[0] >= 0 && fim[1] >= 0 && fim[2] >= 0, "ainda montando");
            long esperadoMax = (long) Math.ceil(d.duracao() / d.fatorMaximo());
            a.assertTrue(Math.abs(fim[0] - d.duracao()) <= 2, "na mínima levou " + fim[0] + ", esperado " + d.duracao());
            a.assertTrue(Math.abs(fim[1] - esperadoMax) <= 2, "na máxima levou " + fim[1] + ", esperado " + esperadoMax);
            a.assertTrue(Math.abs(fim[2] - esperadoMax) <= 2, "a do Engenheiro na máxima levou " + fim[2] + ", esperado " + esperadoMax);
        });
    }

    /** A durabilidade da arma montada é a soma das partes, o golpe gasta e a arma quebra no fim. */
    @GameTest(template = "piso_3x3", timeoutTicks = 40)
    public static void durabilidadeDaLaminaESomaDasPartes(GameTestHelper a) {
        ItemStack lamina = laminaMontada();
        int soma = ParteArma.somar(List.of(VaporEscama.CHIFRE_INCANDESCENTE.get(), Equipamentos.CHASSI.get(), Items.STICK).stream()
                .map(i -> ParteArma.de(new ItemStack(i)).orElseThrow()).toList()).durabilidade();
        a.assertValueEqual(lamina.getMaxDamage(), soma, "durabilidade da lâmina");
        a.assertTrue(soma != new ItemStack(Equipamentos.LAMINA.get()).getMaxDamage(), "a soma é a do registro: o teste não prova nada");
        ServerPlayer p = a.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.setItemInHand(InteractionHand.MAIN_HAND, lamina);
        var boneco = a.spawn(VaporEscama.BONECO_TESTE.get(), new Vec3(1.5, 1, 1.5));
        p.moveTo(boneco.getX(), boneco.getY(), boneco.getZ() - 1.5, 0, 0);
        p.attack(boneco);
        ItemStack naMao = p.getMainHandItem();
        a.assertValueEqual(naMao.getDamageValue(), 1, "dano na lâmina depois do golpe");
        naMao.hurtAndBreak(soma - 2, p, EquipmentSlot.MAINHAND);
        a.assertTrue(p.getMainHandItem().is(Equipamentos.LAMINA.get()), "quebrou antes do fim");
        p.getMainHandItem().hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
        a.assertTrue(p.getMainHandItem().isEmpty(), "não quebrou com a soma gasta: " + p.getMainHandItem().getDamageValue());
        a.succeed();
    }

    /** Duas lâminas gastas na grade não dão resultado: o reparo do jogo base faria uma lâmina sem partes. */
    @GameTest(template = "piso_3x3", timeoutTicks = 20)
    public static void reparoNaGradeNaoPerdeAsPartes(GameTestHelper a) {
        ItemStack x = laminaMontada(), y = laminaMontada();
        x.setDamageValue(100);
        y.setDamageValue(100);
        var entrada = CraftingInput.of(2, 1, List.of(x, y));
        var r = a.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, entrada, a.getLevel());
        a.assertTrue(r.isEmpty(), "a grade repara a lâmina: " + r.map(h -> h.value().assemble(entrada, a.getLevel().registryAccess())
                + " partes " + h.value().assemble(entrada, a.getLevel().registryAccess()).get(Componentes.PARTES.get())).orElse(""));
        a.succeed();
    }

    /** {@code incendiar}: a lâmina de chifre montada põe fogo no alvo; a espada de ferro não. */
    @GameTest(template = "piso_3x3", timeoutTicks = 20)
    public static void laminaMontadaIncendeiaEspadaNao(GameTestHelper a) {
        for (ItemStack arma : List.of(laminaMontada(), new ItemStack(Items.IRON_SWORD))) {
            ServerPlayer p = a.makeMockServerPlayerInLevel();
            p.setGameMode(GameType.SURVIVAL);
            p.setItemInHand(InteractionHand.MAIN_HAND, arma);
            var boneco = a.spawn(VaporEscama.BONECO_TESTE.get(), new Vec3(1.5, 1, 1.5));
            p.moveTo(boneco.getX(), boneco.getY(), boneco.getZ() - 1.5, 0, 0);
            p.attack(boneco);
            boolean temFogo = arma.is(Equipamentos.LAMINA.get());
            a.assertTrue(boneco.getHealth() < boneco.getMaxHealth(), "o golpe não acertou com " + arma);
            a.assertValueEqual(boneco.getRemainingFireTicks() > 0, temFogo, "fogo no alvo com " + arma);
            boneco.discard();
        }
        a.succeed();
    }

    /** O golpe da cabeça escolhe o item: ponta da cauda, chassi e graveto dão o martelo (o chifre dá a lâmina, acima). */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void montadoraEscolheOMarteloPelaCabeca(GameTestHelper a) {
        MontadoraBE be = montadora(a, MONTADORA, VaporEscama.PONTA_DE_CAUDA.get(), Equipamentos.CHASSI.get(), Items.STICK);
        pressao(a, MONTADORA, 5);
        a.succeedWhen(() -> {
            ItemStack saida = be.itens().getStackInSlot(MontadoraBE.SAIDA);
            a.assertTrue(saida.is(Equipamentos.MARTELO.get()), "saída: " + saida + " (progresso " + be.progresso() + ")");
            a.assertTrue(saida.is(Equipamento.MARTELOS), "o martelo fora da tag martelos");
        });
    }

    private static net.minecraft.nbt.ListTag ids(String... ids) {
        var l = new net.minecraft.nbt.ListTag();
        for (String id : ids) l.add(net.minecraft.nbt.StringTag.valueOf(id));
        return l;
    }

    /**
     * Revisão rodada 1: a arma montada salva e carrega igual; com um id que não existe mais (item de outro mod removido)
     * em {@code partes} e em {@code reforcos}, a pilha carrega e só o id some, nos dois componentes.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 20)
    public static void armaSalvaECarregaMesmoComItemQueSumiu(GameTestHelper a) {
        var registros = a.getLevel().registryAccess();
        ItemStack lamina = laminaMontada();
        lamina.set(Componentes.REFORCOS.get(), List.of(VaporEscama.OLEO_DE_CALDRAX.get().builtInRegistryHolder()));
        ItemStack lida = ItemStack.parse(registros, lamina.save(registros)).orElse(ItemStack.EMPTY);
        a.assertTrue(ItemStack.isSameItemSameComponents(lamina, lida), "salvar e carregar mudou a lâmina: " + lida.getComponentsPatch());
        var tag = (net.minecraft.nbt.CompoundTag) lamina.save(registros);
        var componentes = tag.getCompound("components");
        componentes.put("vaporescama:partes", ids("vaporescama:chifre_incandescente", "outromod:sumiu", "vaporescama:chassi", "minecraft:stick"));
        componentes.put("vaporescama:reforcos", ids("outromod:oleo", "vaporescama:oleo_de_caldrax"));
        // Sem erro nenhum: o ItemStack.parse do jogo aceita resultado parcial, mas quem lê com result() ou getOrThrow
        // (outros mods, componentes aninhados) perderia a pilha inteira.
        var lido = ItemStack.CODEC.parse(registros.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), tag);
        a.assertTrue(lido.error().isEmpty(), "o codec falhou com id inexistente: " + lido.error().map(e -> e.message()).orElse(""));
        ItemStack sobrou = lido.result().orElse(ItemStack.EMPTY);
        a.assertTrue(sobrou.is(Equipamentos.LAMINA.get()), "a pilha com id inexistente não carregou: " + sobrou);
        a.assertValueEqual(sobrou.get(Componentes.PARTES.get()), lamina.get(Componentes.PARTES.get()), "partes sem o id inexistente");
        a.assertValueEqual(sobrou.get(Componentes.REFORCOS.get()), lamina.get(Componentes.REFORCOS.get()), "reforços sem o id inexistente");
        a.succeed();
    }

    /** Onde o funil põe o item: o primeiro compartimento que aceita, como o funil do jogo; -1 se nenhum. */
    private static int funil(MontadoraBE be, Item item) {
        for (int i = 0; i < be.itens().getSlots(); i++) {
            if (be.itens().insertItem(i, new ItemStack(item), false).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Revisão rodada 1: o funil só põe a parte que mantém a sequência como começo de algum tipo de arma, no primeiro
     * compartimento livre de cima; fora de ordem, a parte fica no funil em vez de travar a montadora.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 20)
    public static void funilSoPoeParteQueMantemASequencia(GameTestHelper a) {
        MontadoraBE be = montadora(a, MONTADORA);
        a.assertValueEqual(funil(be, Equipamentos.CHASSI.get()), -1, "compartimento do chassi antes da cabeça");
        a.assertValueEqual(funil(be, VaporEscama.CHIFRE_INCANDESCENTE.get()), 0, "compartimento do chifre");
        a.assertValueEqual(funil(be, Items.STICK), -1, "compartimento do graveto antes do chassi");
        a.assertValueEqual(funil(be, Equipamentos.CHASSI.get()), 1, "compartimento do chassi");
        a.assertValueEqual(funil(be, Equipamentos.CHASSI.get()), 1, "compartimento do segundo chassi (empilha)");
        a.assertValueEqual(funil(be, Items.STICK), 2, "compartimento do graveto");
        a.assertValueEqual(funil(be, VaporEscama.PONTA_DE_CAUDA.get()), -1, "compartimento de uma segunda cabeça");
        a.assertTrue(be.resultado().map(r -> r.is(Equipamentos.LAMINA.get())).orElse(false), "o funil não deixou a lâmina pronta");
        a.succeed();
    }

    /** Revisão rodada 1: o resultado guardado acompanha o inventário (tirar uma parte desfaz a arma; repor refaz). */
    @GameTest(template = "piso_3x3", timeoutTicks = 20)
    public static void resultadoGuardadoAcompanhaOInventario(GameTestHelper a) {
        MontadoraBE be = montadora(a, MONTADORA, VaporEscama.CHIFRE_INCANDESCENTE.get(), Equipamentos.CHASSI.get(), Items.STICK);
        a.assertTrue(be.resultado().isPresent(), "sem resultado com as três partes");
        var tela = (IItemHandlerModifiable) be.itensDaTela();
        tela.setStackInSlot(2, ItemStack.EMPTY);
        a.assertTrue(be.resultado().isEmpty(), "resultado guardado depois de tirar o graveto: " + be.resultado());
        tela.setStackInSlot(2, new ItemStack(Items.STICK));
        a.assertTrue(be.resultado().isPresent(), "sem resultado depois de repor o graveto");
        a.succeed();
    }

    /**
     * Revisão rodada 1: arma com partes que não formam o tipo dela ({@code /give}, loot, parte que perdeu a entrada no
     * data map) vale como sem partes: corte 0, sem dano somado, durabilidade do registro.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 20)
    public static void partesQueNaoFormamOTipoValemComoSemPartes(GameTestHelper a) {
        var chifre = VaporEscama.CHIFRE_INCANDESCENTE.get();
        var lamina = Equipamentos.LAMINA.get();
        List<ItemStack> invalidas = List.of(montada(lamina, chifre, chifre, chifre, chifre, chifre),
                montada(lamina, chifre, Items.STICK),
                montada(lamina, chifre, Items.DIAMOND, Items.STICK),
                montada(Equipamentos.MARTELO.get(), chifre, Equipamentos.CHASSI.get(), Items.STICK));
        for (ItemStack arma : invalidas) {
            String caso = arma.getItem() + " " + arma.get(Componentes.PARTES.get());
            a.assertValueEqual(Equipamento.corte(arma), 0, "corte de " + caso);
            a.assertTrue(Equipamento.de(arma).flatMap(Equipamento::dano).isEmpty(), "dano somado em " + caso);
            a.assertValueEqual(arma.getMaxDamage(), new ItemStack(arma.getItem()).getMaxDamage(), "durabilidade de " + caso);
        }
        a.assertValueEqual(Equipamento.corte(laminaMontada()), 2, "corte da lâmina válida");
        a.succeed();
    }

    /** Revisão rodada 1: o martelo tem a durabilidade da soma das partes e o golpe gasta 1, como a lâmina. */
    @GameTest(template = "piso_3x3", timeoutTicks = 20)
    public static void durabilidadeDoMarteloESomaDasPartes(GameTestHelper a) {
        ItemStack martelo = marteloMontado();
        int soma = ParteArma.daArma(martelo).orElseThrow().durabilidade();
        a.assertValueEqual(martelo.getMaxDamage(), soma, "durabilidade do martelo");
        a.assertTrue(soma != new ItemStack(Equipamentos.MARTELO.get()).getMaxDamage(), "a soma é a do registro: o teste não prova nada");
        ServerPlayer p = a.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.setItemInHand(InteractionHand.MAIN_HAND, martelo);
        var boneco = a.spawn(VaporEscama.BONECO_TESTE.get(), new Vec3(1.5, 1, 1.5));
        p.moveTo(boneco.getX(), boneco.getY(), boneco.getZ() - 1.5, 0, 0);
        p.attack(boneco);
        a.assertValueEqual(p.getMainHandItem().getDamageValue(), 1, "dano no martelo depois do golpe");
        a.succeed();
    }

    /**
     * Revisão rodada 1: na bigorna, lâmina gasta mais lingote de ferro ou de oricalco repara e as partes ficam. PLAN-0031:
     * cada lingote com o chassi dele (o de ferro não aceita mais oricalco: {@code TestesEquipamentoT2.bigornaReparaSoComOLingoteDoChassi}).
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 20)
    public static void bigornaReparaEMantemAsPartes(GameTestHelper a) {
        ServerPlayer p = a.makeMockServerPlayerInLevel();
        for (Item lingote : List.of(Items.IRON_INGOT, io.github.dyegotkrd.vaporescama.mundo.Minerios.ORICALCO.lingote().get())) {
            ItemStack gasta = lingote == Items.IRON_INGOT ? laminaMontada()
                    : montada(Equipamentos.LAMINA.get(), VaporEscama.CHIFRE_INCANDESCENTE.get(), Equipamentos.CHASSI_DE_ORICALCO.get(), Items.STICK);
            gasta.setDamageValue(gasta.getMaxDamage() - 1);
            var menu = new net.minecraft.world.inventory.AnvilMenu(0, p.getInventory(),
                    net.minecraft.world.inventory.ContainerLevelAccess.create(a.getLevel(), a.absolutePos(MONTADORA)));
            menu.getSlot(0).set(gasta.copy());
            menu.getSlot(1).set(new ItemStack(lingote));
            menu.createResult();
            ItemStack r = menu.getSlot(2).getItem();
            a.assertTrue(r.is(Equipamentos.LAMINA.get()), "a bigorna não reparou com " + lingote + ": " + r);
            a.assertTrue(r.getDamageValue() < gasta.getDamageValue(), "não reparou com " + lingote + ": dano " + r.getDamageValue());
            a.assertValueEqual(r.get(Componentes.PARTES.get()), gasta.get(Componentes.PARTES.get()), "partes depois da bigorna com " + lingote);
        }
        a.succeed();
    }

    /** Revisão rodada 1: tags comuns (outros mods acham as armas e a picareta) e Afiação no martelo. */
    @GameTest(template = "piso_3x3", timeoutTicks = 20)
    public static void tagsComunsEAfiacaoNoMartelo(GameTestHelper a) {
        var afiacao = a.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS);
        a.assertTrue(afiacao.value().isSupportedItem(marteloMontado()), "o martelo não aceita Afiação");
        for (Item i : List.of(Equipamentos.LAMINA.get(), Equipamentos.MARTELO.get(), Equipamentos.MACHADO_DE_ORICALCO.get())) {
            a.assertTrue(new ItemStack(i).is(net.neoforged.neoforge.common.Tags.Items.MELEE_WEAPON_TOOLS), i + " fora de c:tools/melee_weapon");
        }
        a.assertTrue(new ItemStack(Equipamentos.PICARETA_DE_ORICALCO.get()).is(net.neoforged.neoforge.common.Tags.Items.MINING_TOOL_TOOLS),
                "picareta fora de c:tools/mining_tool");
        a.assertTrue(marteloMontado().is(net.neoforged.neoforge.common.Tags.Items.TOOLS_MACE), "martelo fora de c:tools/mace");
        a.succeed();
    }

    /** Chassi e empunhadura de oricalco dão mais durabilidade que os de ferro e madeira, na conta do data map. */
    @GameTest(template = "piso_3x3", timeoutTicks = 20)
    public static void partesDeOricalcoDaoMaisDurabilidade(GameTestHelper a) {
        var chifre = VaporEscama.CHIFRE_INCANDESCENTE.get();
        int ferro = laminaMontada().getMaxDamage();
        int chassi = montada(Equipamentos.LAMINA.get(), chifre, Equipamentos.CHASSI_DE_ORICALCO.get(), Items.STICK).getMaxDamage();
        int tudo = montada(Equipamentos.LAMINA.get(), chifre, Equipamentos.CHASSI_DE_ORICALCO.get(), Equipamentos.EMPUNHADURA_DE_ORICALCO.get()).getMaxDamage();
        a.assertTrue(ferro < chassi && chassi < tudo, "durabilidade ferro " + ferro + ", chassi de oricalco " + chassi + ", tudo de oricalco " + tudo);
        int dur = ParteArma.de(new ItemStack(Equipamentos.CHASSI_DE_ORICALCO.get())).orElseThrow().durabilidade()
                - ParteArma.de(new ItemStack(Equipamentos.CHASSI.get())).orElseThrow().durabilidade();
        a.assertValueEqual(chassi - ferro, dur, "diferença do chassi");
        a.succeed();
    }

    /** A picareta de oricalco colhe o adamantino (nível do ferro) e solta o bruto; o machado de oricalco corta a cauda. */
    @GameTest(template = "piso_9x9")
    public static void ferramentasDeOricalco(GameTestHelper a) {
        var adamantino = io.github.dyegotkrd.vaporescama.mundo.Minerios.ADAMANTINO;
        TestesMundo.soltaBrutoOuBloco(a, adamantino.pedra().get(), adamantino.bruto().get(), Equipamentos.PICARETA_DE_ORICALCO.get(), Items.STONE_PICKAXE);
        a.assertTrue(new ItemStack(Equipamentos.PICARETA_DE_ORICALCO.get()).isCorrectToolForDrops(net.minecraft.world.level.block.Blocks.DIAMOND_ORE.defaultBlockState()),
                "a picareta de oricalco não colhe diamante");
        a.assertFalse(new ItemStack(Equipamentos.PICARETA_DE_ORICALCO.get()).isCorrectToolForDrops(net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState()),
                "a picareta de oricalco colhe obsidiana (nível do diamante)");
        var c = a.spawn(VaporEscama.CALDRAX.get(), new Vec3(4.5, 1, 4.5));
        c.setNoAi(true);
        c.mirar(0);
        c.ataqueEfetivo("investida");
        ServerPlayer p = a.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Equipamentos.MACHADO_DE_ORICALCO.get()));
        var fonte = a.getLevel().damageSources().playerAttack(p);
        for (int i = 0; i < 20 && !c.quebrada("cauda"); i++) {
            c.invulnerableTime = 0;
            c.hurtParte(c.parteEntidade("cauda"), fonte, 100);
        }
        a.assertTrue(c.quebrada("cauda"), "o machado de oricalco não cortou a cauda");
        a.assertValueEqual(Equipamento.corte(new ItemStack(Equipamentos.MACHADO_DE_ORICALCO.get())), 2, "corte do machado de oricalco");
        a.succeed();
    }

    /** PLAN-0022: montadora "de nível 2" só por dado (duração 100, faixa média 16/24/30), para o teste de nível × pressão. */
    private static final String LOTE_NIVEL = "vaporescama_dados_montadora_media";

    @net.minecraft.gametest.framework.BeforeBatch(batch = LOTE_NIVEL)
    public static void montadoraMedia(net.minecraft.server.level.ServerLevel nivel) {
        var arquivos = TestesVapor.arquivosDoMod(nivel);
        var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "montadora");
        var m = arquivos.get(id).getAsJsonObject().deepCopy();
        m.addProperty("duracao", 100);
        var faixa = new com.google.gson.JsonObject();
        faixa.addProperty("minima", 16);
        faixa.addProperty("maxima", 24);
        faixa.addProperty("estouro", 30);
        m.add("faixa", faixa);
        arquivos.put(id, m);
        DadosMaquinas.carregar(arquivos);
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = LOTE_NIVEL)
    public static void montadoraDeVolta(net.minecraft.server.level.ServerLevel nivel) {
        DadosMaquinas.carregar(TestesVapor.arquivosDoMod(nivel));
    }

    /**
     * Nível e pressão multiplicam (PLAN-0022, "Fator de nível"): a duração do dado (100, a "do nível") dividida pelo
     * fator da pressão na máxima da faixa média (24: {@code fator_maximo}) dá 50 ticks.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 200, batch = LOTE_NIVEL)
    public static void nivelEPressaoMultiplicam(GameTestHelper a) {
        var d = dados();
        a.assertValueEqual(d.duracao(), 100, "duração do lote");
        a.assertValueEqual(d.faixa().maxima(), 24.0, "máxima do lote");
        MontadoraBE be = montadora(a, MONTADORA, VaporEscama.CHIFRE_INCANDESCENTE.get(), Equipamentos.CHASSI.get(), Items.STICK);
        pressao(a, MONTADORA, 24);
        long inicio = a.getTick();
        long[] fim = {-1};
        a.onEachTick(() -> {
            if (fim[0] < 0 && !be.itens().getStackInSlot(MontadoraBE.SAIDA).isEmpty()) fim[0] = a.getTick() - inicio;
        });
        a.succeedWhen(() -> {
            a.assertTrue(fim[0] >= 0, "ainda montando");
            long esperado = (long) Math.ceil(d.duracao() / d.fatorMaximo());
            a.assertTrue(Math.abs(fim[0] - esperado) <= 2, "na máxima média levou " + fim[0] + ", esperado " + esperado);
        });
    }
}
