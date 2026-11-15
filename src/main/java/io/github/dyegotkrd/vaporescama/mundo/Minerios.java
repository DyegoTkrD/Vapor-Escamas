package io.github.dyegotkrd.vaporescama.mundo;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/**
 * Minérios do tier 1 (PLAN-0008). Bloco sem XP, com as propriedades do minério de ferro; o XP vem da fundição (JSON).
 * Geração em data/vaporescama/worldgen/ e neoforge/biome_modifier/; o triturador dá 2 pós por bruto (recipe/triturador/).
 */
public final class Minerios {
    private Minerios() {}

    public static final DeferredRegister.Blocks BLOCOS = DeferredRegister.createBlocks(VaporEscama.MODID);
    public static final DeferredRegister.Items ITENS = DeferredRegister.createItems(VaporEscama.MODID);

    /** Os cinco objetos de um minério de metal e o nível de picareta que ele pede (tag do jogo base). */
    public record Minerio(String id, TagKey<Block> nivel, DeferredBlock<Block> pedra, DeferredBlock<Block> ardosia,
                          DeferredItem<Item> bruto, DeferredItem<Item> po, DeferredItem<Item> lingote) {
        public TagKey<Block> tagBloco() {
            return BlockTags.create(c("ores/" + id));
        }

        /** {@code c:<grupo>/<id>}: ores, raw_materials, dusts, ingots. */
        public TagKey<Item> tagItem(String grupo) {
            return ItemTags.create(c(grupo + "/" + id));
        }
    }

    public static ResourceLocation c(String caminho) {
        return ResourceLocation.fromNamespaceAndPath("c", caminho);
    }

    private static Minerio minerio(String id, TagKey<Block> nivel) {
        DeferredBlock<Block> pedra = BLOCOS.register(id + "_ore", () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE)));
        DeferredBlock<Block> ardosia = BLOCOS.register("deepslate_" + id + "_ore",
                () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_IRON_ORE)));
        ITENS.registerSimpleBlockItem(pedra); // antes do bruto: a aba criativa lista na ordem do registro
        ITENS.registerSimpleBlockItem(ardosia);
        return new Minerio(id, nivel, pedra, ardosia, ITENS.registerSimpleItem("raw_" + id),
                ITENS.registerSimpleItem(id + "_dust"), ITENS.registerSimpleItem(id + "_ingot"));
    }

    /** Ferramentas T1 e chassi das armas. O mais comum. */
    public static final Minerio ORICALCO = minerio("orichalcum", BlockTags.NEEDS_STONE_TOOL);
    /** Armadura T1. O mais duro, mais raro e mais fundo. */
    public static final Minerio ADAMANTINO = minerio("adamantine", BlockTags.NEEDS_IRON_TOOL);
    /** Reforço térmico: máquinas novas e resistência a fogo e vapor. Alto, nas montanhas ("caiu do céu"). */
    public static final Minerio FERRO_ESTELAR = minerio("star_iron", BlockTags.NEEDS_STONE_TOOL);

    public static final List<Minerio> TODOS = List.of(ORICALCO, ADAMANTINO, FERRO_ESTELAR);

    public static void registrar(IEventBus modBus) {
        BLOCOS.register(modBus);
        ITENS.register(modBus);
    }
}
