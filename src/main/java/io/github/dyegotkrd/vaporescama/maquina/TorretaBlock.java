package io.github.dyegotkrd.vaporescama.maquina;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Torreta de rebites (PLAN-0040): máquina de vapor que atira; sem tela (o clique não abre nada). */
public class TorretaBlock extends BlocoMaquina {
    /** Nome do dado no construtor, como os blocos do PLAN-0022. */
    private final String maquina;
    private final MapCodec<TorretaBlock> codec;

    public TorretaBlock(String maquina, Properties propriedades) {
        super(propriedades);
        this.maquina = maquina;
        this.codec = simpleCodec(p -> new TorretaBlock(maquina, p));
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
    public BlockEntity newBlockEntity(BlockPos pos, BlockState estado) {
        return new TorretaBE(pos, estado);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState estado, Level nivel, BlockPos pos, Player jogador, BlockHitResult alvo) {
        return InteractionResult.PASS;
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level nivel, BlockState estado, BlockEntityType<T> tipo) {
        return nivel.isClientSide() ? null : createTickerHelper(tipo, Maquinas.TORRETA_BE.get(), MaquinaBE::tick);
    }
}
