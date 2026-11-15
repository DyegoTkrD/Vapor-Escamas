package io.github.dyegotkrd.vaporescama.maquina;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

public class TuboBlock extends Block implements BlocoVapor {
    private static final VoxelShape CENTRO = Block.box(5, 5, 5, 11, 11, 11);
    private static final Map<Direction, VoxelShape> BRACOS = Map.of(
            Direction.NORTH, Block.box(5, 5, 0, 11, 11, 5), Direction.SOUTH, Block.box(5, 5, 11, 11, 11, 16),
            Direction.WEST, Block.box(0, 5, 5, 5, 11, 11), Direction.EAST, Block.box(11, 5, 5, 16, 11, 11),
            Direction.DOWN, Block.box(5, 0, 5, 11, 5, 11), Direction.UP, Block.box(5, 11, 5, 11, 16, 11));
    // Cliente e servidor integrado consultam ao mesmo tempo no jogo local.
    private final Map<BlockState, VoxelShape> formas = new ConcurrentHashMap<>();

    public TuboBlock(Properties propriedades) {
        super(propriedades);
        BlockState padrao = stateDefinition.any();
        for (BooleanProperty p : PipeBlock.PROPERTY_BY_DIRECTION.values()) {
            padrao = padrao.setValue(p, false);
        }
        registerDefaultState(padrao);
    }

    @Override
    public String maquina() {
        return "tubo";
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> construtor) {
        PipeBlock.PROPERTY_BY_DIRECTION.values().forEach(construtor::add);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState estado = defaultBlockState();
        for (Direction d : Direction.values()) {
            BlockState viz = ctx.getLevel().getBlockState(ctx.getClickedPos().relative(d));
            estado = estado.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d), viz.getBlock() instanceof BlocoVapor);
        }
        return estado;
    }

    @Override
    protected BlockState updateShape(BlockState estado, Direction direcao, BlockState vizinho, LevelAccessor nivel, BlockPos pos, BlockPos posVizinho) {
        return estado.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(direcao), vizinho.getBlock() instanceof BlocoVapor);
    }

    @Override
    protected VoxelShape getShape(BlockState estado, BlockGetter nivel, BlockPos pos, CollisionContext ctx) {
        return formas.computeIfAbsent(estado, e -> {
            VoxelShape forma = CENTRO;
            for (Direction d : Direction.values()) {
                if (e.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d))) {
                    forma = Shapes.or(forma, BRACOS.get(d));
                }
            }
            return forma;
        });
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
