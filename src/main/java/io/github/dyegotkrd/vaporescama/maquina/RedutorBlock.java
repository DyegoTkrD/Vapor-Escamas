package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.Redutor;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

import java.util.Optional;

/**
 * Redutor de pressão (PLAN-0022): fica fora da rede (não é {@link BlocoVapor}), então separa a rede das costas da rede
 * da frente sem mexer no {@code GerenciadorRedes}. A cada {@code intervalo} ticks leva vapor das costas para a frente
 * até a pressão de {@code saida} ({@link Redutor#passar}). A frente aponta para onde quem o pôs olhava: de pé na
 * rede forte, olhando para a fraca.
 */
public class RedutorBlock extends Block {
    public static final DirectionProperty FRENTE = BlockStateProperties.FACING;

    public RedutorBlock(Properties propriedades) {
        super(propriedades);
        registerDefaultState(stateDefinition.any().setValue(FRENTE, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> construtor) {
        construtor.add(FRENTE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FRENTE, ctx.getNearestLookingDirection());
    }

    private static Optional<DadosMaquinas.Redutor> dados() {
        return DadosMaquinas.de("redutor", DadosMaquinas.Redutor.class);
    }

    /** Sem dados, tenta de novo a cada segundo: o erro está no log e o /reload conserta. */
    private void agendar(Level nivel, BlockPos pos) {
        nivel.scheduleTick(pos, this, dados().map(DadosMaquinas.Redutor::intervalo).orElse(20));
    }

    @Override
    protected void onPlace(BlockState estado, Level nivel, BlockPos pos, BlockState antigo, boolean movido) {
        agendar(nivel, pos);
    }

    @Override
    protected void tick(BlockState estado, ServerLevel nivel, BlockPos pos, RandomSource aleatorio) {
        Direction frente = estado.getValue(FRENTE);
        BlockPos fraca = pos.relative(frente), forte = pos.relative(frente.getOpposite());
        var d = dados();
        RedeVapor.Leitura lf = BlocoVapor.ler(nivel, forte), lw = BlocoVapor.ler(nivel, fraca);
        // Lê antes; só pega as redes para mexer (o que as marca para salvar) quando há o que passar.
        if (d.isPresent() && lf != null && lw != null && lf.pressao() > d.get().saida() && lw.pressao() < d.get().saida()) {
            Redutor.passar(BlocoVapor.mexer(nivel, forte), BlocoVapor.mexer(nivel, fraca), d.get().saida(),
                    d.get().vazao() * d.get().intervalo());
        }
        agendar(nivel, pos);
    }
}
