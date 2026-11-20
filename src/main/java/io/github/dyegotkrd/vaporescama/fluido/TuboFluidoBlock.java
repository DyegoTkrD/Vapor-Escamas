package io.github.dyegotkrd.vaporescama.fluido;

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
 * Tubo de fluido (PLAN-0026): só liga, não guarda nada e não tem bloco-entidade; quem move é a bomba, que percorre os
 * tubos. Liga em outro tubo de fluido, na bomba (só no eixo dela) e em bloco com capacidade de fluido. Não é bloco de
 * vapor: não liga no tubo de vapor nem entra na rede.
 */
public class TuboFluidoBlock extends Block {
    private static final VoxelShape CENTRO = Block.box(5, 5, 5, 11, 11, 11);
    private static final Map<Direction, VoxelShape> BRACOS = Map.of(
            Direction.NORTH, Block.box(5, 5, 0, 11, 11, 5), Direction.SOUTH, Block.box(5, 5, 11, 11, 11, 16),
            Direction.WEST, Block.box(0, 5, 5, 5, 11, 11), Direction.EAST, Block.box(11, 5, 5, 16, 11, 11),
            Direction.DOWN, Block.box(5, 0, 5, 11, 5, 11), Direction.UP, Block.box(5, 11, 5, 11, 16, 11));
    // Cliente e servidor integrado consultam ao mesmo tempo no jogo local.
    private final Map<BlockState, VoxelShape> formas = new ConcurrentHashMap<>();

    public TuboFluidoBlock(Properties propriedades) {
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
            BlockPos viz = ctx.getClickedPos().relative(d);
            estado = estado.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d), liga(ctx.getLevel(), viz, ctx.getLevel().getBlockState(viz), d));
        }
        return estado;
    }

    @Override
    protected BlockState updateShape(BlockState estado, Direction direcao, BlockState vizinho, LevelAccessor nivel, BlockPos pos, BlockPos posVizinho) {
        return estado.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(direcao), liga(nivel, posVizinho, vizinho, direcao));
    }

    /** O vizinho na direção {@code d} recebe o braço. */
    static boolean liga(LevelAccessor nivel, BlockPos pos, BlockState vizinho, Direction d) {
        if (vizinho.getBlock() instanceof TuboFluidoBlock) {
            return true;
        }
        if (vizinho.getBlock() instanceof BombaBlock) {
            return vizinho.getValue(BombaBlock.FRENTE).getAxis() == d.getAxis();
        }
        return nivel instanceof Level l && vizinho.hasBlockEntity() && l.getCapability(Capabilities.FluidHandler.BLOCK, pos, vizinho, null, d.getOpposite()) != null;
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
