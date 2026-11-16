package io.github.dyegotkrd.vaporescama.montagem;

import com.mojang.serialization.MapCodec;
import io.github.dyegotkrd.vaporescama.maquina.BlocoBancada;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import net.minecraft.world.level.block.BaseEntityBlock;

/** Montadora a vapor (PLAN-0009): todo clique abre a tela; funil põe parte e tira a arma. */
public class MontadoraBlock extends BlocoBancada<MontadoraBE> {
    public static final MapCodec<MontadoraBlock> CODEC = simpleCodec(MontadoraBlock::new);

    public MontadoraBlock(Properties propriedades) {
        super(propriedades, Maquinas.MONTADORA_BE);
    }

    @Override
    public String maquina() {
        return "montadora";
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }
}
