package io.github.dyegotkrd.vaporescama.ajuste;

import com.mojang.serialization.MapCodec;
import io.github.dyegotkrd.vaporescama.maquina.BlocoBancada;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import net.minecraft.world.level.block.BaseEntityBlock;

/** Bancada de ajuste (PLAN-0009): todo clique abre a tela; funil põe equipamento e material, tira da saída. */
public class BancadaAjusteBlock extends BlocoBancada<BancadaAjusteBE> {
    public static final MapCodec<BancadaAjusteBlock> CODEC = simpleCodec(BancadaAjusteBlock::new);

    public BancadaAjusteBlock(Properties propriedades) {
        super(propriedades, Maquinas.AJUSTE_BE);
    }

    @Override
    public String maquina() {
        return "bancada_ajuste";
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }
}
