package io.github.dyegotkrd.vaporescama.maquina;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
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

    /** Abre a tela da máquina (Fase 6). Do servidor; o cliente recebe o tipo para montar a tela. */
    protected static InteractionResult abrirTela(Level nivel, BlockPos pos, Player jogador) {
        if (!nivel.isClientSide() && nivel.getBlockEntity(pos) instanceof MenuMaquina.ComTela be) {
            var titulo = nivel.getBlockState(pos).getBlock().getName();
            jogador.openMenu(new SimpleMenuProvider((id, inv, p) -> new MenuMaquina(id, inv, be, pos, nivel), titulo),
                    buf -> buf.writeEnum(be.tipoTela()));
        }
        return InteractionResult.sidedSuccess(nivel.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState estado, Level nivel, BlockPos pos, Player jogador, BlockHitResult alvo) {
        return abrirTela(nivel, pos, jogador);
    }

    /**
     * Clique com item numa máquina de processo: o que a entrada aceita entra; mão vazia ou item sem receita seguem
     * para {@code useWithoutItem}, que abre a tela (no 1.21 a mão vazia também passa por aqui).
     */
    protected static ItemInteractionResult porNaEntrada(ItemStack item, Level nivel, BlockPos pos, Player jogador, InteractionHand mao) {
        if (!(nivel.getBlockEntity(pos) instanceof MaquinaProcessoBE<?> be) || !be.aceitaNaEntrada(item)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!nivel.isClientSide()) {
            ItemStack sobra = be.itens().insertItem(MaquinaProcessoBE.ENTRADA, item.copy(), false);
            if (!jogador.getAbilities().instabuild) {
                jogador.setItemInHand(mao, sobra);
            }
        }
        return ItemInteractionResult.sidedSuccess(nivel.isClientSide());
    }

    /** Bloco-entidade que guarda itens, que caem quando o bloco sai. */
    public interface ComItens {
        IItemHandler itens();
    }
}
