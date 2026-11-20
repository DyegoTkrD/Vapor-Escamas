package io.github.dyegotkrd.vaporescama.maquina;

import com.mojang.serialization.MapCodec;
import io.github.dyegotkrd.vaporescama.fluido.TanqueFluidoBlock;
import io.github.dyegotkrd.vaporescama.som.Sons;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

/** Lavadora de minério (PLAN-0026): o balde enche o tanque; o bruto entra na entrada; os outros cliques abrem a tela. */
public class LavadoraBlock extends BlocoProcesso<LavadoraBE> {
    public static final MapCodec<LavadoraBlock> CODEC = simpleCodec(LavadoraBlock::new);

    public LavadoraBlock(Properties propriedades) {
        super(propriedades, Maquinas.LAVADORA_BE);
    }

    @Override
    public String maquina() {
        return "lavadora";
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack item, BlockState estado, Level nivel, BlockPos pos, Player jogador,
                                              InteractionHand mao, BlockHitResult alvo) {
        ItemInteractionResult balde = TanqueFluidoBlock.balde(item, nivel, pos, jogador, mao, alvo);
        return balde != ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION ? balde : super.useItemOn(item, estado, nivel, pos, jogador, mao, alvo);
    }

    @Override
    public void animateTick(BlockState estado, Level nivel, BlockPos pos, RandomSource aleatorio) {
        EstadoMaquina e = estado.getValue(EstadoMaquina.PROPRIEDADE);
        if (e != EstadoMaquina.PARADA) {
            nivel.addParticle(e == EstadoMaquina.PERIGO ? ParticleTypes.CLOUD : ParticleTypes.SPLASH,
                    pos.getX() + aleatorio.nextDouble(), pos.getY() + 1.0, pos.getZ() + aleatorio.nextDouble(), 0, 0.05, 0);
        }
        if (Sons.maquinaToca(e, false)) {
            Sons.maquina(nivel, pos, aleatorio, Sons.TRITURADOR);
        }
    }

    @Override
    public void appendHoverText(ItemStack pilha, Item.TooltipContext contexto, List<Component> dica, TooltipFlag flag) {
        dica.add(Component.translatable("vaporescama.dica.perde_fluido").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
