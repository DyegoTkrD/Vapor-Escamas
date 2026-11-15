package io.github.dyegotkrd.vaporescama.dissecacao;

import io.github.dyegotkrd.vaporescama.maquina.MaquinaProcessoBE;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.MenuMaquina;
import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Comparator;
import java.util.Optional;
import java.util.function.BiPredicate;

/**
 * Bancada de Dissecação (PLAN-0007): máquina de vapor de uma entrada e três saídas. Disseca a peça pela receita de
 * maior {@code tier_minimo} que o {@code tier} dela alcança (data/vaporescama/maquina/bancada.json).
 */
public class BancadaBE extends MaquinaProcessoBE<DadosMaquinas.Bancada> {
    public static final int SAIDAS = 3;
    /** A entrada aceita peça com alguma receita de dissecação, de qualquer tier (servidor e previsão do cliente). */
    public static final BiPredicate<Level, ItemStack> ENTRADA_ACEITA = (nivel, item) -> nivel != null && !item.isEmpty()
            && !nivel.getRecipeManager().getRecipesFor(Maquinas.TIPO_DISSECACAO.get(), new SingleRecipeInput(item), nivel).isEmpty();

    public BancadaBE(BlockPos pos, BlockState estado) {
        super(Maquinas.BANCADA_BE.get(), pos, estado, DadosMaquinas.Bancada.class, ENTRADA_ACEITA, SAIDAS);
    }

    @Override
    public MenuMaquina.Tipo tipoTela() {
        return MenuMaquina.Tipo.BANCADA;
    }

    @Override
    protected Optional<Receita> receita(Level nivel, ItemStack entrada, DadosMaquinas.Bancada d) {
        return nivel.getRecipeManager().getRecipesFor(Maquinas.TIPO_DISSECACAO.get(), new SingleRecipeInput(entrada), nivel).stream()
                .filter(h -> h.value().tierMinimo() <= d.tier())
                .max(Comparator.comparingInt(h -> h.value().tierMinimo()))
                .map(h -> new Receita(h.id(), h.value().resultados(), d.duracao(), 0, 0));
    }
}
