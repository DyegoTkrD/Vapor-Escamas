package io.github.dyegotkrd.vaporescama.maquina;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

/**
 * Só guarda quem pôs o manômetro (PLAN-0011): o dono com {@code manometro_exato} lê a pressão em número; os outros, a
 * faixa. Manômetro posto antes do plano não tem bloco-entidade e fica sem dono (todos veem a faixa).
 */
public class ManometroBE extends BlockEntity implements ComDono {
    private UUID dono;

    public ManometroBE(BlockPos pos, BlockState estado) {
        super(Maquinas.MANOMETRO_BE.get(), pos, estado);
    }

    @Override
    public UUID dono() {
        return dono;
    }

    @Override
    public void definirDono(ServerPlayer jogador) {
        dono = jogador.getUUID();
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.saveAdditional(tag, registros);
        if (dono != null) {
            tag.putUUID("dono", dono);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.loadAdditional(tag, registros);
        dono = tag.hasUUID("dono") ? tag.getUUID("dono") : null;
    }
}
