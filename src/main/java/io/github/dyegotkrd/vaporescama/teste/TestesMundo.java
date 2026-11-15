package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.TrituradorBE;
import io.github.dyegotkrd.vaporescama.mundo.Minerios;
import io.github.dyegotkrd.vaporescama.vapor.GerenciadorRedes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.neoforged.neoforge.common.world.BiomeModifiers;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Minérios do tier 1 (PLAN-0008). O GameTest não gera mundo: o veio é a feature configurada do JSON colocada à mão
 * (como o /place feature), e a geração prova-se pelo registro (feature, colocação e biome modifier carregados e ligados).
 */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesMundo {
    private TestesMundo() {}

    private static ResourceLocation id(String nome) {
        return ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, nome);
    }

    /**
     * Cubo 5×5×5 do material (x e z de 2 a 6, y de 0 a 4) e o veio colocado no centro, a y 3: um veio de tamanho 9 não
     * passa de ±3 em x e z nem de y−3..y+1 (OreFeature), então fica dentro do cubo. Devolve quantos blocos viraram cada minério.
     */
    private static int[] veio(GameTestHelper a, Block material, String feature, Block minerio, Block minerioArdosia) {
        for (int x = 2; x <= 6; x++) for (int y = 0; y <= 4; y++) for (int z = 2; z <= 6; z++) a.setBlock(x, y, z, material);
        var nivel = a.getLevel();
        ConfiguredFeature<?, ?> f = nivel.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
                .getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, id(feature)));
        // place devolve false quando não trocou nenhum bloco (o caso da terra): a contagem abaixo é que decide
        f.place(nivel, nivel.getChunkSource().getGenerator(), RandomSource.create(8), a.absolutePos(new BlockPos(4, 3, 4)));
        int[] n = new int[2];
        for (int x = 0; x < 9; x++) for (int y = 0; y < 5; y++) for (int z = 0; z < 9; z++) {
            var e = a.getBlockState(new BlockPos(x, y, z));
            if (e.is(minerio)) n[0]++;
            if (e.is(minerioArdosia)) n[1]++;
        }
        return n;
    }

    @GameTest(template = "piso_9x9")
    public static void veioDeOricalcoEmPedra(GameTestHelper a) {
        int[] n = veio(a, Blocks.STONE, "ore_orichalcum", Minerios.ORICALCO.get(), Minerios.ORICALCO_ARDOSIA.get());
        a.assertTrue(n[0] > 0, "nenhum minério de oricalco na pedra");
        a.assertValueEqual(n[1], 0, "minério de ardósia na pedra");
        a.succeed();
    }

    @GameTest(template = "piso_9x9")
    public static void veioDeOricalcoEmArdosia(GameTestHelper a) {
        int[] n = veio(a, Blocks.DEEPSLATE, "ore_orichalcum", Minerios.ORICALCO.get(), Minerios.ORICALCO_ARDOSIA.get());
        a.assertTrue(n[1] > 0, "nenhum minério de oricalco de ardósia na ardósia");
        a.assertValueEqual(n[0], 0, "minério de pedra na ardósia");
        a.succeed();
    }

    /** O piso do molde é pedra, fora do cubo; o veio não chega lá (ver {@link #veio}), então terra pura não ganha minério. */
    @GameTest(template = "piso_9x9")
    public static void veioDeOricalcoNaoTocaTerra(GameTestHelper a) {
        int[] n = veio(a, Blocks.DIRT, "ore_orichalcum", Minerios.ORICALCO.get(), Minerios.ORICALCO_ARDOSIA.get());
        a.assertValueEqual(n[0] + n[1], 0, "minério na terra");
        a.succeed();
    }

    /** Colocação e biome modifier carregados do JSON, e ligados: o modifier põe esta colocação, no passo dos minérios, no Overworld. */
    @GameTest(template = "piso_3x3")
    public static void geracaoDoOricalcoRegistrada(GameTestHelper a) {
        geracaoRegistrada(a, "ore_orichalcum");
        a.succeed();
    }

    static void geracaoRegistrada(GameTestHelper a, String nome) {
        var reg = a.getLevel().registryAccess();
        var colocacoes = reg.registryOrThrow(Registries.PLACED_FEATURE);
        PlacedFeature colocacao = colocacoes.getOrThrow(ResourceKey.create(Registries.PLACED_FEATURE, id(nome)));
        a.assertTrue(colocacao.feature().is(id(nome)), "a colocação " + nome + " aponta para outra feature: " + colocacao.feature());
        var modifier = reg.registryOrThrow(NeoForgeRegistries.Keys.BIOME_MODIFIERS).get(id(nome));
        a.assertTrue(modifier instanceof BiomeModifiers.AddFeaturesBiomeModifier, "biome modifier " + nome + ": " + modifier);
        var add = (BiomeModifiers.AddFeaturesBiomeModifier) modifier;
        a.assertTrue(add.features().stream().anyMatch(h -> h.is(id(nome))), "o modifier não põe a colocação " + nome);
        a.assertValueEqual(add.step(), GenerationStep.Decoration.UNDERGROUND_ORES, "passo do modifier");
        var biomas = reg.registryOrThrow(Registries.BIOME);
        a.assertTrue(add.biomes().contains(biomas.getHolderOrThrow(Biomes.PLAINS)), "o modifier não vale nas planícies");
        a.assertFalse(add.biomes().contains(biomas.getHolderOrThrow(Biomes.NETHER_WASTES)), "o modifier vale no Nether");
    }

    /** Fornalha (e a fornalha a vapor, que usa as mesmas receitas): bruto e pó viram lingote. */
    @GameTest(template = "piso_3x3")
    public static void oricalcoFundeEmLingote(GameTestHelper a) {
        fundeEmLingote(a, new ItemStack(Minerios.ORICALCO_BRUTO.get()), Minerios.ORICALCO_LINGOTE.get().getDefaultInstance());
        fundeEmLingote(a, new ItemStack(Minerios.ORICALCO_PO.get()), Minerios.ORICALCO_LINGOTE.get().getDefaultInstance());
        a.succeed();
    }

    static void fundeEmLingote(GameTestHelper a, ItemStack entrada, ItemStack lingote) {
        var nivel = a.getLevel();
        for (var tipo : java.util.List.of(RecipeType.SMELTING, RecipeType.BLASTING)) {
            var r = nivel.getRecipeManager().getRecipeFor(tipo, new SingleRecipeInput(entrada), nivel);
            a.assertTrue(r.isPresent() && ItemStack.isSameItemSameComponents(r.get().value().getResultItem(nivel.registryAccess()), lingote),
                    tipo + " de " + entrada.getItem() + ": " + r.map(h -> h.value().getResultItem(nivel.registryAccess())).orElse(ItemStack.EMPTY));
        }
    }

    /** Minério 2x: um bruto no triturador dá 2 pós. */
    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void trituradorDaDoisPosDeOricalco(GameTestHelper a) {
        trituraDoisPos(a, new ItemStack(Minerios.ORICALCO_BRUTO.get()), Minerios.ORICALCO_PO.get().asItem());
    }

    static void trituraDoisPos(GameTestHelper a, ItemStack bruto, net.minecraft.world.item.Item po) {
        BlockPos pos = new BlockPos(1, 1, 1);
        a.setBlock(pos, Maquinas.TRITURADOR.get());
        TrituradorBE be = a.getBlockEntity(pos);
        be.itens().insertItem(TrituradorBE.ENTRADA, bruto, false);
        a.assertFalse(be.itens().getStackInSlot(TrituradorBE.ENTRADA).isEmpty(), "o triturador recusou " + bruto.getItem());
        var rede = GerenciadorRedes.de(a.getLevel()).rede(a.absolutePos(pos));
        rede.adicionar(10);
        // repõe o consumo só enquanto tritura: parado, o vapor sobe até estourar o triturador
        a.onEachTick(() -> {
            if (!be.itens().getStackInSlot(TrituradorBE.ENTRADA).isEmpty()) rede.adicionar(1);
        });
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(TrituradorBE.ENTRADA).isEmpty(), "ainda triturando");
            ItemStack saida = be.itens().getStackInSlot(TrituradorBE.SAIDA);
            a.assertTrue(saida.is(po), "saída: " + saida);
            a.assertValueEqual(saida.getCount(), 2, "pós por bruto");
        });
    }

    /** Fortuna e toque de seda (createOreDrop), e o nível de ferramenta das tags: sem picareta certa, nada cai. */
    @GameTest(template = "piso_3x3")
    public static void oricalcoSoltaBrutoOuBloco(GameTestHelper a) {
        soltaBrutoOuBloco(a, Minerios.ORICALCO.get(), Minerios.ORICALCO_BRUTO.get().asItem(), Items.STONE_PICKAXE, Items.WOODEN_PICKAXE);
        soltaBrutoOuBloco(a, Minerios.ORICALCO_ARDOSIA.get(), Minerios.ORICALCO_BRUTO.get().asItem(), Items.STONE_PICKAXE, Items.WOODEN_PICKAXE);
        a.succeed();
    }

    static void soltaBrutoOuBloco(GameTestHelper a, Block minerio, net.minecraft.world.item.Item bruto,
                                  net.minecraft.world.item.Item serve, net.minecraft.world.item.Item naoServe) {
        var nivel = a.getLevel();
        var estado = minerio.defaultBlockState();
        a.assertTrue(estado.requiresCorrectToolForDrops(), minerio + " solta sem ferramenta");
        a.assertTrue(new ItemStack(serve).isCorrectToolForDrops(estado), serve + " não colhe " + minerio);
        a.assertFalse(new ItemStack(naoServe).isCorrectToolForDrops(estado), naoServe + " colhe " + minerio);
        BlockPos pos = a.absolutePos(new BlockPos(1, 1, 1));
        var drops = Block.getDrops(estado, nivel, pos, null, null, new ItemStack(serve));
        a.assertTrue(drops.size() == 1 && drops.get(0).is(bruto), minerio + " com picareta: " + drops);
        ItemStack seda = new ItemStack(serve);
        seda.enchant(nivel.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
        drops = Block.getDrops(estado, nivel, pos, null, null, seda);
        a.assertTrue(drops.size() == 1 && drops.get(0).is(minerio.asItem()), minerio + " com toque de seda: " + drops);
    }
}
