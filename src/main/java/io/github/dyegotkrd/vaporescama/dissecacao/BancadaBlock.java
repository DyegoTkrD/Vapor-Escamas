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
    /** Nome do dado (PLAN-0030): a do tier 2 é o mesmo bloco com outro JSON ({@code tier}, faixa e tanque). */
    private final String maquina;
    private final MapCodec<BancadaBlock> codec;

    public BancadaBlock(String maquina, Properties propriedades) {
        super(propriedades, Maquinas.BANCADA_BE);
        this.maquina = maquina;
        this.codec = simpleCodec(p -> new BancadaBlock(maquina, p));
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
            nivel.addParticle(e == EstadoMaquina.PERIGO ? ParticleTypes.CLOUD : ParticleTypes.WHITE_ASH,
                    pos.getX() + aleatorio.nextDouble(), pos.getY() + 1.0, pos.getZ() + aleatorio.nextDouble(), 0, 0.05, 0);
        }
    }

    /** A do tier 2 tem tanque: quebrar perde o gás de dentro, como o tanque de fluido (PLAN-0026). */
    @Override
    public void appendHoverText(net.minecraft.world.item.ItemStack pilha, net.minecraft.world.item.Item.TooltipContext contexto,
                                java.util.List<net.minecraft.network.chat.Component> dica, net.minecraft.world.item.TooltipFlag flag) {
        if (!maquina.equals("bancada")) {
            dica.add(net.minecraft.network.chat.Component.translatable("vaporescama.dica.perde_fluido").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }
}
