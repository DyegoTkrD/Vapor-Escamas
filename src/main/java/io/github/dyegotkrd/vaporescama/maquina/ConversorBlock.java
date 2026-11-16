package io.github.dyegotkrd.vaporescama.maquina;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Vapor vira FE aqui e só aqui (GDD): compatibilidade com outros mods. */
public class ConversorBlock extends BlocoMaquina {
    public static final MapCodec<ConversorBlock> CODEC = simpleCodec(ConversorBlock::new);

    public ConversorBlock(Properties propriedades) {
        super(propriedades);
    }

    @Override
    public String maquina() {
        return "conversor";
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState estado) {
        return new ConversorBE(pos, estado);
    }

    @Override
    public void animateTick(BlockState estado, Level nivel, BlockPos pos, RandomSource aleatorio) {
        if (estado.getValue(EstadoMaquina.PROPRIEDADE) == EstadoMaquina.FUNCIONANDO) {
            io.github.dyegotkrd.vaporescama.som.Sons.maquina(nivel, pos, aleatorio, io.github.dyegotkrd.vaporescama.som.Sons.CONVERSOR);
        }
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level nivel, BlockState estado, BlockEntityType<T> tipo) {
        return nivel.isClientSide() ? null : createTickerHelper(tipo, Maquinas.CONVERSOR_BE.get(), MaquinaBE::tick);
    }
}
