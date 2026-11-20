package io.github.dyegotkrd.vaporescama.fluido;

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
 * Bomba a vapor (PLAN-0026): bloco de vapor (entra na rede, gasta vapor) com frente. Puxa das costas e manda pelos tubos
 * de fluido da frente. A frente aponta para onde quem a pôs olhava, como o redutor: de pé na fonte, olhando para o destino.
 */
public class BombaBlock extends BlocoMaquina {
    public static final MapCodec<BombaBlock> CODEC = simpleCodec(BombaBlock::new);
    public static final DirectionProperty FRENTE = BlockStateProperties.FACING;

    public BombaBlock(Properties propriedades) {
        super(propriedades);
        registerDefaultState(defaultBlockState().setValue(FRENTE, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> construtor) {
        super.createBlockStateDefinition(construtor);
        construtor.add(FRENTE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FRENTE, ctx.getNearestLookingDirection());
    }

    @Override
    public String maquina() {
        return "bomba";
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState estado) {
        return new BombaBE(pos, estado);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level nivel, BlockState estado, BlockEntityType<T> tipo) {
        return nivel.isClientSide() ? null : createTickerHelper(tipo, Maquinas.BOMBA_BE.get(), MaquinaBE::tick);
    }
}
