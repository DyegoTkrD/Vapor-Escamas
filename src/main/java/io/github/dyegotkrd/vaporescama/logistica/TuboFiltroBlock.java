package io.github.dyegotkrd.vaporescama.logistica;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Tubo de filtro (PLAN-0027): conta como tubo na rota e guarda o filtro no bloco-entidade ({@link TuboFiltroBE}).
 * Clique abre a tela do filtro. Quebrar perde a configuração.
 */
public class TuboFiltroBlock extends TuboItemBlock implements EntityBlock {
    public TuboFiltroBlock(Properties propriedades) {
        super(propriedades);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState estado) {
        return new TuboFiltroBE(pos, estado);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState estado, Level nivel, BlockPos pos, Player jogador, BlockHitResult alvo) {
        if (!nivel.isClientSide() && nivel.getBlockEntity(pos) instanceof TuboFiltroBE be) {
            jogador.openMenu(new SimpleMenuProvider((id, inv, p) -> new MenuFiltro(id, inv, be), Component.translatable(getDescriptionId())));
        }
        return InteractionResult.sidedSuccess(nivel.isClientSide());
    }
}
