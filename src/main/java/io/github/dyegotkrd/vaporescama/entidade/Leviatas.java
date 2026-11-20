package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.covil.IscaItem;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;

/**
 * Registros da Leviatã de rio (PLAN-0034), fora de {@code VaporEscama} como os mobs ({@link Mobs}): os chefões 3 a 6
 * rodam em paralelo e todos mexeriam no mesmo arquivo. Tipo, ovo, as peças e a isca.
 */
public final class Leviatas {
    private Leviatas() {}

    /** Caixa da cabeça e do pescoço; o corpo são segmentos que seguem a trilha da cabeça ({@link Leviata}). */
    public static final DeferredHolder<EntityType<?>, EntityType<Leviata>> LEVIATA = VaporEscama.ENTIDADES.register(Leviata.ID,
            () -> EntityType.Builder.of(Leviata::new, MobCategory.MONSTER).sized(2.5f, 2.0f).build(Leviata.ID));
    public static final DeferredItem<DeferredSpawnEggItem> OVO_LEVIATA = VaporEscama.ITENS.register(Leviata.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(LEVIATA, 0x2E3B36, 0x8FA36B, new Item.Properties()));

    /** Da barbatana quebrada: cabeça de lâmina serrilhada (números no PLAN-0031). */
    public static final DeferredItem<Item> BARBATANA_DE_LEVIATA = VaporEscama.ITENS.registerSimpleItem("barbatana_de_leviata");
    /** Da bolsa quebrada: peça de armadura de fôlego na água (números no PLAN-0031). */
    public static final DeferredItem<Item> BOLSA_DE_GAS = VaporEscama.ITENS.registerSimpleItem("bolsa_de_gas");
    /** Cai por jogador que contribuiu; vai à bancada de dissecação. */
    public static final DeferredItem<Item> CARCACA_DE_LEVIATA = VaporEscama.ITENS.registerSimpleItem("carcaca_de_leviata");
    /** Da dissecação e garantida na primeira morte: peça central do conjunto alternativo (PLAN-0031). */
    public static final DeferredItem<Item> BEXIGA_DE_PRESSAO = VaporEscama.ITENS.registerSimpleItem("bexiga_de_pressao");
    /** Da dissecação; dois viram uma isca no triturador. */
    public static final DeferredItem<Item> OLEO_DE_LEVIATA = VaporEscama.ITENS.registerSimpleItem("oleo_de_leviata");
    public static final DeferredItem<IscaItem> ISCA_DE_LEVIATA = VaporEscama.ITENS.register("isca_de_leviata",
            () -> new IscaItem(new Item.Properties(), Leviata.ID));

    /** As peças na ordem da aba criativa. */
    public static final List<DeferredItem<? extends Item>> ITENS = List.of(CARCACA_DE_LEVIATA, BARBATANA_DE_LEVIATA, BOLSA_DE_GAS,
            BEXIGA_DE_PRESSAO, OLEO_DE_LEVIATA, ISCA_DE_LEVIATA);

    /** Antes de {@code ENTIDADES.register}: carrega a classe, que põe o tipo e os itens nos registros. */
    public static void registrar(IEventBus modBus) {
        Chefes.cadastrar(Leviata.ID, LEVIATA);
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(LEVIATA.get(), Leviata.atributos().build()));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
                e.accept(OVO_LEVIATA);
            }
        });
    }
}
