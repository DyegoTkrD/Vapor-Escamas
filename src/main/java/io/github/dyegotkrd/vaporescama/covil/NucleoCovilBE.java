package io.github.dyegotkrd.vaporescama.covil;

import io.github.dyegotkrd.vaporescama.entidade.Caldrax;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * No primeiro tick do servidor (o chunk passa a rodar quando um jogador chega perto), registra o covil com centro
 * logo acima do núcleo e faz nascer o Caldrax; depois só existe. A marca vai no NBT: recarregar não registra de novo.
 */
public class NucleoCovilBE extends BlockEntity {
    private boolean registrado;

    public NucleoCovilBE(BlockPos pos, BlockState estado) {
        super(EstruturaCovil.NUCLEO_BE.get(), pos, estado);
    }

    public static void tick(Level nivel, BlockPos pos, BlockState estado, NucleoCovilBE be) {
        if (be.registrado || !(nivel instanceof ServerLevel servidor)) {
            return;
        }
        be.registrado = true;
        be.setChanged();
        RegistroCovis registro = RegistroCovis.de(servidor);
        if (registro.de(pos.above()).isPresent()) {
            return; // já registrado (núcleo trocado de lugar e posto de volta): o covil segue o próprio relógio
        }
        Covis.nascer(servidor, registro, registro.registrar(pos.above(), Caldrax.ID));
    }

    public boolean registrado() {
        return registrado;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.saveAdditional(tag, registros);
        tag.putBoolean("registrado", registrado);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.loadAdditional(tag, registros);
        registrado = tag.getBoolean("registrado");
    }
}
