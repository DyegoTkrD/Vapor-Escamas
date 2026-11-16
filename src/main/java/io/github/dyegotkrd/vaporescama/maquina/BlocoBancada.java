package io.github.dyegotkrd.vaporescama.maquina;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Supplier;

/**
 * Bloco das estações de equipamento (PLAN-0009: montadora e bancada de ajuste): cria o bloco-entidade, liga o tick do
 * molde e solta faísca trabalhando. Todo clique abre a tela (com várias entradas, não há um lugar óbvio para o clique pôr o item).
 */
public abstract class BlocoBancada<B extends MaquinaBancadaBE<?>> extends BlocoMaquina {
    private final Supplier<BlockEntityType<B>> tipo;

    protected BlocoBancada(Properties propriedades, Supplier<BlockEntityType<B>> tipo) {
        super(propriedades);
        this.tipo = tipo;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState estado) {
        return tipo.get().create(pos, estado);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level nivel, BlockState estado, BlockEntityType<T> t) {
        return nivel.isClientSide() ? null : createTickerHelper(t, tipo.get(), MaquinaBE::tick);
    }

    @Override
    public void animateTick(BlockState estado, Level nivel, BlockPos pos, RandomSource aleatorio) {
        EstadoMaquina e = estado.getValue(EstadoMaquina.PROPRIEDADE);
        if (e != EstadoMaquina.PARADA) {
            nivel.addParticle(e == EstadoMaquina.PERIGO ? ParticleTypes.CLOUD : ParticleTypes.CRIT,
                    pos.getX() + aleatorio.nextDouble(), pos.getY() + 1.0, pos.getZ() + aleatorio.nextDouble(), 0, 0.05, 0);
        }
    }
}
