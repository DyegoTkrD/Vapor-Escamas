package io.github.dyegotkrd.vaporescama;

import com.mojang.logging.LogUtils;
import io.github.dyegotkrd.vaporescama.dados.Dados;
import io.github.dyegotkrd.vaporescama.entidade.BonecoTeste;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

@Mod(VaporEscama.MODID)
public class VaporEscama {
    public static final String MODID = "vaporescama";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister<EntityType<?>> ENTIDADES = DeferredRegister.create(Registries.ENTITY_TYPE, MODID);
    public static final DeferredRegister.Items ITENS = DeferredRegister.createItems(MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<BonecoTeste>> BONECO_TESTE = ENTIDADES.register("boneco_teste",
            () -> EntityType.Builder.of(BonecoTeste::new, MobCategory.MISC).sized(1.0f, 1.0f).build("boneco_teste"));

    public static final DeferredItem<DeferredSpawnEggItem> OVO_BONECO_TESTE = ITENS.register("boneco_teste_spawn_egg",
            () -> new DeferredSpawnEggItem(BONECO_TESTE, 0xB5832F, 0x3A2A1C, new Item.Properties()));

    public VaporEscama(IEventBus modBus) {
        ENTIDADES.register(modBus);
        ITENS.register(modBus);
        modBus.addListener(VaporEscama::atributos);
        modBus.addListener(VaporEscama::abaCriativa);
        modBus.addListener(Dados::gerar);
    }

    private static void atributos(EntityAttributeCreationEvent event) {
        event.put(BONECO_TESTE.get(), BonecoTeste.atributos().build());
    }

    private static void abaCriativa(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(OVO_BONECO_TESTE);
        }
    }
}
