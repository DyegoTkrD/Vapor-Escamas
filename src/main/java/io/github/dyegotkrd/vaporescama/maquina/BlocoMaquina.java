package io.github.dyegotkrd.vaporescama.maquina;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.neoforged.neoforge.items.IItemHandler;

/** Base das máquinas com bloco-entidade: estado legível e ligação à rede de vapor. Extraída no triturador (segunda máquina). */
public abstract class BlocoMaquina extends BaseEntityBlock implements BlocoVapor {
    protected BlocoMaquina(Properties propriedades) {
        super(propriedades);
        registerDefaultState(stateDefinition.any().setValue(EstadoMaquina.PROPRIEDADE, EstadoMaquina.PARADA));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> construtor) {
        construtor.add(EstadoMaquina.PROPRIEDADE);
    }

    @Override
    protected RenderShape getRenderShape(BlockState estado) {
        return RenderShape.MODEL;
    }

    @Override
    protected void onPlace(BlockState estado, Level nivel, BlockPos pos, BlockState antigo, boolean movido) {
        BlocoVapor.aoColocar(estado, nivel, pos, antigo);
    }

    @Override
    protected void onRemove(BlockState estado, Level nivel, BlockPos pos, BlockState novo, boolean movido) {
        if (!novo.is(estado.getBlock()) && nivel.getBlockEntity(pos) instanceof ComItens be) {
            IItemHandler itens = be.itens();
            for (int i = 0; i < itens.getSlots(); i++) {
                Containers.dropItemStack(nivel, pos.getX(), pos.getY(), pos.getZ(), itens.getStackInSlot(i));
            }
        }
        BlocoVapor.aoRemover(estado, nivel, pos, novo);
        super.onRemove(estado, nivel, pos, novo, movido);
    }

    /** Bloco-entidade que guarda itens, que caem quando o bloco sai. */
    public interface ComItens {
        IItemHandler itens();
    }
}
