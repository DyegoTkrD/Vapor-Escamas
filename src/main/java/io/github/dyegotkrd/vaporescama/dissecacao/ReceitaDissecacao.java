package io.github.dyegotkrd.vaporescama.dissecacao;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Uma peça de monstro entra na Bancada de Dissecação e saem {@code resultados} (PLAN-0007). {@code tier_minimo}: a
 * bancada de tier menor ignora a receita; os tiers seguintes tiram mais da mesma carcaça (GDD, "Dissecação
 * multinível"). JSON em data/vaporescama/recipe/dissecacao/.
 */
public record ReceitaDissecacao(Ingredient entrada, List<ItemStack> resultados, int tierMinimo) implements Recipe<SingleRecipeInput> {
    public static final MapCodec<ReceitaDissecacao> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Ingredient.CODEC_NONEMPTY.fieldOf("entrada").forGetter(ReceitaDissecacao::entrada),
            ItemStack.STRICT_CODEC.listOf().validate(l -> l.isEmpty() ? DataResult.error(() -> "campo 'resultados' vazio")
                    : DataResult.success(l)).fieldOf("resultados").forGetter(ReceitaDissecacao::resultados),
            Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("tier_minimo", 1).forGetter(ReceitaDissecacao::tierMinimo)
    ).apply(i, ReceitaDissecacao::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, ReceitaDissecacao> STREAM = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, ReceitaDissecacao::entrada,
            ItemStack.LIST_STREAM_CODEC, ReceitaDissecacao::resultados,
            ByteBufCodecs.VAR_INT, ReceitaDissecacao::tierMinimo,
            ReceitaDissecacao::new);

    @Override
    public boolean matches(SingleRecipeInput entradaReceita, Level nivel) {
        return entrada.test(entradaReceita.item());
    }

    @Override
    public ItemStack assemble(SingleRecipeInput entradaReceita, HolderLookup.Provider registros) {
        return resultados.get(0).copy();
    }

    /** A entrada como ingrediente (PLAN-0015): é por aqui que {@code Usos} e outros mods acham onde o item é usado. */
    @Override
    public net.minecraft.core.NonNullList<Ingredient> getIngredients() {
        return net.minecraft.core.NonNullList.of(Ingredient.EMPTY, entrada);
    }

    @Override
    public boolean canCraftInDimensions(int largura, int altura) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registros) {
        return resultados.get(0);
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return Maquinas.SERIALIZADOR_DISSECACAO.get();
    }

    @Override
    public RecipeType<?> getType() {
        return Maquinas.TIPO_DISSECACAO.get();
    }

    public static final class Serializador implements RecipeSerializer<ReceitaDissecacao> {
        @Override
        public MapCodec<ReceitaDissecacao> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ReceitaDissecacao> streamCodec() {
            return STREAM;
        }
    }
}
