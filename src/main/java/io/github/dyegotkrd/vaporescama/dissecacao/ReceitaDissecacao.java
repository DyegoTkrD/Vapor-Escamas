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
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/**
 * Uma peça de monstro entra na Bancada de Dissecação e saem {@code resultados} (PLAN-0007). {@code tier_minimo}: a
 * bancada de tier menor ignora a receita; os tiers seguintes tiram mais da mesma carcaça (GDD, "Dissecação
 * multinível"). {@code fluido} (PLAN-0030, opcional): vai para o tanque da bancada; só a partir do tier 2, porque a do
 * tier 1 não tem tanque. Sem {@code resultados} nem {@code fluido}, a receita é recusada. JSON em
 * data/vaporescama/recipe/dissecacao/.
 */
public record ReceitaDissecacao(Ingredient entrada, List<ItemStack> resultados, int tierMinimo, FluidStack fluido)
        implements Recipe<SingleRecipeInput> {
    public ReceitaDissecacao(Ingredient entrada, List<ItemStack> resultados, int tierMinimo) {
        this(entrada, resultados, tierMinimo, FluidStack.EMPTY);
    }

    public static final MapCodec<ReceitaDissecacao> CODEC = RecordCodecBuilder.<ReceitaDissecacao>mapCodec(i -> i.group(
            Ingredient.CODEC_NONEMPTY.fieldOf("entrada").forGetter(ReceitaDissecacao::entrada),
            ItemStack.STRICT_CODEC.listOf().optionalFieldOf("resultados", List.of()).forGetter(ReceitaDissecacao::resultados),
            Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("tier_minimo", 1).forGetter(ReceitaDissecacao::tierMinimo),
            FluidStack.CODEC.optionalFieldOf("fluido", FluidStack.EMPTY).forGetter(ReceitaDissecacao::fluido)
    ).apply(i, ReceitaDissecacao::new)).validate(ReceitaDissecacao::validar);
    public static final StreamCodec<RegistryFriendlyByteBuf, ReceitaDissecacao> STREAM = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, ReceitaDissecacao::entrada,
            ItemStack.LIST_STREAM_CODEC, ReceitaDissecacao::resultados,
            ByteBufCodecs.VAR_INT, ReceitaDissecacao::tierMinimo,
            FluidStack.OPTIONAL_STREAM_CODEC, ReceitaDissecacao::fluido,
            ReceitaDissecacao::new);

    private static DataResult<ReceitaDissecacao> validar(ReceitaDissecacao r) {
        if (r.resultados().isEmpty() && r.fluido().isEmpty()) {
            return DataResult.error(() -> "campo 'resultados' vazio e sem 'fluido': a receita não rende nada");
        }
        if (!r.fluido().isEmpty() && r.tierMinimo() < 2) {
            return DataResult.error(() -> "campo 'fluido' pede 'tier_minimo' 2 ou mais (a bancada do tier 1 não tem tanque)");
        }
        return DataResult.success(r);
    }

    @Override
    public boolean matches(SingleRecipeInput entradaReceita, Level nivel) {
        return entrada.test(entradaReceita.item());
    }

    @Override
    public ItemStack assemble(SingleRecipeInput entradaReceita, HolderLookup.Provider registros) {
        return getResultItem(registros).copy();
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
        return resultados.isEmpty() ? ItemStack.EMPTY : resultados.get(0); // receita só de fluido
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
