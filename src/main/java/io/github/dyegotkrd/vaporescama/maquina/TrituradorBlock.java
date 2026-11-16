package io.github.dyegotkrd.vaporescama.maquina;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Clique com item que tem receita põe na entrada; os outros cliques abrem a tela; funil nos dois sentidos. */
public class TrituradorBlock extends BlocoProcesso<TrituradorBE> {
    public static final MapCodec<TrituradorBlock> CODEC = simpleCodec(TrituradorBlock::new);

    public TrituradorBlock(Properties propriedades) {
        super(propriedades, Maquinas.TRITURADOR_BE);
    }

    @Override
    public String maquina() {
        return "triturador";
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public void animateTick(BlockState estado, Level nivel, BlockPos pos, RandomSource aleatorio) {
        EstadoMaquina e = estado.getValue(EstadoMaquina.PROPRIEDADE);
        if (e != EstadoMaquina.PARADA) {
            nivel.addParticle(e == EstadoMaquina.PERIGO ? ParticleTypes.CLOUD : ParticleTypes.CRIT,
                    pos.getX() + aleatorio.nextDouble(), pos.getY() + 1.0, pos.getZ() + aleatorio.nextDouble(), 0, 0.05, 0);
        }
        if (e == EstadoMaquina.FUNCIONANDO) {
            io.github.dyegotkrd.vaporescama.som.Sons.maquina(nivel, pos, aleatorio, io.github.dyegotkrd.vaporescama.som.Sons.TRITURADOR);
        }
    }
}
