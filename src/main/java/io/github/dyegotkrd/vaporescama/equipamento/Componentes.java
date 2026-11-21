package io.github.dyegotkrd.vaporescama.equipamento;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Componentes de pilha do equipamento (PLAN-0009). Guardam qual item, nunca números: os números ficam nos data maps
 * e o /reload muda as armas já feitas. Gravados (codec) e sincronizados (a dica do cliente lê).
 */
public final class Componentes {
    private Componentes() {}

    public static final DeferredRegister.DataComponents REGISTRO = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, VaporEscama.MODID);

    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * Lista de ids, leniente: id que não está no registro (item de outro mod removido, renomeado) sai da lista com aviso
     * no log, em vez de falhar o codec e o jogo descartar a pilha inteira (revisão do PLAN-0009, rodada 1).
     */
    private static final Codec<List<Holder<Item>>> LISTA = Codec.STRING.listOf().xmap(Componentes::resolver,
            l -> l.stream().map(h -> BuiltInRegistries.ITEM.getKey(h.value()).toString()).toList());

    static List<Holder<Item>> resolver(List<String> ids) {
        List<Holder<Item>> itens = new ArrayList<>();
        for (String id : ids) {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            Optional<Holder.Reference<Item>> h = rl == null ? Optional.empty() : BuiltInRegistries.ITEM.getHolder(rl);
            if (h.isPresent()) {
                itens.add(h.get());
            } else {
                LOGGER.warn("Vapor & Escama: item '{}' não existe no registro; descartado do componente da pilha", id);
            }
        }
        return List.copyOf(itens);
    }
    private static final StreamCodec<RegistryFriendlyByteBuf, List<Holder<Item>>> LISTA_REDE =
            ByteBufCodecs.holderRegistry(Registries.ITEM).apply(ByteBufCodecs.list());

    /** Partes da arma montada, na ordem dos encaixes do tipo dela (de cima para baixo). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<Holder<Item>>>> PARTES =
            REGISTRO.registerComponentType("partes", b -> b.persistent(LISTA).networkSynchronized(LISTA_REDE));
    /** Materiais aplicados nos encaixes pela bancada de ajuste, em ordem. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<Holder<Item>>>> REFORCOS =
            REGISTRO.registerComponentType("reforcos", b -> b.persistent(LISTA).networkSynchronized(LISTA_REDE));

    /**
     * Arma de fogo carregada (PLAN-0032): a bala com que carregou, que escolhe o dano no data map {@code arma_de_fogo}.
     * Item que sumiu do registro vira ar (arma descarregada), como a lista leniente acima.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Holder<Item>>> CARREGADA =
            REGISTRO.registerComponentType("carregada", b -> b.persistent(Codec.STRING.xmap(
                    id -> resolver(List.of(id)).stream().findFirst().orElse(net.minecraft.world.item.Items.AIR.builtInRegistryHolder()),
                    h -> BuiltInRegistries.ITEM.getKey(h.value()).toString())).networkSynchronized(ByteBufCodecs.holderRegistry(Registries.ITEM)));
    /** A segunda bala da pistola com o {@code segunda_carga} do Artilheiro (PLAN-0038); atira depois da de {@link #CARREGADA}. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Holder<Item>>> SEGUNDA_CARGA =
            REGISTRO.registerComponentType("segunda_carga", b -> b.persistent(Codec.STRING.xmap(
                    id -> resolver(List.of(id)).stream().findFirst().orElse(net.minecraft.world.item.Items.AIR.builtInRegistryHolder()),
                    h -> BuiltInRegistries.ITEM.getKey(h.value()).toString())).networkSynchronized(ByteBufCodecs.holderRegistry(Registries.ITEM)));
    /** Fração de recarga grátis acumulada pelo perk {@code economia_municao} (PLAN-0032): passou de 1, a recarga não gasta. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Double>> CREDITO_MUNICAO =
            REGISTRO.registerComponentType("credito_municao", b -> b.persistent(Codec.DOUBLE).networkSynchronized(ByteBufCodecs.DOUBLE));
}
