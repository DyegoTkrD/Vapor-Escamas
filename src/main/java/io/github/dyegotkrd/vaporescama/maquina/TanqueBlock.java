package io.github.dyegotkrd.vaporescama.maquina;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Tanque de vapor: só volume (PLAN-0006). A pressão é vapor ÷ volume da rede, então volume grande amortece
 * (GDD, seção 2). Sem faixa nem estouro: quem estoura é a caldeira, na mesma pressão.
 */
public class TanqueBlock extends Block implements BlocoVapor {
    public TanqueBlock(Properties propriedades) {
        super(propriedades);
    }

    @Override
    public String maquina() {
        return "tanque_vapor";
    }

    @Override
    protected void onPlace(BlockState estado, Level nivel, BlockPos pos, BlockState antigo, boolean movido) {
        BlocoVapor.aoColocar(estado, nivel, pos, antigo);
    }

    @Override
    protected void onRemove(BlockState estado, Level nivel, BlockPos pos, BlockState novo, boolean movido) {
        BlocoVapor.aoRemover(estado, nivel, pos, novo);
        super.onRemove(estado, nivel, pos, novo, movido);
    }
}
