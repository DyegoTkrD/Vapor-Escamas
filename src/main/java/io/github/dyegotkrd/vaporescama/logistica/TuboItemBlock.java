package io.github.dyegotkrd.vaporescama.logistica;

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
import net.neoforged.neoforge.capabilities.Capabilities;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tubo de item (PLAN-0027): bloco simples, sem bloco-entidade; nenhum item fica nele. Quem move é o extrator, que acha
 * os destinos pelos tubos ({@link Rota}). Liga em outro bloco da malha de itens e em vizinho com inventário pela face
 * que encosta; não liga em tubo de vapor. Mais fino que o tubo de vapor.
 */
public class TuboItemBlock extends Block implements BlocoItem {
    private static final VoxelShape CENTRO = Block.box(6, 6, 6, 10, 10, 10);
    private static final Map<Direction, VoxelShape> BRACOS = Map.of(
            Direction.NORTH, Block.box(6, 6, 0, 10, 10, 6), Direction.SOUTH, Block.box(6, 6, 10, 10, 10, 16),
            Direction.WEST, Block.box(0, 6, 6, 6, 10, 10), Direction.EAST, Block.box(10, 6, 6, 16, 10, 10),
            Direction.DOWN, Block.box(6, 0, 6, 10, 6, 10), Direction.UP, Block.box(6, 10, 6, 10, 16, 10));
    // Cliente e servidor integrado consultam ao mesmo tempo no jogo local.
    private final Map<BlockState, VoxelShape> formas = new ConcurrentHashMap<>();

    public TuboItemBlock(Properties propriedades) {
        super(propriedades);
        BlockState padrao = stateDefinition.any();
        for (BooleanProperty p : PipeBlock.PROPERTY_BY_DIRECTION.values()) {
            padrao = padrao.setValue(p, false);
        }
        registerDefaultState(padrao);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> construtor) {
        PipeBlock.PROPERTY_BY_DIRECTION.values().forEach(construtor::add);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState estado = defaultBlockState();
        for (Direction d : Direction.values()) {
            estado = estado.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d), liga(ctx.getLevel(), ctx.getClickedPos(), d));
        }
        return estado;
    }

    @Override
    protected BlockState updateShape(BlockState estado, Direction direcao, BlockState vizinho, LevelAccessor nivel, BlockPos pos, BlockPos posVizinho) {
        return estado.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(direcao), liga(nivel, pos, direcao));
    }

    /** O braço vai até bloco da malha de itens e até quem tem inventário pela face que encosta no tubo. */
    static boolean liga(LevelAccessor nivel, BlockPos pos, Direction d) {
        BlockPos p = pos.relative(d);
        return nivel.getBlockState(p).getBlock() instanceof BlocoItem
                || nivel instanceof Level l && l.getCapability(Capabilities.ItemHandler.BLOCK, p, d.getOpposite()) != null;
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
}
