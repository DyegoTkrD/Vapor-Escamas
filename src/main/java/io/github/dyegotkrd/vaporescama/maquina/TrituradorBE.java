package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;

/**
 * Consome vapor dentro da faixa e tritura. Acima da faixa, tritura e vaza o dobro; no estouro, quebra e solta o que tinha.
 * O processo (compartimentos, progresso, consumo) é o de {@link MaquinaProcessoBE}; aqui fica só a receita.
 */
public class TrituradorBE extends MaquinaProcessoBE<DadosMaquinas.Triturador> {
    /** A entrada só aceita item com receita do triturador, de qualquer tier (servidor e previsão do cliente, MenuMaquina). */
    public static final BiPredicate<Level, ItemStack> ENTRADA_ACEITA = TrituradorBE::temReceita;

    public TrituradorBE(BlockPos pos, BlockState estado) {
        super(Maquinas.TRITURADOR_BE.get(), pos, estado, DadosMaquinas.Triturador.class, ENTRADA_ACEITA);
    }

    @Override
    public MenuMaquina.Tipo tipoTela() {
        return MenuMaquina.Tipo.TRITURADOR;
    }

    /** economia_vapor do Engenheiro dono (PLAN-0011). */
    @Override
    protected double fatorConsumo() {
        return 1 - perk("economia_vapor");
    }

    public static boolean temReceita(Level nivel, ItemStack item) {
        return nivel != null && !item.isEmpty() && nivel.getRecipeManager()
                .getRecipeFor(Maquinas.TIPO_TRITURADOR.get(), new SingleRecipeInput(item), nivel).isPresent();
    }

    @Override
    protected Optional<Receita> receita(Level nivel, ItemStack entrada, DadosMaquinas.Triturador d) {
        // A de maior tier_minimo que o tier deste triturador alcança (PLAN-0032), como a bancada de dissecação
        return nivel.getRecipeManager().getRecipesFor(Maquinas.TIPO_TRITURADOR.get(), new SingleRecipeInput(entrada), nivel).stream()
                .filter(h -> h.value().tierMinimo() <= d.tier())
                .max(java.util.Comparator.comparingInt(h -> h.value().tierMinimo()))
                .map(h -> new Receita(h.id(), List.of(h.value().resultado()), d.duracao(), h.value().chanceExtra(), 0, h.value().quantidade()));
    }
}
