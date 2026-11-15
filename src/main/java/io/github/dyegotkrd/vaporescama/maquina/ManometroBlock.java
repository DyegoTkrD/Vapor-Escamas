package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Mostra a pressão da rede no ponteiro (0 a 7) e, com clique, em número. */
public class ManometroBlock extends Block implements BlocoVapor {
    public static final IntegerProperty PONTEIRO = IntegerProperty.create("ponteiro", 0, 7);

    public ManometroBlock(Properties propriedades) {
        super(propriedades);
        registerDefaultState(stateDefinition.any().setValue(PONTEIRO, 0));
    }

    @Override
    public String maquina() {
        return "manometro";
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> construtor) {
        construtor.add(PONTEIRO);
    }

    /** {@code escala} é a pressão que põe o ponteiro no fim. */
    public static int ponteiro(double pressao, double escala) {
        return escala <= 0 ? 0 : (int) Math.max(0, Math.min(7, Math.round(pressao / escala * 7)));
    }

    @Override
    protected void onPlace(BlockState estado, Level nivel, BlockPos pos, BlockState antigo, boolean movido) {
        BlocoVapor.aoColocar(estado, nivel, pos, antigo);
        nivel.scheduleTick(pos, this, intervalo());
    }

    private int intervalo() {
        return (int) Math.max(1, DadosMaquinas.de(maquina()).map(m -> m.numero("intervalo")).orElse(20.0));
    }

    @Override
    protected void onRemove(BlockState estado, Level nivel, BlockPos pos, BlockState novo, boolean movido) {
        BlocoVapor.aoRemover(estado, nivel, pos, novo);
        super.onRemove(estado, nivel, pos, novo, movido);
    }

    @Override
    protected void tick(BlockState estado, ServerLevel nivel, BlockPos pos, RandomSource aleatorio) {
        RedeVapor rede = BlocoVapor.rede(nivel, pos);
        double escala = DadosMaquinas.de(maquina()).map(m -> m.numero("escala")).orElse(0.0);
        int novo = ponteiro(rede == null ? 0 : rede.pressao(), escala);
        if (novo != estado.getValue(PONTEIRO)) {
            nivel.setBlock(pos, estado.setValue(PONTEIRO, novo), Block.UPDATE_CLIENTS);
        }
        nivel.scheduleTick(pos, this, intervalo());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState estado, Level nivel, BlockPos pos, Player jogador, BlockHitResult alvo) {
        if (!nivel.isClientSide()) {
            RedeVapor rede = BlocoVapor.rede(nivel, pos);
            jogador.displayClientMessage(Component.translatable("vaporescama.manometro.leitura",
                    String.format("%.2f", rede == null ? 0 : rede.pressao()), String.format("%.0f", rede == null ? 0 : rede.vapor())), true);
        }
        return InteractionResult.sidedSuccess(nivel.isClientSide());
    }
}
