package io.github.dyegotkrd.vaporescama.maquina;

import com.mojang.serialization.MapCodec;
import io.github.dyegotkrd.vaporescama.som.Sons;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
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

/**
 * Caldeira. Nome do dado e item do núcleo vêm do construtor (PLAN-0022): a de média pressão é a mesma caldeira com
 * outro JSON, e devolve no estouro o coração de pressão em vez da glândula.
 */
public class CaldeiraBlock extends BlocoMaquina {
    private final String maquina;
    private final java.util.function.Supplier<? extends net.minecraft.world.item.Item> nucleo;
    private final MapCodec<CaldeiraBlock> codec;

    public CaldeiraBlock(String maquina, java.util.function.Supplier<? extends net.minecraft.world.item.Item> nucleo, Properties propriedades) {
        super(propriedades);
        this.maquina = maquina;
        this.nucleo = nucleo;
        this.codec = simpleCodec(p -> new CaldeiraBlock(maquina, nucleo, p));
    }

    @Override
    public String maquina() {
        return maquina;
    }

    /** O item que o estouro devolve ({@code glandulas_estouro} do JSON diz quantos). */
    public net.minecraft.world.item.Item nucleo() {
        return nucleo.get();
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return codec;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState estado) {
        return new CaldeiraBE(pos, estado);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level nivel, BlockState estado, BlockEntityType<T> tipo) {
        return nivel.isClientSide() ? null : createTickerHelper(tipo, Maquinas.CALDEIRA_BE.get(), MaquinaBE::tick);
    }

    /** Combustível com a mão: entra o que couber no compartimento. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack item, BlockState estado, Level nivel, BlockPos pos, Player jogador, InteractionHand mao, BlockHitResult alvo) {
        if (!(nivel.getBlockEntity(pos) instanceof CaldeiraBE caldeira) || !CaldeiraBE.ehCombustivel(item)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!nivel.isClientSide()) {
            ItemStack sobra = caldeira.itens().insertItem(0, item.copy(), false);
            if (!jogador.getAbilities().instabuild) {
                jogador.setItemInHand(mao, sobra);
            }
        }
        return ItemInteractionResult.sidedSuccess(nivel.isClientSide());
    }

    @Override
    public void animateTick(BlockState estado, Level nivel, BlockPos pos, RandomSource aleatorio) {
        EstadoMaquina e = estado.getValue(EstadoMaquina.PROPRIEDADE);
        if (e == EstadoMaquina.PARADA) {
            return;
        }
        nivel.addParticle(e == EstadoMaquina.PERIGO ? ParticleTypes.LAVA : ParticleTypes.SMOKE,
                pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 0, 0.05, 0);
        if (Sons.maquinaToca(e, true)) {
            Sons.maquina(nivel, pos, aleatorio, Sons.CALDEIRA);
        }
    }
}
