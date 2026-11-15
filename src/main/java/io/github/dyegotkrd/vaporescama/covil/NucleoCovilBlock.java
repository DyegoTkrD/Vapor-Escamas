package io.github.dyegotkrd.vaporescama.covil;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Núcleo do covil gerado (PLAN-0007, Fase 6): no piso, no centro da arena; registra o covil e faz nascer o Caldrax. */
public class NucleoCovilBlock extends BaseEntityBlock {
    public static final MapCodec<NucleoCovilBlock> CODEC = simpleCodec(NucleoCovilBlock::new);

    public NucleoCovilBlock(Properties propriedades) {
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
        return new NucleoCovilBE(pos, estado);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level nivel, BlockState estado, BlockEntityType<T> tipo) {
        return nivel.isClientSide() ? null : createTickerHelper(tipo, EstruturaCovil.NUCLEO_BE.get(), NucleoCovilBE::tick);
    }
}
