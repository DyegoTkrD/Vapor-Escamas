package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.vapor.GerenciadorRedes;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Bloco que faz parte de uma rede de vapor. Vizinho de outro bloco de vapor, liga. */
public interface BlocoVapor {
    /** Nome da máquina em {@code data/vaporescama/maquina/<nome>.json}. */
    String maquina();

    static void aoColocar(BlockState estado, Level nivel, BlockPos pos, BlockState antigo) {
        if (nivel instanceof ServerLevel servidor && !antigo.is(estado.getBlock()) && estado.getBlock() instanceof BlocoVapor b) {
            GerenciadorRedes.de(servidor).colocar(pos, b.maquina());
        }
    }

    static void aoRemover(BlockState estado, Level nivel, BlockPos pos, BlockState novo) {
        if (nivel instanceof ServerLevel servidor && !novo.is(estado.getBlock())) {
            GerenciadorRedes.de(servidor).remover(pos);
        }
    }

    /** A rede só para ler (manômetro, tela): não marca nada para salvar. */
    static RedeVapor ler(Level nivel, BlockPos pos) {
        return nivel instanceof ServerLevel servidor ? GerenciadorRedes.de(servidor).rede(pos) : null;
    }

    /** A rede para mexer no vapor. Marca as redes para salvar: o vapor muda fora da vista do SavedData. */
    static RedeVapor mexer(Level nivel, BlockPos pos) {
        if (!(nivel instanceof ServerLevel servidor)) {
            return null;
        }
        GerenciadorRedes redes = GerenciadorRedes.de(servidor);
        redes.setDirty();
        return redes.rede(pos);
    }
}
