package io.github.dyegotkrd.vaporescama.covil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Respiradouro do covil (PLAN-0007, Fase 6): solta uma coluna alta de vapor, visível de longe, acima do covil do
 * Caldrax. É o que o jogador procura (decisão do Dyego). Sem bloco-entidade: só partícula no cliente.
 */
public class RespiradouroBlock extends Block {
    public RespiradouroBlock(Properties propriedades) {
        super(propriedades);
    }

    @Override
    public void animateTick(BlockState estado, Level nivel, BlockPos pos, RandomSource acaso) {
        // A fumaça de sinal da fogueira: sobe alto e é desenhada de longe (partícula "sempre visível").
        nivel.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true,
                pos.getX() + 0.5 + acaso.nextDouble() / 3 * (acaso.nextBoolean() ? 1 : -1), pos.getY() + 1.1,
                pos.getZ() + 0.5 + acaso.nextDouble() / 3 * (acaso.nextBoolean() ? 1 : -1), 0, 0.07, 0);
        if (acaso.nextInt(3) == 0) {
            nivel.addParticle(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 0, 0.15, 0);
        }
    }
}
