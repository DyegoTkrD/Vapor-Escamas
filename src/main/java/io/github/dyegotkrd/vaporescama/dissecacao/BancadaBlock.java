package io.github.dyegotkrd.vaporescama.dissecacao;

import com.mojang.serialization.MapCodec;
import io.github.dyegotkrd.vaporescama.maquina.BlocoProcesso;
import io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Clique com peça que tem receita põe na entrada; os outros cliques abrem a tela; funil nos dois sentidos. */
public class BancadaBlock extends BlocoProcesso<BancadaBE> {
    public static final MapCodec<BancadaBlock> CODEC = simpleCodec(BancadaBlock::new);

    public BancadaBlock(Properties propriedades) {
        super(propriedades, Maquinas.BANCADA_BE);
    }

    @Override
    public String maquina() {
        return "bancada";
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public void animateTick(BlockState estado, Level nivel, BlockPos pos, RandomSource aleatorio) {
        EstadoMaquina e = estado.getValue(EstadoMaquina.PROPRIEDADE);
        if (e != EstadoMaquina.PARADA) {
            nivel.addParticle(e == EstadoMaquina.PERIGO ? ParticleTypes.CLOUD : ParticleTypes.WHITE_ASH,
                    pos.getX() + aleatorio.nextDouble(), pos.getY() + 1.0, pos.getZ() + aleatorio.nextDouble(), 0, 0.05, 0);
        }
    }
}
