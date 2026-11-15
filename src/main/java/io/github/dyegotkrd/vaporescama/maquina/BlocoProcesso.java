package io.github.dyegotkrd.vaporescama.maquina;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.function.Supplier;

/**
 * Bloco das máquinas de processo (triturador, fornalha): cria o bloco-entidade do tipo dado, liga o tick do molde e
 * trata o clique com item. Cada máquina fica com o nome, o codec e as partículas.
 */
public abstract class BlocoProcesso<B extends MaquinaProcessoBE<?>> extends BlocoMaquina {
    private final Supplier<BlockEntityType<B>> tipo;

    protected BlocoProcesso(Properties propriedades, Supplier<BlockEntityType<B>> tipo) {
        super(propriedades);
        this.tipo = tipo;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState estado) {
        return tipo.get().create(pos, estado);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level nivel, BlockState estado, BlockEntityType<T> t) {
        return nivel.isClientSide() ? null : createTickerHelper(t, tipo.get(), MaquinaBE::tick);
    }

    /**
     * Clique com item: o que a entrada aceita e cabe entra. Mão vazia, item sem receita ou entrada que não recebe
     * nada (ocupada por outro item, ou cheia) seguem para {@code useWithoutItem}, que abre a tela (no 1.21 a mão
     * vazia também passa por aqui).
     */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack item, BlockState estado, Level nivel, BlockPos pos, Player jogador,
                                              InteractionHand mao, BlockHitResult alvo) {
        if (!(nivel.getBlockEntity(pos) instanceof MaquinaProcessoBE<?> be) || !be.aceitaNaEntrada(item)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!nivel.isClientSide()) {
            ItemStack sobra = be.itens().insertItem(MaquinaProcessoBE.ENTRADA, item.copy(), false);
            if (sobra.getCount() == item.getCount()) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
            if (!jogador.getAbilities().instabuild) {
                jogador.setItemInHand(mao, sobra);
            }
        }
        return ItemInteractionResult.sidedSuccess(nivel.isClientSide());
    }
}
