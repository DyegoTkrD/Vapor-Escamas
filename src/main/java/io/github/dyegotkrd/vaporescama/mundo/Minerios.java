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

    /**
     * Os cinco objetos de um minério de metal, o nível de picareta que ele pede (tag do jogo base) e o nome exibido:
     * {@code nomePt} minúsculo, como vai no meio da frase ("Minério de ferro estelar"); {@code nomeEn} como no título.
     */
    public record Minerio(String id, TagKey<Block> nivel, String nomePt, String nomeEn, DeferredBlock<Block> pedra, DeferredBlock<Block> ardosia,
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

    private static final List<Minerio> LISTA = new java.util.ArrayList<>();
    /** Todo minério registrado por {@link #minerio}, na ordem: um minério novo não fica de fora dos dados e testes. */
    public static final List<Minerio> TODOS = java.util.Collections.unmodifiableList(LISTA);

    private static Minerio minerio(String id, TagKey<Block> nivel, String nomePt, String nomeEn) {
        DeferredBlock<Block> pedra = BLOCOS.register(id + "_ore", () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE)));
        DeferredBlock<Block> ardosia = BLOCOS.register("deepslate_" + id + "_ore",
                () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_IRON_ORE)));
        ITENS.registerSimpleBlockItem(pedra); // antes do bruto: a aba criativa lista na ordem do registro
        ITENS.registerSimpleBlockItem(ardosia);
        Minerio m = new Minerio(id, nivel, nomePt, nomeEn, pedra, ardosia, ITENS.registerSimpleItem("raw_" + id),
                ITENS.registerSimpleItem(id + "_dust"), ITENS.registerSimpleItem(id + "_ingot"));
        LISTA.add(m);
        return m;
    }

    /** Ferramentas T1 e chassi das armas. O mais comum. */
    public static final Minerio ORICALCO = minerio("orichalcum", BlockTags.NEEDS_STONE_TOOL, "oricalco", "Orichalcum");
    /** Armadura T1. O mais duro, mais raro e mais fundo. */
    public static final Minerio ADAMANTINO = minerio("adamantine", BlockTags.NEEDS_IRON_TOOL, "adamantino", "Adamantine");
    /** Reforço térmico: máquinas novas e resistência a fogo e vapor. Alto, nas montanhas ("caiu do céu"). */
    public static final Minerio FERRO_ESTELAR = minerio("star_iron", BlockTags.NEEDS_STONE_TOOL, "ferro estelar", "Star Iron");
    /** Tier 2 (PLAN-0023): metal do aparato de média pressão. Fundo, na ardósia; picareta de ferro. */
    public static final Minerio CINABRIO = minerio("cinnabar", BlockTags.NEEDS_IRON_TOOL, "cinábrio", "Cinnabar");
    /** Tier 2: equipamento T2 e munição. O mais raro do mod; picareta de diamante. */
    public static final Minerio PRATA_LUNAR = minerio("moon_silver", BlockTags.NEEDS_DIAMOND_TOOL, "prata lunar", "Moon Silver");

    /** Pó de um metal do jogo base (PLAN-0014): o triturador dá 2 por bruto, e ele funde no lingote do jogo base. */
    public record PoBase(String id, String nomePt, String nomeEn, DeferredItem<Item> po, Item lingote) {
        /** {@code c:<grupo>/<id>}: raw_materials, dusts. */
        public TagKey<Item> tagItem(String grupo) {
            return ItemTags.create(c(grupo + "/" + id));
        }
    }

    private static PoBase poBase(String id, String nomePt, String nomeEn, Item lingote) {
        return new PoBase(id, nomePt, nomeEn, ITENS.registerSimpleItem(id + "_dust"), lingote);
    }

    public static final List<PoBase> POS_DO_JOGO_BASE = List.of(
            poBase("iron", "ferro", "Iron", net.minecraft.world.item.Items.IRON_INGOT),
            poBase("copper", "cobre", "Copper", net.minecraft.world.item.Items.COPPER_INGOT),
            poBase("gold", "ouro", "Gold", net.minecraft.world.item.Items.GOLD_INGOT));

    public static void registrar(IEventBus modBus) {
        BLOCOS.register(modBus);
        ITENS.register(modBus);
    }
}
