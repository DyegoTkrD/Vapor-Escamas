package io.github.dyegotkrd.vaporescama.forja;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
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

import java.util.Collection;
import java.util.Optional;

/**
 * Receita da forja a vapor (PLAN-0041): {@code molde} (não se gasta) + {@code quantidade} de {@code entrada} → {@code resultado}.
 * JSON em data/vaporescama/recipe/forja/.
 */
public record ReceitaForja(Ingredient molde, Ingredient entrada, int quantidade, ItemStack resultado) implements Recipe<SingleRecipeInput> {
    public static final MapCodec<ReceitaForja> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Ingredient.CODEC_NONEMPTY.fieldOf("molde").forGetter(ReceitaForja::molde),
            Ingredient.CODEC_NONEMPTY.fieldOf("entrada").forGetter(ReceitaForja::entrada),
            Codec.intRange(1, 64).optionalFieldOf("quantidade", 1).forGetter(ReceitaForja::quantidade),
            ItemStack.STRICT_CODEC.fieldOf("resultado").forGetter(ReceitaForja::resultado)
    ).apply(i, ReceitaForja::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, ReceitaForja> STREAM = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, ReceitaForja::molde,
            Ingredient.CONTENTS_STREAM_CODEC, ReceitaForja::entrada,
            ByteBufCodecs.VAR_INT, ReceitaForja::quantidade,
            ItemStack.STREAM_CODEC, ReceitaForja::resultado,
            ReceitaForja::new);

    /** A receita cujo molde e entrada casam, só se a entrada tem a quantidade dela; vazio se nenhuma. */
    public static Optional<ReceitaForja> escolher(Collection<ReceitaForja> receitas, ItemStack molde, ItemStack entrada) {
        if (molde.isEmpty() || entrada.isEmpty()) {
            return Optional.empty();
        }
        return receitas.stream().filter(r -> r.molde.test(molde) && r.entrada.test(entrada) && entrada.getCount() >= r.quantidade).findFirst();
    }

    /** Só a entrada: a forja escolhe pelo {@link #escolher}, com o molde. */
    @Override
    public boolean matches(SingleRecipeInput entradaReceita, Level nivel) {
        return entrada.test(entradaReceita.item());
    }

    @Override
    public ItemStack assemble(SingleRecipeInput entradaReceita, HolderLookup.Provider registros) {
        return resultado.copy();
    }

    /** Molde e entrada como ingredientes: é por aqui que outros mods acham onde o item é usado (PLAN-0015). */
    @Override
    public NonNullList<Ingredient> getIngredients() {
        return NonNullList.of(Ingredient.EMPTY, molde, entrada);
    }

    @Override
    public boolean canCraftInDimensions(int largura, int altura) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registros) {
        return resultado;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return Maquinas.SERIALIZADOR_FORJA.get();
    }

    @Override
    public RecipeType<?> getType() {
        return Maquinas.TIPO_FORJA.get();
    }

    public static final class Serializador implements RecipeSerializer<ReceitaForja> {
        @Override
        public MapCodec<ReceitaForja> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ReceitaForja> streamCodec() {
            return STREAM;
        }
    }
}
