package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Os mobs do Overworld tier 1 (PLAN-0010): tipos, ovos, drops, atributos e a regra de posicionamento do spawn natural.
 * O peso e o tamanho do grupo ficam no biome modifier ({@code neoforge/biome_modifier/spawn_<mob>.json}); a regra de luz,
 * chão e lugar é mecânica, aqui.
 */
public final class Mobs {
    private Mobs() {}

    public static final DeferredHolder<EntityType<?>, EntityType<SoldadoAutomato>> SOLDADO_AUTOMATO = VaporEscama.ENTIDADES.register(
            SoldadoAutomato.ID, () -> EntityType.Builder.of(SoldadoAutomato::new, MobCategory.MONSTER).sized(0.8f, 2.0f)
                    .clientTrackingRange(8).build(SoldadoAutomato.ID));
    public static final DeferredItem<DeferredSpawnEggItem> OVO_SOLDADO_AUTOMATO = VaporEscama.ITENS.register(SoldadoAutomato.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(SOLDADO_AUTOMATO, 0x3A3D42, 0xB5613C, new Item.Properties()));

    /** Drops do soldado: a engrenagem vai ao chassi (PLAN-0009, Fase 8) e ao triturador; a placa, ao reforço de armadura. */
    public static final DeferredItem<Item> ENGRENAGEM = VaporEscama.ITENS.registerSimpleItem("engrenagem");
    public static final DeferredItem<Item> PLACA_REBITADA = VaporEscama.ITENS.registerSimpleItem("placa_rebitada");

    public static void registrar(IEventBus modBus) {
        modBus.addListener(Mobs::atributos);
        modBus.addListener(Mobs::posicionamento);
        modBus.addListener(Mobs::abaCriativa);
    }

    private static void atributos(EntityAttributeCreationEvent event) {
        event.put(SOLDADO_AUTOMATO.get(), SoldadoAutomato.atributos().build());
    }

    private static void posicionamento(RegisterSpawnPlacementsEvent event) {
        event.register(SOLDADO_AUTOMATO.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Mobs::noEscuro, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    private static void abaCriativa(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(OVO_SOLDADO_AUTOMATO);
        }
    }

    /**
     * Como monstro do jogo base: fora do pacífico, no escuro (a mesma conta de luz do zumbi) e em chão onde mob nasce. O
     * {@code Monster.checkMonsterSpawnRules} exige tipo {@code Monster}; os mobs do mod estendem {@link Monstro}.
     */
    public static boolean noEscuro(EntityType<? extends Mob> tipo, ServerLevelAccessor nivel, MobSpawnType motivo, BlockPos pos, RandomSource acaso) {
        return nivel.getDifficulty() != Difficulty.PEACEFUL && Monster.isDarkEnoughToSpawn(nivel, pos, acaso)
                && Mob.checkMobSpawnRules(tipo, nivel, motivo, pos, acaso);
    }
}
