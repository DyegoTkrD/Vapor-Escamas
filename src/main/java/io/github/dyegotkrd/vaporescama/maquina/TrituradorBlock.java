package io.github.dyegotkrd.vaporescama.maquina;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Clique com item que tem receita põe na entrada; os outros cliques abrem a tela; funil nos dois sentidos. */
public class TrituradorBlock extends BlocoMaquina {
    public static final MapCodec<TrituradorBlock> CODEC = simpleCodec(TrituradorBlock::new);

    public TrituradorBlock(Properties propriedades) {
        super(propriedades);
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
    public BlockEntity newBlockEntity(BlockPos pos, BlockState estado) {
        return new TrituradorBE(pos, estado);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level nivel, BlockState estado, BlockEntityType<T> tipo) {
        return nivel.isClientSide() ? null : createTickerHelper(tipo, Maquinas.TRITURADOR_BE.get(), TrituradorBE::tick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack item, BlockState estado, Level nivel, BlockPos pos, Player jogador, InteractionHand mao, BlockHitResult alvo) {
        // Mão vazia ou item sem receita seguem para useWithoutItem, que abre a tela.
        if (!(nivel.getBlockEntity(pos) instanceof TrituradorBE be) || !TrituradorBE.temReceita(nivel, item)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!nivel.isClientSide()) {
            ItemStack sobra = be.itens().insertItem(TrituradorBE.ENTRADA, item.copy(), false);
            if (!jogador.getAbilities().instabuild) {
                jogador.setItemInHand(mao, sobra);
            }
        }
        return ItemInteractionResult.sidedSuccess(nivel.isClientSide());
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
