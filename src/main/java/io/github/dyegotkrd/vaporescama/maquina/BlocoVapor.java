package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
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
            // Sem dados carregados o volume é 0: a rede fica inerte e o erro já está no log (DadosMaquinas).
            double volume = DadosMaquinas.de(b.maquina()).map(DadosMaquinas.Maquina::volume).orElse(0.0);
            GerenciadorRedes.de(servidor).colocar(pos, volume);
        }
    }

    static void aoRemover(BlockState estado, Level nivel, BlockPos pos, BlockState novo) {
        if (nivel instanceof ServerLevel servidor && !novo.is(estado.getBlock())) {
            GerenciadorRedes.de(servidor).remover(pos);
        }
    }

    /** A rede para ler ou mexer. Marca as redes para salvar: o vapor muda a cada tick, fora da vista do SavedData. */
    static RedeVapor rede(Level nivel, BlockPos pos) {
        if (!(nivel instanceof ServerLevel servidor)) {
            return null;
        }
        GerenciadorRedes redes = GerenciadorRedes.de(servidor);
        redes.setDirty();
        return redes.rede(pos);
    }
}
