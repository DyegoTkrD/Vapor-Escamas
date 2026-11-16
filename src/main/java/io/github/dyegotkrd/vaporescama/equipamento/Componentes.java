package io.github.dyegotkrd.vaporescama.equipamento;

import com.mojang.serialization.Codec;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/**
 * Componentes de pilha do equipamento (PLAN-0009). Guardam qual item, nunca números: os números ficam nos data maps
 * e o /reload muda as armas já feitas. Gravados (codec) e sincronizados (a dica do cliente lê).
 */
public final class Componentes {
    private Componentes() {}

    public static final DeferredRegister.DataComponents REGISTRO = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, VaporEscama.MODID);

    private static final Codec<List<Holder<Item>>> LISTA = BuiltInRegistries.ITEM.holderByNameCodec().listOf();
    private static final StreamCodec<RegistryFriendlyByteBuf, List<Holder<Item>>> LISTA_REDE =
            ByteBufCodecs.holderRegistry(Registries.ITEM).apply(ByteBufCodecs.list());

    /** Partes da arma montada, na ordem dos encaixes do tipo dela (de cima para baixo). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<Holder<Item>>>> PARTES =
            REGISTRO.registerComponentType("partes", b -> b.persistent(LISTA).networkSynchronized(LISTA_REDE));
    /** Materiais aplicados nos encaixes pela bancada de ajuste, em ordem. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<Holder<Item>>>> REFORCOS =
            REGISTRO.registerComponentType("reforcos", b -> b.persistent(LISTA).networkSynchronized(LISTA_REDE));
}
