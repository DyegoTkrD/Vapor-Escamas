package io.github.dyegotkrd.vaporescama.maquina;

import com.mojang.serialization.MapCodec;
import io.github.dyegotkrd.vaporescama.som.Sons;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Clique com item que tem receita põe na entrada; os outros cliques abrem a tela; funil nos dois sentidos. */
public class TrituradorBlock extends BlocoProcesso<TrituradorBE> {
    /** Nome do dado (PLAN-0022): a de média pressão é o mesmo bloco com outro JSON. */
    private final String maquina;
    private final MapCodec<TrituradorBlock> codec;

    public TrituradorBlock(String maquina, Properties propriedades) {
        super(propriedades, Maquinas.TRITURADOR_BE);
        this.maquina = maquina;
        this.codec = simpleCodec(p -> new TrituradorBlock(maquina, p));
    }

    @Override
    public String maquina() {
        return maquina;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return codec;
    }

    @Override
    public void animateTick(BlockState estado, Level nivel, BlockPos pos, RandomSource aleatorio) {
        EstadoMaquina e = estado.getValue(EstadoMaquina.PROPRIEDADE);
        if (e != EstadoMaquina.PARADA) {
            nivel.addParticle(e == EstadoMaquina.PERIGO ? ParticleTypes.CLOUD : ParticleTypes.CRIT,
                    pos.getX() + aleatorio.nextDouble(), pos.getY() + 1.0, pos.getZ() + aleatorio.nextDouble(), 0, 0.05, 0);
        }
        if (Sons.maquinaToca(e, false)) {
            Sons.maquina(nivel, pos, aleatorio, Sons.TRITURADOR);
        }
    }
}
