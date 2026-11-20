package io.github.dyegotkrd.vaporescama.fluido;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

/** Tanque de fluido (PLAN-0026): o balde enche e esvazia; quebrar perde o que está dentro (a dica avisa). */
public class TanqueFluidoBlock extends BaseEntityBlock {
    public static final MapCodec<TanqueFluidoBlock> CODEC = simpleCodec(TanqueFluidoBlock::new);

    public TanqueFluidoBlock(Properties propriedades) {
        super(propriedades);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState estado) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState estado) {
        return new TanqueFluidoBE(pos, estado);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack item, BlockState estado, Level nivel, BlockPos pos, Player jogador,
                                              InteractionHand mao, BlockHitResult alvo) {
        return balde(item, nivel, pos, jogador, mao, alvo);
    }

    /** Clique com recipiente de fluido (balde): troca com a capacidade do bloco; o resto segue o clique padrão. */
    public static ItemInteractionResult balde(ItemStack item, Level nivel, BlockPos pos, Player jogador, InteractionHand mao, BlockHitResult alvo) {
        if (net.neoforged.neoforge.fluids.FluidUtil.getFluidHandler(item).isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!nivel.isClientSide() && !net.neoforged.neoforge.fluids.FluidUtil.interactWithFluidHandler(jogador, mao, nivel, pos, alvo.getDirection())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        return ItemInteractionResult.sidedSuccess(nivel.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack pilha, Item.TooltipContext contexto, List<Component> dica, TooltipFlag flag) {
        dica.add(Component.translatable("vaporescama.dica.perde_fluido").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
