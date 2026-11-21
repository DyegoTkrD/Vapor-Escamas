package io.github.dyegotkrd.vaporescama.forja;

import io.github.dyegotkrd.vaporescama.maquina.MaquinaBancadaBE;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.MenuMaquina;
import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * Forja a vapor (PLAN-0041): molde + lingotes → parte de arma, pela receita {@code vaporescama:forja}. O molde não se
 * gasta; o lingote gasta a {@code quantidade} da receita. Cada compartimento só aceita o que aparece como molde ou como
 * entrada em alguma receita (o funil põe cada um no seu).
 */
public class ForjaBE extends MaquinaBancadaBE<DadosMaquinas.Forja> {
    public static final int MOLDE = 0, LINGOTE = 1, SAIDA = 2;
    public static final BiPredicate<Level, ItemStack> MOLDE_ACEITO = (nivel, item) -> algumaReceita(nivel, item, ReceitaForja::molde);
    public static final BiPredicate<Level, ItemStack> LINGOTE_ACEITO = (nivel, item) -> algumaReceita(nivel, item, ReceitaForja::entrada);

    /** Lingotes que a receita do resultado atual gasta. */
    private int quantidade = 1;

    public ForjaBE(BlockPos pos, BlockState estado) {
        super(Maquinas.FORJA_BE.get(), pos, estado, DadosMaquinas.Forja.class, List.of(MOLDE_ACEITO, LINGOTE_ACEITO));
    }

    private static List<ReceitaForja> receitas(Level nivel) {
        return nivel.getRecipeManager().getAllRecipesFor(Maquinas.TIPO_FORJA.get()).stream().map(RecipeHolder::value).toList();
    }

    private static boolean algumaReceita(Level nivel, ItemStack item, Function<ReceitaForja, Ingredient> campo) {
        return nivel != null && !item.isEmpty() && receitas(nivel).stream().anyMatch(r -> campo.apply(r).test(item));
    }

    @Override
    protected Optional<ItemStack> calcularResultado() {
        if (level == null) {
            return Optional.empty();
        }
        Optional<ReceitaForja> r = ReceitaForja.escolher(receitas(level), interno.getStackInSlot(MOLDE), interno.getStackInSlot(LINGOTE));
        quantidade = r.map(ReceitaForja::quantidade).orElse(1);
        return r.map(x -> x.resultado().copy());
    }

    /**
     * Sem o guardado da base: a receita trocada por /reload vale já (risco 2 do plano). shortcut: busca entre as receitas
     * da forja a cada tick (7 hoje); guardar com o holder se a lista crescer muito.
     */
    @Override
    public Optional<ItemStack> resultado() {
        return calcularResultado();
    }

    @Override
    protected int gasta(int slot) {
        return slot == MOLDE ? 0 : quantidade;
    }

    @Override
    public MenuMaquina.Tipo tipoTela() {
        return MenuMaquina.Tipo.FORJA;
    }
}
