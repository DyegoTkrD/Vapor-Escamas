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

import java.util.Optional;
import java.util.UUID;

/**
 * Mostra a pressão da rede no ponteiro (0 a 7) e, com clique, em número para o dono com {@code manometro_exato}; para os
 * outros, em faixa (baixa, ok, alta) (Dyego, PLAN-0011); sem dono, número para todos. Bloco-entidade só para guardar o dono.
 */
public class ManometroBlock extends Block implements BlocoVapor, net.minecraft.world.level.block.EntityBlock {
    public enum Faixa { BAIXA, OK, ALTA }

    /** Abaixo de {@code baixa}, baixa; acima de {@code alta}, alta; nos limites, ok. */
    public static Faixa faixa(double pressao, double baixa, double alta) {
        return pressao < baixa ? Faixa.BAIXA : pressao > alta ? Faixa.ALTA : Faixa.OK;
    }

    @Override
    public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState estado) {
        return new ManometroBE(pos, estado);
    }

    /** A leitura do clique para este jogador (pública para os testes). */
    public static Component leitura(Level nivel, BlockPos pos, Player jogador) {
        RedeVapor.Leitura rede = BlocoVapor.ler(nivel, pos);
        double pressao = rede == null ? 0 : rede.pressao();
        // Sem dono (manômetro de antes do PLAN-0011, ou posto sem jogador): número para todos, como era.
        UUID dono = nivel.getBlockEntity(pos) instanceof ManometroBE be ? be.dono() : null;
        boolean exato = dono == null || jogador.getUUID().equals(dono)
                && io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.perk(jogador, "manometro_exato") >= 1;
        Component leitura;
        if (exato) {
            leitura = Component.translatable("vaporescama.manometro.leitura", String.format("%.2f", pressao), String.format("%.0f", rede == null ? 0 : rede.vapor()));
        } else {
            String maquina = nivel.getBlockState(pos).getBlock() instanceof BlocoVapor b ? b.maquina() : "manometro";
            var d = DadosMaquinas.de(maquina, DadosMaquinas.Manometro.class);
            Faixa f = d.map(m -> faixa(pressao, m.faixaBaixa(), m.faixaAlta())).orElse(Faixa.OK);
            leitura = Component.translatable("vaporescama.manometro.faixa." + f.name().toLowerCase());
        }
        // ver_rede (PLAN-0038): o dono com o perk lê também o que entra e sai da rede, por segundo
        var medida = rede == null ? null : BlocoVapor.mexer(nivel, pos);
        if (medida != null && dono != null && jogador.getUUID().equals(dono)
                && io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.perk(jogador, "ver_rede") >= 1) {
            double porSegundo = 20.0 / io.github.dyegotkrd.vaporescama.vapor.GerenciadorRedes.JANELA_MEDICAO;
            return Component.translatable("vaporescama.manometro.rede", leitura, String.format("%.1f", medida.entrou() * porSegundo),
                    String.format("%.1f", medida.saiu() * porSegundo));
        }
        return leitura;
    }
    public static final IntegerProperty PONTEIRO = IntegerProperty.create("ponteiro", 0, 7);
    /** Nome do dado (PLAN-0022): o reforçado é o mesmo manômetro com outra escala e outra faixa no JSON. */
    private final String maquina;

    public ManometroBlock(String maquina, Properties propriedades) {
        super(propriedades);
        this.maquina = maquina;
        registerDefaultState(stateDefinition.any().setValue(PONTEIRO, 0));
    }

    @Override
    public String maquina() {
        return maquina;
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
        agendar(nivel, pos);
    }

    private Optional<DadosMaquinas.Manometro> dados() {
        return DadosMaquinas.de(maquina(), DadosMaquinas.Manometro.class);
    }

    /** Sem dados, tenta de novo a cada segundo: o erro está no log e o /reload conserta. */
    private void agendar(Level nivel, BlockPos pos) {
        nivel.scheduleTick(pos, this, dados().map(DadosMaquinas.Manometro::intervalo).orElse(20));
    }

    @Override
    protected void onRemove(BlockState estado, Level nivel, BlockPos pos, BlockState novo, boolean movido) {
        BlocoVapor.aoRemover(estado, nivel, pos, novo);
        super.onRemove(estado, nivel, pos, novo, movido);
    }

    @Override
    protected void tick(BlockState estado, ServerLevel nivel, BlockPos pos, RandomSource aleatorio) {
        RedeVapor.Leitura rede = BlocoVapor.ler(nivel, pos);
        var dados = dados();
        if (dados.isPresent()) {
            int novo = ponteiro(rede == null ? 0 : rede.pressao(), dados.get().escala());
            if (novo != estado.getValue(PONTEIRO)) {
                nivel.setBlock(pos, estado.setValue(PONTEIRO, novo), Block.UPDATE_CLIENTS);
            }
        }
        agendar(nivel, pos);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState estado, Level nivel, BlockPos pos, Player jogador, BlockHitResult alvo) {
        if (!nivel.isClientSide()) {
            jogador.displayClientMessage(leitura(nivel, pos, jogador), true);
        }
        return InteractionResult.sidedSuccess(nivel.isClientSide());
    }
}
