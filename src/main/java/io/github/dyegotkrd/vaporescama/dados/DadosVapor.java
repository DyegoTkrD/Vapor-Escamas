package io.github.dyegotkrd.vaporescama.dados;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.covil.EstruturaCovil;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamento;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamentos;
import io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina;
import io.github.dyegotkrd.vaporescama.maquina.ManometroBlock;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.ValvulaBlock;
import io.github.dyegotkrd.vaporescama.mundo.Minerios;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.world.item.Item;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** runData das máquinas de vapor: estados, modelos, drops, tags de ferramenta e receitas de fabricação. */
final class DadosVapor {
    private DadosVapor() {}

    static void gerar(GatherDataEvent event) {
        var gerador = event.getGenerator();
        PackOutput saida = gerador.getPackOutput();
        CompletableFuture<HolderLookup.Provider> registros = event.getLookupProvider();
        gerador.addProvider(event.includeClient(), new Estados(saida, event.getExistingFileHelper()));
        gerador.addProvider(event.includeServer(), new LootTableProvider(saida, Set.of(),
                List.of(new LootTableProvider.SubProviderEntry(Drops::new, LootContextParamSets.BLOCK)), registros));
        Ferramentas ferramentas = gerador.addProvider(event.includeServer(), new Ferramentas(saida, registros, event.getExistingFileHelper()));
        gerador.addProvider(event.includeServer(), new TagsItens(saida, registros, ferramentas.contentsGetter(), event.getExistingFileHelper()));
        gerador.addProvider(event.includeServer(), new Receitas(saida, registros));
        gerador.addProvider(event.includeServer(), new TagsFluidos(saida, registros, event.getExistingFileHelper()));
    }

    private static final class Estados extends BlockStateProvider {
        Estados(PackOutput saida, ExistingFileHelper existentes) {
            super(saida, VaporEscama.MODID, existentes);
        }

        @Override
        protected void registerStatesAndModels() {
            porEstado(Maquinas.CALDEIRA.get(), "caldeira");
            porEstado(Maquinas.CALDEIRA_MEDIA.get(), "caldeira_media");
            porEstado(Maquinas.TRITURADOR.get(), "triturador");
            porEstado(Maquinas.TRITURADOR_MEDIO.get(), "triturador_medio");
            porEstado(Maquinas.CONVERSOR.get(), "conversor");
            porEstado(Maquinas.FORNALHA.get(), "fornalha_vapor");
            porEstado(Maquinas.FORNALHA_MEDIA.get(), "fornalha_media");
            porEstado(Maquinas.TORRETA.get(), "torreta_de_rebites");
            porEstado(Maquinas.BANCADA.get(), "bancada_de_dissecacao");
            porEstado(Maquinas.MONTADORA.get(), "montadora");
            porEstado(Maquinas.AJUSTE.get(), "bancada_ajuste");
            porEstado(Maquinas.LAVADORA.get(), "lavadora");
            porEstado(Maquinas.BANCADA_MEDIA.get(), "bancada_de_dissecacao_media");
            porEstado(Maquinas.FORJA.get(), "forja_a_vapor");
            simpleBlockWithItem(EstruturaCovil.RESPIRADOURO.get(), models().cubeBottomTop("respiradouro", modLoc("block/respiradouro_lado"),
                    modLoc("block/respiradouro_lado"), modLoc("block/respiradouro")));
            simpleBlock(EstruturaCovil.NUCLEO.get(), cubeAll(EstruturaCovil.NUCLEO.get()));
            simpleBlockWithItem(Maquinas.TANQUE.get(), cubeAll(Maquinas.TANQUE.get()));
            Minerios.BLOCOS.getEntries().forEach(b -> simpleBlockWithItem(b.get(), cubeAll(b.get())));

            manometro(Maquinas.MANOMETRO.get(), "manometro");
            manometro(Maquinas.MANOMETRO_REFORCADO.get(), "manometro_reforcado");
            valvula(Maquinas.VALVULA.get(), "valvula");
            valvula(Maquinas.VALVULA_REFORCADA.get(), "valvula_reforcada");
            tubo(Maquinas.TUBO.get(), "tubo");
            tubo(Maquinas.TUBO_REFORCADO.get(), "tubo_reforcado");
            // Redutor (PLAN-0022): directionalBlock gira a partir de "up", então a frente fica em cima e as costas embaixo.
            ModelFile redutor = models().cube("redutor", modLoc("block/redutor_costas"), modLoc("block/redutor_frente"),
                    modLoc("block/redutor_lado"), modLoc("block/redutor_lado"), modLoc("block/redutor_lado"),
                    modLoc("block/redutor_lado")).texture("particle", modLoc("block/redutor_lado"));
            directionalBlock(Maquinas.REDUTOR.get(), redutor);
            simpleBlockItem(Maquinas.REDUTOR.get(), redutor);
            // Fluido (PLAN-0026): a bomba olha para o norte com a frente, como o redutor.
            ModelFile bomba = models().cube("bomba", modLoc("block/bomba_lado"), modLoc("block/bomba_lado"),
                    modLoc("block/bomba_frente"), modLoc("block/bomba_costas"), modLoc("block/bomba_lado"),
                    modLoc("block/bomba_lado")).texture("particle", modLoc("block/bomba_lado"));
            directionalBlock(Maquinas.BOMBA.get(), bomba);
            simpleBlockItem(Maquinas.BOMBA.get(), bomba);
            simpleBlockWithItem(Maquinas.TANQUE_FLUIDO.get(), cubeAll(Maquinas.TANQUE_FLUIDO.get()));
            tubo(Maquinas.TUBO_FLUIDO.get(), "tubo_fluido");
            // Logística (PLAN-0027): tubos mais finos que o de vapor; o extrator olha para cima no modelo, como o pistão.
            tubo(Maquinas.TUBO_ITEM.get(), "tubo_item", 6, 10);
            tubo(Maquinas.TUBO_FILTRO.get(), "tubo_filtro", 6, 10);
            directionalBlock(Maquinas.EXTRATOR.get(), e -> extrator(e.getValue(EstadoMaquina.PROPRIEDADE).getSerializedName()));
            simpleBlockItem(Maquinas.EXTRATOR.get(), extrator("parada"));

            itemModels().basicItem(Maquinas.GLANDULA_DE_PRESSAO.get());
            itemModels().basicItem(Maquinas.CORACAO_DE_PRESSAO.get());
            itemModels().basicItem(Maquinas.REAGENTE.get());
            itemModels().basicItem(io.github.dyegotkrd.vaporescama.entidade.Mobs.DRONE_CHAMARIZ.get());
            for (var m : Minerios.TODOS) {
                itemModels().basicItem(m.bruto().get());
                itemModels().basicItem(m.po().get());
                itemModels().basicItem(m.lingote().get());
            }
            Minerios.POS_DO_JOGO_BASE.forEach(p -> itemModels().basicItem(p.po().get()));
        }

        private void manometro(Block bloco, String nome) {
            getVariantBuilder(bloco).forAllStates(e -> {
                int p = e.getValue(ManometroBlock.PONTEIRO);
                return ConfiguredModel.builder().modelFile(models().cubeAll(nome + "_" + p, modLoc("block/" + nome + "_" + p))).build();
            });
            simpleBlockItem(bloco, models().getExistingFile(modLoc("block/" + nome + "_0")));
        }

        private void valvula(Block bloco, String nome) {
            ModelFile fechada = models().cubeAll(nome, modLoc("block/" + nome));
            ModelFile aberta = models().cubeAll(nome + "_aberta", modLoc("block/" + nome + "_aberta"));
            getVariantBuilder(bloco).forAllStates(e ->
                    ConfiguredModel.builder().modelFile(e.getValue(ValvulaBlock.ABERTA) ? aberta : fechada).build());
            simpleBlockItem(bloco, fechada);
        }

        private ModelFile extrator(String estado) {
            String lado = "block/extrator_lado_" + estado;
            return models().cube("extrator_" + estado, modLoc("block/extrator_costas"), modLoc("block/extrator_frente_" + estado),
                    modLoc(lado), modLoc(lado), modLoc(lado), modLoc(lado)).texture("particle", modLoc(lado));
        }

        private void tubo(Block bloco, String nome) {
            tubo(bloco, nome, 5, 11);
        }

        /** Tubo de seção {@code a} a {@code b} (em 16 avos): centro e um braço, girado para cada direção ligada. */
        private void tubo(Block bloco, String nome, int a, int b) {
            ModelFile centro = models().withExistingParent(nome + "_centro", mcLoc("block/block")).texture("t", modLoc("block/" + nome))
                    .texture("particle", modLoc("block/" + nome))
                    .element().from(a, a, a).to(b, b, b).allFaces((d, f) -> f.texture("#t")).end();
            ModelFile lado = models().withExistingParent(nome + "_lado", mcLoc("block/block")).texture("t", modLoc("block/" + nome))
                    .texture("particle", modLoc("block/" + nome))
                    .element().from(a, a, 0).to(b, b, a).allFaces((d, f) -> f.texture("#t")).end();
            var multi = getMultipartBuilder(bloco).part().modelFile(centro).addModel().end();
            for (Direction d : Direction.values()) {
                int rx = d == Direction.UP ? 270 : d == Direction.DOWN ? 90 : 0;
                int ry = switch (d) { case EAST -> 90; case SOUTH -> 180; case WEST -> 270; default -> 0; };
                multi.part().modelFile(lado).rotationX(rx).rotationY(ry).uvLock(true).addModel()
                        .condition(PipeBlock.PROPERTY_BY_DIRECTION.get(d), true).end();
            }
            simpleBlockItem(bloco, centro);
        }

        private void porEstado(Block bloco, String nome) {
            getVariantBuilder(bloco).forAllStates(e -> {
                String n = nome + "_" + e.getValue(EstadoMaquina.PROPRIEDADE).getSerializedName();
                return ConfiguredModel.builder().modelFile(models().cubeAll(n, modLoc("block/" + n))).build();
            });
            simpleBlockItem(bloco, models().getExistingFile(modLoc("block/" + nome + "_parada")));
        }
    }

    private static final class Drops extends BlockLootSubProvider {
        Drops(HolderLookup.Provider registros) {
            super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registros);
        }

        @Override
        protected void generate() {
            Maquinas.TODOS.forEach(b -> dropSelf(b.get()));
            dropSelf(EstruturaCovil.RESPIRADOURO.get()); // o núcleo do covil não tem drop (noLootTable)
            // fortuna e toque de seda, como o minério de ferro
            for (var m : Minerios.TODOS) {
                add(m.pedra().get(), b -> createOreDrop(b, m.bruto().get()));
                add(m.ardosia().get(), b -> createOreDrop(b, m.bruto().get()));
            }
        }

        @Override
        protected Iterable<Block> getKnownBlocks() {
            return java.util.stream.Stream.concat(Maquinas.BLOCOS.getEntries().stream(), Minerios.BLOCOS.getEntries().stream())
                    .map(h -> (Block) h.get()).toList();
        }
    }

    private static final class Ferramentas extends BlockTagsProvider {
        Ferramentas(PackOutput saida, CompletableFuture<HolderLookup.Provider> registros, ExistingFileHelper existentes) {
            super(saida, registros, VaporEscama.MODID, existentes);
        }

        @Override
        protected void addTags(HolderLookup.Provider registros) {
            Block[] todos = Maquinas.TODOS.stream().map(DeferredHolder::get).toArray(Block[]::new);
            tag(BlockTags.MINEABLE_WITH_PICKAXE).add(todos);
            tag(BlockTags.NEEDS_STONE_TOOL).add(todos);
            tag(Maquinas.TAG).add(todos);
            tag(BlockTags.MINEABLE_WITH_PICKAXE).add(EstruturaCovil.RESPIRADOURO.get());

            tag(io.github.dyegotkrd.vaporescama.equipamento.TiersFerramenta.INCORRETO_ORICALCO).addTag(BlockTags.INCORRECT_FOR_IRON_TOOL);
            tag(io.github.dyegotkrd.vaporescama.equipamento.TiersFerramenta.INCORRETO_PRATA_LUNAR).addTag(BlockTags.INCORRECT_FOR_DIAMOND_TOOL);
            for (var m : Minerios.TODOS) {
                Block pedra = m.pedra().get(), ardosia = m.ardosia().get();
                tag(m.tagBloco()).add(pedra, ardosia);
                tag(Tags.Blocks.ORES).addTag(m.tagBloco());
                tag(Tags.Blocks.ORES_IN_GROUND_STONE).add(pedra);
                tag(Tags.Blocks.ORES_IN_GROUND_DEEPSLATE).add(ardosia);
                tag(BlockTags.MINEABLE_WITH_PICKAXE).add(pedra, ardosia);
                tag(m.nivel()).add(pedra, ardosia);
            }
        }
    }

    /** Tags de item dos minérios: cópia das de bloco (c:ores/*) mais bruto, pó e lingote, cada uma dentro da tag-pai. */
    private static final class TagsItens extends ItemTagsProvider {
        TagsItens(PackOutput saida, CompletableFuture<HolderLookup.Provider> registros,
                  CompletableFuture<net.minecraft.data.tags.TagsProvider.TagLookup<Block>> blocos, ExistingFileHelper existentes) {
            super(saida, registros, blocos, VaporEscama.MODID, existentes);
        }

        @Override
        protected void addTags(HolderLookup.Provider registros) {
            copy(Tags.Blocks.ORES, Tags.Items.ORES);
            copy(Tags.Blocks.ORES_IN_GROUND_STONE, Tags.Items.ORES_IN_GROUND_STONE);
            copy(Tags.Blocks.ORES_IN_GROUND_DEEPSLATE, Tags.Items.ORES_IN_GROUND_DEEPSLATE);
            // O tridente é lâmina (PLAN-0029, pergunta 4): a arma de água do jogo base, com o corte do jogo base (0).
            tag(Equipamento.LAMINAS).addTag(ItemTags.SWORDS).addTag(ItemTags.AXES).add(Equipamentos.LAMINA_DE_CHIFRE.get()).add(net.minecraft.world.item.Items.TRIDENT);
            tag(ItemTags.SWORDS).add(Equipamentos.LAMINA.get());
            tag(Equipamento.MARTELOS).add(Items.MACE).add(Equipamentos.MARTELO.get());
            tag(ItemTags.WEAPON_ENCHANTABLE).add(Equipamentos.MARTELO.get());
            tag(ItemTags.HEAD_ARMOR).add(Equipamentos.CAPACETE_DE_ADAMANTINO.get());
            tag(ItemTags.CHEST_ARMOR).add(Equipamentos.PEITORAL_DE_ADAMANTINO.get());
            tag(ItemTags.LEG_ARMOR).add(Equipamentos.CALCAS_DE_ADAMANTINO.get());
            tag(ItemTags.FOOT_ARMOR).add(Equipamentos.BOTAS_DE_ADAMANTINO.get());
            tag(ItemTags.PICKAXES).add(Equipamentos.PICARETA_DE_ORICALCO.get());
            tag(ItemTags.AXES).add(Equipamentos.MACHADO_DE_ORICALCO.get());
            tag(ItemTags.SHOVELS).add(Equipamentos.PA_DE_ORICALCO.get());
            tag(ItemTags.HOES).add(Equipamentos.ENXADA_DE_ORICALCO.get());
            tag(ItemTags.DURABILITY_ENCHANTABLE).add(Equipamentos.MARTELO.get());
            // Revisão rodada 1: tags comuns para outros mods; Afiação no martelo (na bigorna: a mesa usa #sword_enchantable).
            tag(ItemTags.SHARP_WEAPON_ENCHANTABLE).add(Equipamentos.MARTELO.get());
            tag(Tags.Items.MELEE_WEAPON_TOOLS).add(Equipamentos.LAMINA.get(), Equipamentos.MARTELO.get(), Equipamentos.MACHADO_DE_ORICALCO.get());
            tag(Tags.Items.MINING_TOOL_TOOLS).add(Equipamentos.PICARETA_DE_ORICALCO.get());
            tag(Tags.Items.RANGED_WEAPON_TOOLS).add(Equipamentos.PISTOLA_DE_PEDERNEIRA.get(), Equipamentos.MOSQUETE_A_VAPOR.get());
            tag(Tags.Items.TOOLS_MACE).add(Equipamentos.MARTELO.get());
            // PLAN-0031: o montante segue a lâmina (#swords, logo vaporescama:laminas) e a marreta o martelo.
            tag(ItemTags.SWORDS).add(Equipamentos.MONTANTE.get());
            tag(Equipamento.MARTELOS).add(Equipamentos.MARRETA.get());
            tag(ItemTags.WEAPON_ENCHANTABLE).add(Equipamentos.MARRETA.get());
            tag(ItemTags.DURABILITY_ENCHANTABLE).add(Equipamentos.MARRETA.get());
            tag(ItemTags.SHARP_WEAPON_ENCHANTABLE).add(Equipamentos.MARRETA.get());
            tag(Tags.Items.TOOLS_MACE).add(Equipamentos.MARRETA.get());
            tag(Tags.Items.MELEE_WEAPON_TOOLS).add(Equipamentos.MONTANTE.get(), Equipamentos.MARRETA.get(), Equipamentos.MACHADO_DE_PRATA_LUNAR.get());
            tag(Tags.Items.MINING_TOOL_TOOLS).add(Equipamentos.PICARETA_DE_PRATA_LUNAR.get());
            tag(ItemTags.PICKAXES).add(Equipamentos.PICARETA_DE_PRATA_LUNAR.get());
            tag(ItemTags.AXES).add(Equipamentos.MACHADO_DE_PRATA_LUNAR.get());
            tag(ItemTags.SHOVELS).add(Equipamentos.PA_DE_PRATA_LUNAR.get());
            tag(ItemTags.HOES).add(Equipamentos.ENXADA_DE_PRATA_LUNAR.get());
            tag(ItemTags.HEAD_ARMOR).add(Equipamentos.ARMADURA_DE_PRATA_LUNAR.get(0).get());
            tag(ItemTags.CHEST_ARMOR).add(Equipamentos.ARMADURA_DE_PRATA_LUNAR.get(1).get());
            tag(ItemTags.LEG_ARMOR).add(Equipamentos.ARMADURA_DE_PRATA_LUNAR.get(2).get());
            tag(ItemTags.FOOT_ARMOR).add(Equipamentos.ARMADURA_DE_PRATA_LUNAR.get(3).get());
            tag(io.github.dyegotkrd.vaporescama.ajuste.BancadaAjusteBE.REMOVEDORES).add(Items.SHEARS);
            for (var m : Minerios.TODOS) {
                copy(m.tagBloco(), m.tagItem("ores"));
                filha(Tags.Items.RAW_MATERIALS, m.tagItem("raw_materials"), m.bruto().get());
                filha(Tags.Items.DUSTS, m.tagItem("dusts"), m.po().get());
                filha(Tags.Items.INGOTS, m.tagItem("ingots"), m.lingote().get());
            }
            Minerios.POS_DO_JOGO_BASE.forEach(p -> filha(Tags.Items.DUSTS, p.tagItem("dusts"), p.po().get()));
            var drops = tag(io.github.dyegotkrd.vaporescama.entidade.Mobs.TAG_DROPS);
            io.github.dyegotkrd.vaporescama.entidade.Mobs.DROPS.forEach(d -> drops.add(d.get()));
            drops.add(VaporEscama.CARCACA_DE_CALDRAX.get(), VaporEscama.ESCAMA_TERMICA.get(), Maquinas.GLANDULA_DE_PRESSAO.get(),
                    VaporEscama.OLEO_DE_CALDRAX.get(), VaporEscama.CHIFRE_INCANDESCENTE.get(), VaporEscama.PONTA_DE_CAUDA.get());
            // Aranha (PLAN-0025): só os que já têm uso; cabo, garra e válvula entram quando o PLAN-0031/0032 der o uso.
            drops.add(VaporEscama.CARCACA_DE_ARANHA_CALDEIRA.get(), Maquinas.CORACAO_DE_PRESSAO.get(), VaporEscama.FIANDEIRA.get());
            // Colosso (PLAN-0033): todos têm uso (bancada, triturador, montadora, reforço)
            drops.add(VaporEscama.CARCACA_DE_COLOSSO.get(), VaporEscama.NUCLEO_DA_FORNALHA.get(), VaporEscama.ESCORIA_DE_FORNALHA.get(),
                    VaporEscama.BRACO_PISTAO.get(), VaporEscama.PORTA_DA_FORNALHA.get());
            // Toupeira-broca (PLAN-0036): carcaça (dissecação) e sebo (isca); broca, garra e couro entram com o uso do PLAN-0031.
            drops.add(io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.CARCACA.get(), io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.SEBO.get());
            // Leviatã (PLAN-0034): carcaça e óleo; barbatana, bolsa e bexiga entram quando o PLAN-0031 der o uso.
            drops.add(io.github.dyegotkrd.vaporescama.entidade.Leviatas.CARCACA_DE_LEVIATA.get(), io.github.dyegotkrd.vaporescama.entidade.Leviatas.OLEO_DE_LEVIATA.get());
            // Vespa (PLAN-0035): o giroscópio fica de fora até o PLAN-0032 ter peça de arma de fogo
            drops.add(VaporEscama.CARCACA_DE_VESPA_RAINHA.get(), VaporEscama.CERA_DE_LATAO.get(), VaporEscama.ASA_DE_LATAO.get(), VaporEscama.FERRAO_DE_LATAO.get());
        }

        private void filha(TagKey<Item> pai, TagKey<Item> t, Item item) {
            tag(t).add(item);
            tag(pai).addTag(t);
        }
    }

    private static final class Receitas extends RecipeProvider {
        Receitas(PackOutput saida, CompletableFuture<HolderLookup.Provider> registros) {
            super(saida, registros);
        }

        /** Peça de armadura: A é o lingote do material, E o de ferro estelar. */
        private static void armadura(RecipeOutput saida, Item item, TagKey<Item> material, TagKey<Item> estelar, String... linhas) {
            var r = ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, item);
            for (String l : linhas) {
                r.pattern(l);
            }
            r.define('A', material).define('E', estelar).unlockedBy("tem_material", has(material)).save(saida);
        }

        /** Ferramenta na forma do jogo base: O é o lingote, S o graveto. */
        private static void ferramenta(RecipeOutput saida, Item item, TagKey<Item> lingote, String... linhas) {
            var r = ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, item);
            for (String l : linhas) {
                r.pattern(l);
            }
            r.define('O', lingote).define('S', Items.STICK).unlockedBy("tem_lingote", has(lingote)).save(saida);
        }

        @Override
        protected void buildRecipes(RecipeOutput saida) {
            // Diário de campo (PLAN-0011): barato de propósito, é o guia da primeira hora; a tecla abre sem ele.
            net.minecraft.data.recipes.ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, VaporEscama.DIARIO_DE_CAMPO.get())
                    .requires(Items.BOOK).requires(Tags.Items.INGOTS_COPPER).unlockedBy("tem_livro", has(Items.BOOK)).save(saida);
            // Bússola de vapor (PLAN-0014): o respiradouro só nasce no covil, então a primeira bússola vem do primeiro covil.
            ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, VaporEscama.BUSSOLA_DE_VAPOR.get()).pattern(" R ").pattern("CBC")
                    .define('R', io.github.dyegotkrd.vaporescama.covil.EstruturaCovil.RESPIRADOURO.get()).define('C', Tags.Items.INGOTS_COPPER)
                    .define('B', Items.COMPASS).unlockedBy("tem_respiradouro", has(io.github.dyegotkrd.vaporescama.covil.EstruturaCovil.RESPIRADOURO.get()))
                    .save(saida);
            // Bússola de pressão (PLAN-0025, proposta): tudo do tier 1; a glândula prova que o Caldrax caiu, e ela acha a primeira mina.
            net.minecraft.data.recipes.ShapelessRecipeBuilder.shapeless(RecipeCategory.TOOLS, VaporEscama.BUSSOLA_DE_PRESSAO.get())
                    .requires(VaporEscama.BUSSOLA_DE_VAPOR.get()).requires(Maquinas.GLANDULA_DE_PRESSAO.get())
                    .requires(net.minecraft.world.item.crafting.Ingredient.of(Minerios.ORICALCO.tagItem("ingots")), 4)
                    .unlockedBy("tem_bussola", has(VaporEscama.BUSSOLA_DE_VAPOR.get())).save(saida);
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, Maquinas.TUBO.get(), 8).pattern("CCC")
                    .define('C', Tags.Items.INGOTS_COPPER).unlockedBy("tem_cobre", has(Tags.Items.INGOTS_COPPER)).save(saida);
            // A glândula de pressão é o núcleo da caldeira: sem caçar o Caldrax, não há vapor (GDD, seção 7).
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, Maquinas.CALDEIRA.get()).pattern("CTC").pattern("CGC").pattern("CFC")
                    .define('C', Tags.Items.INGOTS_COPPER).define('T', Maquinas.TUBO.get())
                    .define('G', Maquinas.GLANDULA_DE_PRESSAO.get()).define('F', Items.FURNACE)
                    .unlockedBy("tem_glandula", has(Maquinas.GLANDULA_DE_PRESSAO.get())).save(saida);
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, Maquinas.MANOMETRO.get()).pattern(" G ").pattern("CRC").pattern(" T ")
                    .define('G', Tags.Items.GLASS_PANES).define('C', Tags.Items.INGOTS_COPPER).define('R', Items.CLOCK)
                    .define('T', Maquinas.TUBO.get()).unlockedBy("tem_tubo", has(Maquinas.TUBO.get())).save(saida);
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, Maquinas.VALVULA.get()).pattern(" L ").pattern("ITI")
                    .define('L', Items.LEVER).define('I', Tags.Items.INGOTS_IRON).define('T', Maquinas.TUBO.get())
                    .unlockedBy("tem_tubo", has(Maquinas.TUBO.get())).save(saida);
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, Maquinas.TRITURADOR.get()).pattern("IPI").pattern("FTF").pattern("III")
                    .define('I', Tags.Items.INGOTS_IRON).define('P', Items.PISTON).define('F', Items.FLINT)
                    .define('T', Maquinas.TUBO.get()).unlockedBy("tem_tubo", has(Maquinas.TUBO.get())).save(saida);
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, Maquinas.CONVERSOR.get()).pattern("CRC").pattern("RTR").pattern("III")
                    .define('C', Tags.Items.INGOTS_COPPER).define('R', Tags.Items.DUSTS_REDSTONE).define('I', Tags.Items.INGOTS_IRON)
                    .define('T', Maquinas.TUBO.get()).unlockedBy("tem_tubo", has(Maquinas.TUBO.get())).save(saida);
            // Provisórias (PLAN-0006): o Dyego ajusta o custo na avaliação.
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, Maquinas.FORNALHA.get()).pattern("III").pattern("IFI").pattern("ITI")
                    .define('I', Tags.Items.INGOTS_IRON).define('F', Items.FURNACE).define('T', Maquinas.TUBO.get())
                    .unlockedBy("tem_tubo", has(Maquinas.TUBO.get())).save(saida);
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, Maquinas.TANQUE.get()).pattern("CCC").pattern("CTC").pattern("CCC")
                    .define('C', Tags.Items.INGOTS_COPPER).define('T', Maquinas.TUBO.get())
                    .unlockedBy("tem_tubo", has(Maquinas.TUBO.get())).save(saida);
            // PLAN-0007: a bancada é feita com peças do Caldrax (D8), mas sem glândula nem chifre: a primeira morte
            // precisa bastar para a caldeira e a lâmina. Duas escamas: a loot table garante no mínimo duas.
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, Maquinas.BANCADA.get()).pattern("EIE").pattern("ITI").pattern("III")
                    .define('E', VaporEscama.ESCAMA_TERMICA.get()).define('I', Tags.Items.INGOTS_IRON).define('T', Maquinas.TUBO.get())
                    .unlockedBy("tem_escama", has(VaporEscama.ESCAMA_TERMICA.get())).save(saida);
            // PLAN-0007: chassi na mesa de trabalho com ferro e tubo; o PLAN-0009 troca o ferro pelo oricalco.
            ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, Equipamentos.CHASSI.get()).pattern(" I ").pattern("ITI").pattern(" I ")
                    .define('I', Tags.Items.INGOTS_IRON).define('T', Maquinas.TUBO.get())
                    .unlockedBy("tem_tubo", has(Maquinas.TUBO.get())).save(saida);
            // PLAN-0009: a lâmina de chifre fica sem receita (item legado); as armas saem da montadora. Receita proposta;
            // a glândula dá destino à segunda glândula (revisão, rodada 1).
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, Maquinas.MONTADORA.get()).pattern("TIT").pattern("ICI").pattern("IGI")
                    .define('I', Tags.Items.INGOTS_IRON).define('T', Maquinas.TUBO.get()).define('C', Equipamentos.CHASSI.get())
                    .define('G', Maquinas.GLANDULA_DE_PRESSAO.get())
                    .unlockedBy("tem_chassi", has(Equipamentos.CHASSI.get())).save(saida);
            // PLAN-0009, Fase 5: partes e ferramentas de oricalco, sempre pela tag do lingote.
            var oricalco = Minerios.ORICALCO.tagItem("ingots");
            ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, Equipamentos.CHASSI_DE_ORICALCO.get()).pattern(" O ").pattern("OTO").pattern(" O ")
                    .define('O', oricalco).define('T', Maquinas.TUBO.get()).unlockedBy("tem_oricalco", has(oricalco)).save(saida);
            ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, Equipamentos.EMPUNHADURA_DE_ORICALCO.get()).pattern("O").pattern("S").pattern("O")
                    .define('O', oricalco).define('S', Items.STICK).unlockedBy("tem_oricalco", has(oricalco)).save(saida);
            // PLAN-0010 (Fase 8 do PLAN-0009): a engrenagem do soldado no chassi; a mola do cão no cabo (graveto ou oricalco).
            net.minecraft.data.recipes.ShapelessRecipeBuilder.shapeless(RecipeCategory.COMBAT, Equipamentos.CHASSI_ENGRENADO.get())
                    .requires(Equipamentos.CHASSI.get()).requires(io.github.dyegotkrd.vaporescama.entidade.Mobs.ENGRENAGEM.get())
                    .unlockedBy("tem_engrenagem", has(io.github.dyegotkrd.vaporescama.entidade.Mobs.ENGRENAGEM.get())).save(saida);
            net.minecraft.data.recipes.ShapelessRecipeBuilder.shapeless(RecipeCategory.COMBAT, Equipamentos.EMPUNHADURA_DE_MOLA.get())
                    .requires(net.minecraft.world.item.crafting.Ingredient.of(Items.STICK, Equipamentos.EMPUNHADURA_DE_ORICALCO.get()))
                    .requires(io.github.dyegotkrd.vaporescama.entidade.Mobs.MOLA.get())
                    .unlockedBy("tem_mola", has(io.github.dyegotkrd.vaporescama.entidade.Mobs.MOLA.get())).save(saida);
            ferramenta(saida, Equipamentos.PICARETA_DE_ORICALCO.get(), oricalco, "OOO", " S ", " S ");
            ferramenta(saida, Equipamentos.MACHADO_DE_ORICALCO.get(), oricalco, "OO", "OS", " S");
            ferramenta(saida, Equipamentos.PA_DE_ORICALCO.get(), oricalco, "O", "S", "S");
            ferramenta(saida, Equipamentos.ENXADA_DE_ORICALCO.get(), oricalco, "OO", " S", " S");
            // PLAN-0009, Fase 6: armadura de adamantino com um lingote de ferro estelar no lugar do vão do jogo base.
            var adamantino = Minerios.ADAMANTINO.tagItem("ingots");
            var estelar = Minerios.FERRO_ESTELAR.tagItem("ingots");
            armadura(saida, Equipamentos.CAPACETE_DE_ADAMANTINO.get(), adamantino, estelar, "AAA", "AEA");
            armadura(saida, Equipamentos.PEITORAL_DE_ADAMANTINO.get(), adamantino, estelar, "AEA", "AAA", "AAA");
            armadura(saida, Equipamentos.CALCAS_DE_ADAMANTINO.get(), adamantino, estelar, "AAA", "AEA", "A A");
            armadura(saida, Equipamentos.BOTAS_DE_ADAMANTINO.get(), adamantino, estelar, "AEA", "A A");
            // Proposta: lingotes de oricalco, um tubo, uma bigorna e duas escamas (destino da escama, revisão, rodada 1).
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, Maquinas.AJUSTE.get()).pattern("OTO").pattern("EBE").pattern("OOO")
                    .define('O', Minerios.ORICALCO.tagItem("ingots")).define('T', Maquinas.TUBO.get()).define('B', Items.ANVIL)
                    .define('E', VaporEscama.ESCAMA_TERMICA.get())
                    .unlockedBy("tem_oricalco", has(Minerios.ORICALCO.tagItem("ingots"))).save(saida);
            // PLAN-0031: ferramentas e armadura de prata lunar; um lingote de adamantino no lugar do de ferro estelar.
            // As quatro partes de prata lunar saem só da forja a vapor (PLAN-0041, recipe/forja/).
            var prata = Minerios.PRATA_LUNAR.tagItem("ingots");
            ferramenta(saida, Equipamentos.PICARETA_DE_PRATA_LUNAR.get(), prata, "OOO", " S ", " S ");
            ferramenta(saida, Equipamentos.MACHADO_DE_PRATA_LUNAR.get(), prata, "OO", "OS", " S");
            ferramenta(saida, Equipamentos.PA_DE_PRATA_LUNAR.get(), prata, "O", "S", "S");
            ferramenta(saida, Equipamentos.ENXADA_DE_PRATA_LUNAR.get(), prata, "OO", " S", " S");
            var armaduraPrata = Equipamentos.ARMADURA_DE_PRATA_LUNAR;
            armadura(saida, armaduraPrata.get(0).get(), prata, adamantino, "AAA", "AEA");
            armadura(saida, armaduraPrata.get(1).get(), prata, adamantino, "AEA", "AAA", "AAA");
            armadura(saida, armaduraPrata.get(2).get(), prata, adamantino, "AAA", "AEA", "A A");
            armadura(saida, armaduraPrata.get(3).get(), prata, adamantino, "AEA", "A A");
            medias(saida, estelar);
            logistica(saida, Minerios.CINABRIO.tagItem("ingots"));
            montarias(saida); // PLAN-0037
            fluido(saida);
            gas(saida);
            armasDeFogo(saida);
            forja(saida);
        }

        /**
         * Gás e 4x (PLAN-0030). Bancada do tier 2, provisória: a do tier 1 no centro, cinábrio em volta (o mesmo das
         * máquinas de fluido do PLAN-0026) e um tanque de fluido. Lavadora: uma receita por metal, bruto por tag + 100 mB
         * de gás reagente → 4 pós.
         */
        private static void gas(RecipeOutput saida) {
            var cinabrio = Minerios.CINABRIO.tagItem("ingots");
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, Maquinas.BANCADA_MEDIA.get()).pattern("CTC").pattern("CBC").pattern("CCC")
                    .define('C', cinabrio).define('T', Maquinas.TANQUE_FLUIDO.get()).define('B', Maquinas.BANCADA.get())
                    .unlockedBy("tem_cinabrio", has(cinabrio)).save(saida);
            var gas = new net.neoforged.neoforge.fluids.FluidStack(io.github.dyegotkrd.vaporescama.fluido.Gases.REAGENTE.get(), 100);
            for (var m : Minerios.TODOS) {
                lavar(saida, m.id() + "_bruto_reagente", m.tagItem("raw_materials"), new net.minecraft.world.item.ItemStack(m.po().get(), 4), gas);
            }
            for (var p : Minerios.POS_DO_JOGO_BASE) {
                lavar(saida, p.id() + "_bruto_reagente", p.tagItem("raw_materials"), new net.minecraft.world.item.ItemStack(p.po().get(), 4), gas);
            }
        }

        /**
         * Fluido e lavadora (PLAN-0026). Fabricação provisória com o lingote de cinábrio (PLAN-0023) e o tubo reforçado
         * (PLAN-0022); o Dyego ajusta o custo na avaliação. Lavadora: uma receita por metal, bruto por tag + 250 mB de
         * água → 3 pós.
         */
        private static void fluido(RecipeOutput saida) {
            var cinabrio = Minerios.CINABRIO.tagItem("ingots");
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, Maquinas.TUBO_FLUIDO.get(), 8).pattern("CCC").pattern("VVV").pattern("CCC")
                    .define('C', Tags.Items.INGOTS_COPPER).define('V', Tags.Items.GLASS_PANES)
                    .unlockedBy("tem_cobre", has(Tags.Items.INGOTS_COPPER)).save(saida);
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, Maquinas.TANQUE_FLUIDO.get()).pattern("CVC").pattern("VBV").pattern("CVC")
                    .define('C', cinabrio).define('V', Tags.Items.GLASS_PANES).define('B', Items.BUCKET)
                    .unlockedBy("tem_cinabrio", has(cinabrio)).save(saida);
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, Maquinas.BOMBA.get()).pattern("CTC").pattern("FPF").pattern("CTC")
                    .define('C', cinabrio).define('T', Maquinas.TUBO_REFORCADO.get()).define('F', Maquinas.TUBO_FLUIDO.get())
                    .define('P', Items.PISTON).unlockedBy("tem_cinabrio", has(cinabrio)).save(saida);
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, Maquinas.LAVADORA.get()).pattern("CFC").pattern("BKB").pattern("CTC")
                    .define('C', cinabrio).define('F', Maquinas.TUBO_FLUIDO.get()).define('B', Items.BUCKET)
                    .define('K', Maquinas.TRITURADOR.get()).define('T', Maquinas.TUBO_REFORCADO.get())
                    .unlockedBy("tem_cinabrio", has(cinabrio)).save(saida);
            var agua = new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 250);
            for (var m : Minerios.TODOS) {
                lavar(saida, m.id(), m.tagItem("raw_materials"), new net.minecraft.world.item.ItemStack(m.po().get(), 3), agua);
            }
            for (var p : Minerios.POS_DO_JOGO_BASE) {
                lavar(saida, p.id(), p.tagItem("raw_materials"), new net.minecraft.world.item.ItemStack(p.po().get(), 3), agua);
            }
        }

        private static void lavar(RecipeOutput saida, String nome, TagKey<Item> bruto, net.minecraft.world.item.ItemStack pos,
                                  net.neoforged.neoforge.fluids.FluidStack fluido) {
            saida.accept(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "lavadora/" + nome),
                    new io.github.dyegotkrd.vaporescama.maquina.ReceitaLavadora(net.minecraft.world.item.crafting.Ingredient.of(bruto), fluido.copy(),
                            pos, 0), null);
        }

        /** Armas de fogo (PLAN-0032), proposta: prata lunar no cano, pederneira, coronha de tábua; o mosquete leva tubo reforçado e válvula. */
        private static void armasDeFogo(RecipeOutput saida) {
            var prata = Minerios.PRATA_LUNAR.tagItem("ingots");
            ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, Equipamentos.PISTOLA_DE_PEDERNEIRA.get()).pattern("PT").pattern("FW")
                    .define('P', prata).define('T', Maquinas.TUBO.get()).define('F', Items.FLINT).define('W', net.minecraft.tags.ItemTags.PLANKS)
                    .unlockedBy("tem_prata_lunar", has(prata)).save(saida);
            ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, Equipamentos.MOSQUETE_A_VAPOR.get()).pattern("PRR").pattern("FVW")
                    .define('P', prata).define('R', Maquinas.TUBO_REFORCADO.get()).define('F', Items.FLINT)
                    .define('V', Maquinas.VALVULA.get()).define('W', net.minecraft.tags.ItemTags.PLANKS)
                    .unlockedBy("tem_prata_lunar", has(prata)).save(saida);
        }

        /**
         * Forja a vapor e moldes (PLAN-0041), provisórias. Molde: 4 cinábrios em cruz em volta de um item que lembra a forma.
         * Forja: cinábrio, tubo reforçado, bigorna e a fornalha a vapor, na âncora da bancada de ajuste.
         */
        private static void forja(RecipeOutput saida) {
            var cinabrio = Minerios.CINABRIO.tagItem("ingots");
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, Maquinas.FORJA.get()).pattern("CTC").pattern("CBC").pattern("CFC")
                    .define('C', cinabrio).define('T', Maquinas.TUBO_REFORCADO.get()).define('B', Items.ANVIL).define('F', Maquinas.FORNALHA.get())
                    .unlockedBy("tem_cinabrio", has(cinabrio)).save(saida);
            java.util.Map<Item, net.minecraft.world.level.ItemLike> forma = java.util.Map.of(
                    Equipamentos.MOLDE_DE_CHASSI.get(), Equipamentos.CHASSI.get(), Equipamentos.MOLDE_DE_EMPUNHADURA.get(), Items.STICK,
                    Equipamentos.MOLDE_DE_GUARDA.get(), Items.IRON_BARS, Equipamentos.MOLDE_DE_POMO.get(), Items.IRON_NUGGET);
            for (var molde : Equipamentos.MOLDES) {
                ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, molde.get()).pattern(" C ").pattern("CXC").pattern(" C ")
                        .define('C', cinabrio).define('X', forma.get(molde.get())).unlockedBy("tem_cinabrio", has(cinabrio)).save(saida);
            }
        }

        /**
         * Aparato de média pressão (PLAN-0022), provisório: a peça do tier 1 com ferro estelar. Quem entrar por último,
         * este plano ou o PLAN-0023, troca o ferro estelar pelo cinábrio. Quem trava a progressão é o coração de pressão.
         */
        private static void medias(RecipeOutput saida, TagKey<Item> estelar) {
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, Maquinas.TUBO_REFORCADO.get(), 8).pattern("TTT").pattern("TET").pattern("TTT")
                    .define('T', Maquinas.TUBO.get()).define('E', estelar).unlockedBy("tem_estelar", has(estelar)).save(saida);
            reforcar(saida, Maquinas.VALVULA_REFORCADA.get(), Maquinas.VALVULA.get(), estelar);
            // Torreta de rebites (PLAN-0040), provisória: só itens que já existem (aparato médio e drops dos mobs).
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, Maquinas.TORRETA.get()).pattern("PEP").pattern("TVT").pattern("PEP")
                    .define('P', io.github.dyegotkrd.vaporescama.entidade.Mobs.PLACA_REBITADA.get())
                    .define('E', io.github.dyegotkrd.vaporescama.entidade.Mobs.ENGRENAGEM.get())
                    .define('T', Maquinas.TUBO_REFORCADO.get()).define('V', Maquinas.VALVULA_REFORCADA.get())
                    .unlockedBy("tem_valvula_reforcada", has(Maquinas.VALVULA_REFORCADA.get())).save(saida);
            net.minecraft.data.recipes.ShapelessRecipeBuilder.shapeless(RecipeCategory.COMBAT, io.github.dyegotkrd.vaporescama.entidade.Mobs.DRONE_CHAMARIZ.get())
                    .requires(io.github.dyegotkrd.vaporescama.entidade.Mobs.ENGRENAGEM.get(), 2)
                    .requires(io.github.dyegotkrd.vaporescama.entidade.Mobs.PLACA_REBITADA.get()).requires(estelar)
                    .unlockedBy("tem_engrenagem", has(io.github.dyegotkrd.vaporescama.entidade.Mobs.ENGRENAGEM.get())).save(saida);
            reforcar(saida, Maquinas.MANOMETRO_REFORCADO.get(), Maquinas.MANOMETRO.get(), estelar);
            reforcar(saida, Maquinas.TRITURADOR_MEDIO.get(), Maquinas.TRITURADOR.get(), estelar);
            reforcar(saida, Maquinas.FORNALHA_MEDIA.get(), Maquinas.FORNALHA.get(), estelar);
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, Maquinas.CALDEIRA_MEDIA.get()).pattern("ETE").pattern("ECE").pattern("EKE")
                    .define('E', estelar).define('T', Maquinas.TUBO_REFORCADO.get()).define('C', Maquinas.CORACAO_DE_PRESSAO.get())
                    .define('K', Maquinas.CALDEIRA.get()).unlockedBy("tem_coracao", has(Maquinas.CORACAO_DE_PRESSAO.get())).save(saida);
            net.minecraft.data.recipes.ShapelessRecipeBuilder.shapeless(RecipeCategory.REDSTONE, Maquinas.REDUTOR.get())
                    .requires(Maquinas.VALVULA.get()).requires(Maquinas.TUBO_REFORCADO.get()).requires(estelar)
                    .unlockedBy("tem_estelar", has(estelar)).save(saida);
        }

        /** Logística do tier 2 (PLAN-0027), com o cinábrio do PLAN-0023. Proposta, como os números. */
        /**
         * PLAN-0037: as montarias na mesa de trabalho, com as peças dos mobs do tier 2 (proposta; o Dyego ajusta o custo).
         * Andarilho: tendões do tecelão, casco do operário, lubrificante do zangão, molas, engrenagem e o chassi de oricalco.
         * Arraia: motor da enguia, hélice da piranha, flutuadores da sanguessuga, casco do caranguejo e cobre.
         */
        private static void montarias(RecipeOutput saida) {
            ShapedRecipeBuilder.shaped(RecipeCategory.TRANSPORTATION, io.github.dyegotkrd.vaporescama.entidade.Montarias.ITEM_ANDARILHO.get())
                    .pattern("PFP").pattern("COC").pattern("MEM")
                    .define('P', io.github.dyegotkrd.vaporescama.entidade.Mobs.PLACA_DE_FORNALHA.get()).define('F', io.github.dyegotkrd.vaporescama.entidade.Mobs.FAVO_DE_OLEO.get()).define('C', io.github.dyegotkrd.vaporescama.entidade.Mobs.CABO_TRANCADO.get())
                    .define('O', Equipamentos.CHASSI_DE_ORICALCO.get()).define('M', io.github.dyegotkrd.vaporescama.entidade.Mobs.MOLA.get()).define('E', io.github.dyegotkrd.vaporescama.entidade.Mobs.ENGRENAGEM.get())
                    .unlockedBy("tem_cabo", has(io.github.dyegotkrd.vaporescama.entidade.Mobs.CABO_TRANCADO.get())).save(saida);
            ShapedRecipeBuilder.shaped(RecipeCategory.TRANSPORTATION, io.github.dyegotkrd.vaporescama.entidade.Montarias.ITEM_ARRAIA.get())
                    .pattern("SBS").pattern("XIX").pattern("NIN")
                    .define('S', io.github.dyegotkrd.vaporescama.entidade.Mobs.PLACA_DE_ESCAFANDRO.get()).define('B', io.github.dyegotkrd.vaporescama.entidade.Mobs.BOBINA_DE_ENGUIA.get()).define('X', io.github.dyegotkrd.vaporescama.entidade.Mobs.BEXIGA_DE_AR.get())
                    .define('N', io.github.dyegotkrd.vaporescama.entidade.Mobs.NADADEIRA_DE_LATAO.get()).define('I', Tags.Items.INGOTS_COPPER)
                    .unlockedBy("tem_bobina", has(io.github.dyegotkrd.vaporescama.entidade.Mobs.BOBINA_DE_ENGUIA.get())).save(saida);
        }

        private static void logistica(RecipeOutput saida, TagKey<Item> cinabrio) {
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, Maquinas.TUBO_ITEM.get(), 8).pattern("CGC")
                    .define('C', cinabrio).define('G', Tags.Items.GLASS_PANES).unlockedBy("tem_cinabrio", has(cinabrio)).save(saida);
            net.minecraft.data.recipes.ShapelessRecipeBuilder.shapeless(RecipeCategory.REDSTONE, Maquinas.TUBO_FILTRO.get())
                    .requires(Maquinas.TUBO_ITEM.get()).requires(Items.IRON_BARS)
                    .unlockedBy("tem_tubo_item", has(Maquinas.TUBO_ITEM.get())).save(saida);
            ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, Maquinas.EXTRATOR.get()).pattern("CTC").pattern("PHP").pattern("CCC")
                    .define('C', cinabrio).define('T', Maquinas.TUBO_REFORCADO.get()).define('P', Items.PISTON).define('H', Items.HOPPER)
                    .unlockedBy("tem_cinabrio", has(cinabrio)).save(saida);
        }

        /** Peça do tier 1 + um lingote de ferro estelar = a reforçada. */
        private static void reforcar(RecipeOutput saida, net.minecraft.world.level.ItemLike reforcada, net.minecraft.world.level.ItemLike comum,
                                     TagKey<Item> estelar) {
            net.minecraft.data.recipes.ShapelessRecipeBuilder.shapeless(RecipeCategory.REDSTONE, reforcada).requires(comum).requires(estelar)
                    .unlockedBy("tem_estelar", has(estelar)).save(saida);
        }
    }

    /** Gás na tag comum de gases (PLAN-0030), para outros mods tratarem como gás. */
    private static final class TagsFluidos extends net.minecraft.data.tags.FluidTagsProvider {
        TagsFluidos(PackOutput saida, CompletableFuture<HolderLookup.Provider> registros, ExistingFileHelper existentes) {
            super(saida, registros, VaporEscama.MODID, existentes);
        }

        @Override
        protected void addTags(HolderLookup.Provider registros) {
            tag(Tags.Fluids.GASEOUS).add(io.github.dyegotkrd.vaporescama.fluido.Gases.REAGENTE.get(),
                    io.github.dyegotkrd.vaporescama.fluido.Gases.REAGENTE_CORRENTE.get());
        }
    }
}
