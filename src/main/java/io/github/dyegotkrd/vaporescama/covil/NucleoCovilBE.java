package io.github.dyegotkrd.vaporescama.covil;

import io.github.dyegotkrd.vaporescama.entidade.Caldrax;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Registra o covil com centro logo acima do núcleo e faz nascer o Caldrax, quando o chunk passa a rodar (um jogador
 * chega perto). O registro do mundo é a única guarda (revisão do PLAN-0007): covil já registrado, nada a fazer; o
 * relógio dele (retorno, isca) segue sozinho. {@code visto} só poupa a consulta nos ticks seguintes; não é gravado.
 */
public class NucleoCovilBE extends BlockEntity {
    private boolean visto;

    public NucleoCovilBE(BlockPos pos, BlockState estado) {
        super(EstruturaCovil.NUCLEO_BE.get(), pos, estado);
    }

    public static void tick(Level nivel, BlockPos pos, BlockState estado, NucleoCovilBE be) {
        if (be.visto || !(nivel instanceof ServerLevel servidor)) {
            return;
        }
        be.visto = true;
        RegistroCovis registro = RegistroCovis.de(servidor);
        if (registro.de(pos.above()).isEmpty()) {
            Covis.nascer(servidor, registro, registro.registrar(pos.above(), Caldrax.ID));
        }
    }
}
