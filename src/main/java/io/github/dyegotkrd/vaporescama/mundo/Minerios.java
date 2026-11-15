package io.github.dyegotkrd.vaporescama.mundo;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Minérios do tier 1 (PLAN-0008). Bloco sem XP, com as propriedades do minério de ferro; o XP vem da fundição (JSON).
 * Geração em data/vaporescama/worldgen/ e neoforge/biome_modifier/; o triturador dá 2 pós por bruto (recipe/triturador/).
 */
public final class Minerios {
    private Minerios() {}

    public static final DeferredRegister.Blocks BLOCOS = DeferredRegister.createBlocks(VaporEscama.MODID);
    public static final DeferredRegister.Items ITENS = DeferredRegister.createItems(VaporEscama.MODID);

    /** Oricalco: ferramentas T1 e chassi das armas. */
    public static final DeferredBlock<Block> ORICALCO = BLOCOS.register("orichalcum_ore",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE)));
    public static final DeferredBlock<Block> ORICALCO_ARDOSIA = BLOCOS.register("deepslate_orichalcum_ore",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_IRON_ORE)));
    static {
        ITENS.registerSimpleBlockItem(ORICALCO); // antes do bruto: a aba criativa lista na ordem do registro
        ITENS.registerSimpleBlockItem(ORICALCO_ARDOSIA);
    }
    public static final DeferredItem<Item> ORICALCO_BRUTO = ITENS.registerSimpleItem("raw_orichalcum");
    public static final DeferredItem<Item> ORICALCO_PO = ITENS.registerSimpleItem("orichalcum_dust");
    public static final DeferredItem<Item> ORICALCO_LINGOTE = ITENS.registerSimpleItem("orichalcum_ingot");

    public static void registrar(IEventBus modBus) {
        BLOCOS.register(modBus);
        ITENS.register(modBus);
    }
}
