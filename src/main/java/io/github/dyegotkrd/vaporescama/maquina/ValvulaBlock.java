package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Válvula de alívio: joga fora o vapor acima do limite, e apita. Desperdiça de propósito (GDD). */
public class ValvulaBlock extends Block implements BlocoVapor {
    public static final BooleanProperty ABERTA = BlockStateProperties.OPEN;

    public ValvulaBlock(Properties propriedades) {
        super(propriedades);
        registerDefaultState(stateDefinition.any().setValue(ABERTA, false));
    }

    @Override
    public String maquina() {
        return "valvula";
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> construtor) {
        construtor.add(ABERTA);
    }

    @Override
    protected void onPlace(BlockState estado, Level nivel, BlockPos pos, BlockState antigo, boolean movido) {
        BlocoVapor.aoColocar(estado, nivel, pos, antigo);
        nivel.scheduleTick(pos, this, intervalo());
    }

    private int intervalo() {
        return (int) Math.max(1, DadosMaquinas.de(maquina()).map(m -> m.numero("intervalo")).orElse(20.0));
    }

    @Override
    protected void onRemove(BlockState estado, Level nivel, BlockPos pos, BlockState novo, boolean movido) {
        BlocoVapor.aoRemover(estado, nivel, pos, novo);
        super.onRemove(estado, nivel, pos, novo, movido);
    }

    @Override
    protected void tick(BlockState estado, ServerLevel nivel, BlockPos pos, RandomSource aleatorio) {
        RedeVapor rede = BlocoVapor.rede(nivel, pos);
        double limite = DadosMaquinas.de(maquina()).map(m -> m.numero("limite")).orElse(Double.MAX_VALUE);
        boolean abriu = rede != null && rede.aliviarAcima(limite) > 0;
        if (abriu != estado.getValue(ABERTA)) {
            nivel.setBlock(pos, estado.setValue(ABERTA, abriu), Block.UPDATE_CLIENTS);
        }
        if (abriu && aleatorio.nextInt(4) == 0) {
            // shortcut: apito provisório do jogo base; som próprio na TASK-0011
            nivel.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6f, 1.6f);
        }
        nivel.scheduleTick(pos, this, intervalo());
    }

    @Override
    public void animateTick(BlockState estado, Level nivel, BlockPos pos, RandomSource aleatorio) {
        if (estado.getValue(ABERTA)) {
            for (int i = 0; i < 3; i++) {
                nivel.addParticle(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                        (aleatorio.nextDouble() - 0.5) * 0.05, 0.12, (aleatorio.nextDouble() - 0.5) * 0.05);
            }
        }
    }
}
