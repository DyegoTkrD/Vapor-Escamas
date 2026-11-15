package io.github.dyegotkrd.vaporescama.maquina;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Clique com item que funde põe na entrada; os outros cliques abrem a tela; funil nos dois sentidos (como o triturador). */
public class FornalhaBlock extends BlocoProcesso<FornalhaBE> {
    public static final MapCodec<FornalhaBlock> CODEC = simpleCodec(FornalhaBlock::new);

    public FornalhaBlock(Properties propriedades) {
        super(propriedades, Maquinas.FORNALHA_BE);
    }

    @Override
    public String maquina() {
        return "fornalha_vapor";
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public void animateTick(BlockState estado, Level nivel, BlockPos pos, RandomSource aleatorio) {
        EstadoMaquina e = estado.getValue(EstadoMaquina.PROPRIEDADE);
        if (e != EstadoMaquina.PARADA) {
            nivel.addParticle(e == EstadoMaquina.PERIGO ? ParticleTypes.CLOUD : ParticleTypes.FLAME,
                    pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 0, 0.02, 0);
        }
    }
}
