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

/**
 * Tubo de vapor. O nome do dado vem do construtor (PLAN-0022): o comum e o reforçado são o mesmo bloco com teto
 * diferente no JSON. Liga em bloco de vapor e no redutor (só no eixo dele).
 */
public class TuboBlock extends Block implements BlocoVapor {
    /** De quantos em quantos ticks a rede acima do teto solta vapor e chia (efeito, não balanceamento). */
    private static final int CHIADO = 10;
    /** Quantos tubos fracos chiam de cada vez, para uma rede longa não encher o mundo de partícula. */
    private static final int MAX_CHIANDO = 4;
    private final String maquina;
    private static final VoxelShape CENTRO = Block.box(5, 5, 5, 11, 11, 11);
    private static final Map<Direction, VoxelShape> BRACOS = Map.of(
            Direction.NORTH, Block.box(5, 5, 0, 11, 11, 5), Direction.SOUTH, Block.box(5, 5, 11, 11, 11, 16),
            Direction.WEST, Block.box(0, 5, 5, 5, 11, 11), Direction.EAST, Block.box(11, 5, 5, 16, 11, 11),
            Direction.DOWN, Block.box(5, 0, 5, 11, 5, 11), Direction.UP, Block.box(5, 11, 5, 11, 16, 11));
    // Cliente e servidor integrado consultam ao mesmo tempo no jogo local.
    private final Map<BlockState, VoxelShape> formas = new ConcurrentHashMap<>();

    public TuboBlock(String maquina, Properties propriedades) {
        super(propriedades);
        this.maquina = maquina;
        BlockState padrao = stateDefinition.any();
        for (BooleanProperty p : PipeBlock.PROPERTY_BY_DIRECTION.values()) {
            padrao = padrao.setValue(p, false);
        }
        registerDefaultState(padrao);
    }

    @Override
    public String maquina() {
        return maquina;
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
            estado = estado.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d), liga(viz, d));
        }
        return estado;
    }

    @Override
    protected BlockState updateShape(BlockState estado, Direction direcao, BlockState vizinho, LevelAccessor nivel, BlockPos pos, BlockPos posVizinho) {
        return estado.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(direcao), liga(vizinho, direcao));
    }

    /** O braço vai até bloco de vapor e até o redutor, este só no eixo dele (frente e costas). */
    private static boolean liga(BlockState vizinho, Direction d) {
        return vizinho.getBlock() instanceof BlocoVapor
                || vizinho.getBlock() instanceof RedutorBlock && vizinho.getValue(RedutorBlock.FRENTE).getAxis() == d.getAxis();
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

    /**
     * Tick do teto das redes do nível (PLAN-0022): acima do teto, os tubos fracos carregados chiam e soltam vapor; no
     * estouro, um deles quebra e cai como item. Sem tubo fraco carregado, espera o próximo prazo.
     */
    public static void aoTickNivel(net.neoforged.neoforge.event.tick.LevelTickEvent.Post evento) {
        if (!(evento.getLevel() instanceof net.minecraft.server.level.ServerLevel nivel)) {
            return;
        }
        for (var excesso : io.github.dyegotkrd.vaporescama.vapor.GerenciadorRedes.de(nivel).tickTetos()) {
            var carregados = excesso.tubosFracos().stream().filter(nivel::isLoaded).toList();
            if (excesso.resultado() == io.github.dyegotkrd.vaporescama.vapor.RedeVapor.Teto.ESTOUROU) {
                if (!carregados.isEmpty()) {
                    nivel.destroyBlock(carregados.get(0), true);
                }
            } else if (nivel.getGameTime() % CHIADO == 0) {
                for (BlockPos p : carregados.subList(0, Math.min(MAX_CHIANDO, carregados.size()))) {
                    nivel.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
                            3, 0.2, 0.2, 0.2, 0.02);
                    nivel.playSound(null, p, io.github.dyegotkrd.vaporescama.som.Sons.VALVULA.get(),
                            net.minecraft.sounds.SoundSource.BLOCKS, 0.6f, 1.4f);
                }
            }
        }
    }

    @Override
    protected void onRemove(BlockState estado, Level nivel, BlockPos pos, BlockState novo, boolean movido) {
        BlocoVapor.aoRemover(estado, nivel, pos, novo);
        super.onRemove(estado, nivel, pos, novo, movido);
    }
}
