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
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Lavadora (PLAN-0026): {@code entrada} mais {@code fluido} (com a quantidade gasta por item, em mB) → {@code resultado};
 * com {@code chance_extra}, sai mais um. A receita casa pelo item e pelo tipo do fluido no tanque; a quantidade é
 * conferida pela máquina. JSON em data/vaporescama/recipe/lavadora/ (gerado).
 */
public record ReceitaLavadora(Ingredient entrada, FluidStack fluido, ItemStack resultado, float chanceExtra) implements Recipe<ReceitaLavadora.Entrada> {
    /** O que a lavadora tem: o item da entrada e o fluido do tanque. */
    public record Entrada(ItemStack item, FluidStack fluido) implements RecipeInput {
        @Override
        public ItemStack getItem(int indice) {
            return item;
        }

        @Override
        public int size() {
            return 1;
        }
    }

    public static final MapCodec<ReceitaLavadora> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Ingredient.CODEC_NONEMPTY.fieldOf("entrada").forGetter(ReceitaLavadora::entrada),
            FluidStack.CODEC.fieldOf("fluido").forGetter(ReceitaLavadora::fluido),
            ItemStack.STRICT_CODEC.fieldOf("resultado").forGetter(ReceitaLavadora::resultado),
            Codec.floatRange(0, 1).optionalFieldOf("chance_extra", 0f).forGetter(ReceitaLavadora::chanceExtra)
    ).apply(i, ReceitaLavadora::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, ReceitaLavadora> STREAM = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, ReceitaLavadora::entrada,
            FluidStack.STREAM_CODEC, ReceitaLavadora::fluido,
            ItemStack.STREAM_CODEC, ReceitaLavadora::resultado,
            ByteBufCodecs.FLOAT, ReceitaLavadora::chanceExtra,
            ReceitaLavadora::new);

    @Override
    public boolean matches(Entrada e, Level nivel) {
        return entrada.test(e.item()) && FluidStack.isSameFluidSameComponents(fluido, e.fluido());
    }

    @Override
    public ItemStack assemble(Entrada e, HolderLookup.Provider registros) {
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
        return Maquinas.SERIALIZADOR_LAVADORA.get();
    }

    @Override
    public RecipeType<?> getType() {
        return Maquinas.TIPO_LAVADORA.get();
    }

    public static final class Serializador implements RecipeSerializer<ReceitaLavadora> {
        @Override
        public MapCodec<ReceitaLavadora> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ReceitaLavadora> streamCodec() {
            return STREAM;
        }
    }
}
