package io.github.dyegotkrd.vaporescama.maquina;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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

/**
 * {@code quantidade} itens entram (padrão 1; a isca pede 2 óleos, PLAN-0014), sai {@code resultado}; com
 * {@code chance_extra}, sai mais um. {@code tier_minimo} (padrão 1, PLAN-0032, no molde da dissecação): triturador de
 * {@code tier} menor ignora a receita (o cartucho de vapor só sai no de média pressão). JSON em data/vaporescama/recipe/triturador/.
 */
public record ReceitaTriturador(Ingredient entrada, int quantidade, ItemStack resultado, float chanceExtra, int tierMinimo) implements Recipe<SingleRecipeInput> {
    public static final MapCodec<ReceitaTriturador> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Ingredient.CODEC_NONEMPTY.fieldOf("entrada").forGetter(ReceitaTriturador::entrada),
            Codec.intRange(1, 64).optionalFieldOf("quantidade", 1).forGetter(ReceitaTriturador::quantidade),
            ItemStack.STRICT_CODEC.fieldOf("resultado").forGetter(ReceitaTriturador::resultado),
            Codec.floatRange(0, 1).optionalFieldOf("chance_extra", 0f).forGetter(ReceitaTriturador::chanceExtra),
            Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("tier_minimo", 1).forGetter(ReceitaTriturador::tierMinimo)
    ).apply(i, ReceitaTriturador::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, ReceitaTriturador> STREAM = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, ReceitaTriturador::entrada,
            ByteBufCodecs.VAR_INT, ReceitaTriturador::quantidade,
            ItemStack.STREAM_CODEC, ReceitaTriturador::resultado,
            ByteBufCodecs.FLOAT, ReceitaTriturador::chanceExtra,
            ByteBufCodecs.VAR_INT, ReceitaTriturador::tierMinimo,
            ReceitaTriturador::new);

    @Override
    public boolean matches(SingleRecipeInput entradaReceita, Level nivel) {
        return entrada.test(entradaReceita.item());
    }

    @Override
    public ItemStack assemble(SingleRecipeInput entradaReceita, HolderLookup.Provider registros) {
        return resultado.copy();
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
        return resultado;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return Maquinas.SERIALIZADOR_TRITURADOR.get();
    }

    @Override
    public RecipeType<?> getType() {
        return Maquinas.TIPO_TRITURADOR.get();
    }

    public static final class Serializador implements RecipeSerializer<ReceitaTriturador> {
        @Override
        public MapCodec<ReceitaTriturador> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ReceitaTriturador> streamCodec() {
            return STREAM;
        }
    }
}
