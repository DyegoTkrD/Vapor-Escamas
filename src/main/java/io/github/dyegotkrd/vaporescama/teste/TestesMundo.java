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
        // oito veios no mesmo ponto: um veio pequeno (adamantino, tamanho 4) às vezes não acerta centro de bloco nenhum
        RandomSource acaso = RandomSource.create(8);
        for (int i = 0; i < 8; i++) f.place(nivel, nivel.getChunkSource().getGenerator(), acaso, a.absolutePos(new BlockPos(4, 3, 4)));
        int[] n = new int[2];
        for (int x = 0; x < 9; x++) for (int y = 0; y < 5; y++) for (int z = 0; z < 9; z++) {
            var e = a.getBlockState(new BlockPos(x, y, z));
            if (e.is(minerio)) n[0]++;
            if (e.is(minerioArdosia)) n[1]++;
        }
        return n;
    }

    private static int[] veio(GameTestHelper a, Block material, Minerios.Minerio m) {
        return veio(a, material, "ore_" + m.id(), m.pedra().get(), m.ardosia().get());
    }

    /** Cada minério, um depois do outro no mesmo cubo (o cubo é refeito a cada um). */
    @GameTest(template = "piso_9x9")
    public static void veioEmPedra(GameTestHelper a) {
        for (var m : Minerios.TODOS) {
            int[] n = veio(a, Blocks.STONE, m);
            a.assertTrue(n[0] > 0, "nenhum minério de " + m.id() + " na pedra");
            a.assertValueEqual(n[1], 0, "minério de " + m.id() + " de ardósia na pedra");
        }
        a.succeed();
    }

    @GameTest(template = "piso_9x9")
    public static void veioEmArdosia(GameTestHelper a) {
        for (var m : Minerios.TODOS) {
            int[] n = veio(a, Blocks.DEEPSLATE, m);
            a.assertTrue(n[1] > 0, "nenhum minério de " + m.id() + " de ardósia na ardósia");
            a.assertValueEqual(n[0], 0, "minério de " + m.id() + " de pedra na ardósia");
        }
        a.succeed();
    }

    /** O piso do molde é pedra, fora do cubo; o veio não chega lá (ver {@link #veio}), então terra pura não ganha minério. */
    @GameTest(template = "piso_9x9")
    public static void veioNaoTocaTerra(GameTestHelper a) {
        for (var m : Minerios.TODOS) {
            int[] n = veio(a, Blocks.DIRT, m);
            a.assertValueEqual(n[0] + n[1], 0, "minério de " + m.id() + " na terra");
        }
        a.succeed();
    }

    /** Colocação e biome modifier carregados do JSON, e ligados: o modifier põe esta colocação, no passo dos minérios, no Overworld. */
    @GameTest(template = "piso_3x3")
    public static void geracaoRegistrada(GameTestHelper a) {
        Minerios.TODOS.forEach(m -> geracaoRegistrada(a, "ore_" + m.id()));
        // Faixa funda do ferro estelar (PLAN-0014): mesma feature, e o mesmo modifier põe as duas colocações.
        var reg = a.getLevel().registryAccess();
        PlacedFeature fundo = reg.registryOrThrow(Registries.PLACED_FEATURE)
                .getOrThrow(ResourceKey.create(Registries.PLACED_FEATURE, id("ore_star_iron_deep")));
        a.assertTrue(fundo.feature().is(id("ore_star_iron")), "a faixa funda aponta para outra feature: " + fundo.feature());
        var add = (BiomeModifiers.AddFeaturesBiomeModifier) reg.registryOrThrow(NeoForgeRegistries.Keys.BIOME_MODIFIERS).get(id("ore_star_iron"));
        a.assertTrue(add.features().stream().anyMatch(h -> h.is(id("ore_star_iron_deep"))), "o modifier do ferro estelar não põe a faixa funda");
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
    public static void fundeEmLingote(GameTestHelper a) {
        for (var m : Minerios.TODOS) {
            fundeEmLingote(a, new ItemStack(m.bruto().get()), m.lingote().get().getDefaultInstance());
            fundeEmLingote(a, new ItemStack(m.po().get()), m.lingote().get().getDefaultInstance());
        }
        for (var p : Minerios.POS_DO_JOGO_BASE) {
            fundeEmLingote(a, new ItemStack(p.po().get()), p.lingote().getDefaultInstance());
        }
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

    /** Minério 2x: um bruto no triturador dá 2 pós. Um triturador por teste. */
    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void trituradorDaDoisPosDeOricalco(GameTestHelper a) {
        trituraDoisPos(a, new ItemStack(Minerios.ORICALCO.bruto().get()), Minerios.ORICALCO.po().get().asItem());
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void trituradorDaDoisPosDeAdamantino(GameTestHelper a) {
        trituraDoisPos(a, new ItemStack(Minerios.ADAMANTINO.bruto().get()), Minerios.ADAMANTINO.po().get().asItem());
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void trituradorDaDoisPosDeFerroEstelar(GameTestHelper a) {
        trituraDoisPos(a, new ItemStack(Minerios.FERRO_ESTELAR.bruto().get()), Minerios.FERRO_ESTELAR.po().get().asItem());
    }

    /** Pó do jogo base (PLAN-0014): o bruto vira 2 pós, não o próprio bruto. */
    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void trituradorDaDoisPosDeCinabrio(GameTestHelper a) {
        trituraDoisPos(a, new ItemStack(Minerios.CINABRIO.bruto().get()), Minerios.CINABRIO.po().get().asItem());
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void trituradorDaDoisPosDePrataLunar(GameTestHelper a) {
        trituraDoisPos(a, new ItemStack(Minerios.PRATA_LUNAR.bruto().get()), Minerios.PRATA_LUNAR.po().get().asItem());
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void trituradorDaDoisPosDeFerro(GameTestHelper a) {
        trituraDoisPos(a, new ItemStack(Items.RAW_IRON), Minerios.POS_DO_JOGO_BASE.get(0).po().get());
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void trituradorDaDoisPosDeCobre(GameTestHelper a) {
        trituraDoisPos(a, new ItemStack(Items.RAW_COPPER), Minerios.POS_DO_JOGO_BASE.get(1).po().get());
    }

    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void trituradorDaDoisPosDeOuro(GameTestHelper a) {
        trituraDoisPos(a, new ItemStack(Items.RAW_GOLD), Minerios.POS_DO_JOGO_BASE.get(2).po().get());
    }

    /** Nenhuma receita do triturador aceita o próprio resultado: um funil da saída para a entrada não gera nada do nada. */
    @GameTest(template = "piso_3x3")
    public static void trituradorNuncaDevolveAEntrada(GameTestHelper a) {
        var nivel = a.getLevel();
        var receitas = nivel.getRecipeManager().getAllRecipesFor(Maquinas.TIPO_TRITURADOR.get());
        a.assertTrue(!receitas.isEmpty(), "nenhuma receita do triturador carregada");
        for (var r : receitas) {
            a.assertFalse(r.value().entrada().test(r.value().getResultItem(nivel.registryAccess())),
                    "a receita " + r.id() + " devolve a própria entrada");
        }
        a.succeed();
    }

    static void trituraDoisPos(GameTestHelper a, ItemStack bruto, net.minecraft.world.item.Item po) {
        BlockPos pos = new BlockPos(1, 1, 1);
        a.setBlock(pos, Maquinas.TRITURADOR.get());
        TrituradorBE be = a.getBlockEntity(pos);
        be.itens().insertItem(TrituradorBE.ENTRADA, bruto, false);
        a.assertFalse(be.itens().getStackInSlot(TrituradorBE.ENTRADA).isEmpty(), "o triturador recusou " + bruto.getItem());
        var redes = GerenciadorRedes.de(a.getLevel());
        redes.rede(a.absolutePos(pos)).adicionar(10);
        // Repõe até 10, não soma (revisão do PLAN-0010, rodada 1): com o triturador parado, o vapor somado subia até estourá-lo.
        a.onEachTick(() -> {
            var rede = redes.rede(a.absolutePos(pos));
            if (rede != null) rede.adicionar(10 - rede.vapor());
        });
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(TrituradorBE.ENTRADA).isEmpty(), "ainda triturando");
            ItemStack saida = be.itens().getStackInSlot(TrituradorBE.SAIDA);
            a.assertTrue(saida.is(po), "saída: " + saida);
            a.assertValueEqual(saida.getCount(), 2, "pós por bruto");
        });
    }

    /**
     * Toque de seda (createOreDrop) e o nível de ferramenta das tags, lido do próprio minério ({@code nivel}): sem a
     * picareta certa, nada cai.
     */
    @GameTest(template = "piso_3x3")
    public static void soltaBrutoOuBloco(GameTestHelper a) {
        for (var m : Minerios.TODOS) {
            // a picareta do nível que o minério declara colhe; a de um nível abaixo, não
            var picaretas = java.util.List.of(Items.WOODEN_PICKAXE, Items.STONE_PICKAXE, Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE);
            int nivel = m.nivel() == net.minecraft.tags.BlockTags.NEEDS_STONE_TOOL ? 1 : m.nivel() == net.minecraft.tags.BlockTags.NEEDS_IRON_TOOL ? 2 : 3;
            var serve = picaretas.get(nivel);
            var naoServe = picaretas.get(nivel - 1);
            soltaBrutoOuBloco(a, m.pedra().get(), m.bruto().get().asItem(), serve, naoServe);
            soltaBrutoOuBloco(a, m.ardosia().get(), m.bruto().get().asItem(), serve, naoServe);
        }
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

    /**
     * Tier 2 (PLAN-0023): a picareta de ferro e a de oricalco (nível de ferro) colhem cinábrio; nenhuma das duas colhe
     * prata lunar, que pede a de diamante. Nomeia as picaretas, em vez de ler o nível do minério como
     * {@link #soltaBrutoOuBloco}: trocar o nível da prata lunar tem de derrubar este teste.
     */
    @GameTest(template = "piso_3x3")
    public static void picaretaQueColhe(GameTestHelper a) {
        var ferro = new ItemStack(Items.IRON_PICKAXE);
        var oricalco = new ItemStack(io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.PICARETA_DE_ORICALCO.get());
        var diamante = new ItemStack(Items.DIAMOND_PICKAXE);
        for (Block b : java.util.List.of(Minerios.CINABRIO.pedra().get(), Minerios.CINABRIO.ardosia().get())) {
            a.assertTrue(ferro.isCorrectToolForDrops(b.defaultBlockState()), "picareta de ferro não colhe " + b);
            a.assertTrue(oricalco.isCorrectToolForDrops(b.defaultBlockState()), "picareta de oricalco não colhe " + b);
        }
        for (Block b : java.util.List.of(Minerios.PRATA_LUNAR.pedra().get(), Minerios.PRATA_LUNAR.ardosia().get())) {
            a.assertFalse(ferro.isCorrectToolForDrops(b.defaultBlockState()), "picareta de ferro colhe " + b);
            a.assertFalse(oricalco.isCorrectToolForDrops(b.defaultBlockState()), "picareta de oricalco colhe " + b);
            a.assertTrue(diamante.isCorrectToolForDrops(b.defaultBlockState()), "picareta de diamante não colhe " + b);
        }
        a.succeed();
    }

    /** Fortuna III: em 200 quebras, nunca menos de um bruto e alguma vez mais de um (sem fortuna, sempre um). */
    @GameTest(template = "piso_3x3")
    public static void fortunaDaMaisBruto(GameTestHelper a) {
        var nivel = a.getLevel();
        ItemStack picareta = new ItemStack(Items.DIAMOND_PICKAXE);
        picareta.enchant(nivel.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE), 3);
        BlockPos pos = a.absolutePos(new BlockPos(1, 1, 1));
        for (var m : Minerios.TODOS) {
            int max = 0;
            for (int i = 0; i < 200; i++) {
                var drops = Block.getDrops(m.pedra().get().defaultBlockState(), nivel, pos, null, null, picareta);
                int n = drops.stream().filter(d -> d.is(m.bruto().get())).mapToInt(ItemStack::getCount).sum();
                a.assertTrue(n >= 1, m.id() + " com fortuna soltou " + drops);
                max = Math.max(max, n);
            }
            a.assertTrue(max > 1, m.id() + ": fortuna III nunca deu mais de um bruto em 200 quebras");
        }
        a.succeed();
    }

    /** Cada objeto na sua tag c: (e na tag-pai), resolvidas no servidor; e todo bloco registrado pertence a um minério da lista. */
    @GameTest(template = "piso_3x3")
    public static void tagsDosMinerios(GameTestHelper a) {
        for (var m : Minerios.TODOS) {
            for (var b : java.util.List.of(m.pedra().get(), m.ardosia().get())) {
                a.assertTrue(b.defaultBlockState().is(m.tagBloco()), b + " fora de " + m.tagBloco().location());
                a.assertTrue(b.defaultBlockState().is(net.neoforged.neoforge.common.Tags.Blocks.ORES), b + " fora de c:ores");
                a.assertTrue(new ItemStack(b).is(m.tagItem("ores")), b + " (item) fora de c:ores/" + m.id());
            }
            a.assertTrue(new ItemStack(m.bruto().get()).is(m.tagItem("raw_materials")), m.id() + ": bruto fora de c:raw_materials/");
            a.assertTrue(new ItemStack(m.po().get()).is(m.tagItem("dusts")), m.id() + ": pó fora de c:dusts/");
            a.assertTrue(new ItemStack(m.lingote().get()).is(m.tagItem("ingots")), m.id() + ": lingote fora de c:ingots/" + m.id());
            a.assertTrue(new ItemStack(m.lingote().get()).is(net.neoforged.neoforge.common.Tags.Items.INGOTS), m.id() + ": lingote fora de c:ingots");
        }
        for (var p : Minerios.POS_DO_JOGO_BASE) {
            a.assertTrue(new ItemStack(p.po().get()).is(p.tagItem("dusts")), p.id() + ": pó fora de c:dusts/" + p.id());
            a.assertTrue(new ItemStack(p.po().get()).is(net.neoforged.neoforge.common.Tags.Items.DUSTS), p.id() + ": pó fora de c:dusts");
        }
        a.assertValueEqual(Minerios.BLOCOS.getEntries().size(), 2 * Minerios.TODOS.size(), "blocos de minério para os minérios da lista");
        a.succeed();
    }
}
