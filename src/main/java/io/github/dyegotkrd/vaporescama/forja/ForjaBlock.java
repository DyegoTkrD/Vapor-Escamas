package io.github.dyegotkrd.vaporescama.forja;

import com.mojang.serialization.MapCodec;
import io.github.dyegotkrd.vaporescama.maquina.BlocoBancada;
import io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.som.Sons;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Forja a vapor (PLAN-0041): todo clique abre a tela; funil põe molde e lingote, tira a parte. Som da caldeira, reaproveitado. */
public class ForjaBlock extends BlocoBancada<ForjaBE> {
    public static final MapCodec<ForjaBlock> CODEC = simpleCodec(ForjaBlock::new);

    public ForjaBlock(Properties propriedades) {
        super(propriedades, Maquinas.FORJA_BE);
    }

    @Override
    public String maquina() {
        return "forja_a_vapor";
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public void animateTick(BlockState estado, Level nivel, BlockPos pos, RandomSource aleatorio) {
        super.animateTick(estado, nivel, pos, aleatorio);
        if (Sons.maquinaToca(estado.getValue(EstadoMaquina.PROPRIEDADE), false)) {
            Sons.maquina(nivel, pos, aleatorio, Sons.CALDEIRA);
        }
    }
}
