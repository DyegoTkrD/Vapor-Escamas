package io.github.dyegotkrd.vaporescama.logistica;

import com.mojang.serialization.MapCodec;
import io.github.dyegotkrd.vaporescama.maquina.BlocoMaquina;
import io.github.dyegotkrd.vaporescama.maquina.MaquinaBE;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/**
 * Extrator a vapor (PLAN-0027), máquina de média pressão: tira do inventário da {@link #FRENTE} e entrega pelos tubos
 * que saem das costas. Posto contra um baú, a frente aponta para ele (como o funil).
 */
public class ExtratorBlock extends BlocoMaquina implements BlocoItem {
    public static final DirectionProperty FRENTE = BlockStateProperties.FACING;
    public static final MapCodec<ExtratorBlock> CODEC = simpleCodec(ExtratorBlock::new);

    public ExtratorBlock(Properties propriedades) {
        super(propriedades);
        registerDefaultState(defaultBlockState().setValue(FRENTE, Direction.NORTH));
    }

    @Override
    public String maquina() {
        return "extrator";
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> construtor) {
        super.createBlockStateDefinition(construtor);
        construtor.add(FRENTE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FRENTE, ctx.getClickedFace().getOpposite());
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState estado) {
        return new ExtratorBE(pos, estado);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level nivel, BlockState estado, BlockEntityType<T> tipo) {
        return nivel.isClientSide() ? null : createTickerHelper(tipo, Maquinas.EXTRATOR_BE.get(), MaquinaBE::tick);
    }
}
