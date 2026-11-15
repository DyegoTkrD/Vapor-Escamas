package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.FaixaTrabalho;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** Dentro da faixa, consome vapor, enche o buffer de FE e empurra para os vizinhos que aceitam FE. Não recebe FE. */
public class ConversorBE extends BlockEntity {
    private static final int BUFFER = 10_000;
    /** Para fora não recebe FE (maxReceive 0); a geração interna enche direto. */
    private final Buffer energia = new Buffer();

    private static final class Buffer extends EnergyStorage {
        Buffer() {
            super(BUFFER, 0, BUFFER);
        }

        int gerar(int fe) {
            int entra = Math.min(fe, capacity - energy);
            energy += entra;
            return entra;
        }
    }

    public ConversorBE(BlockPos pos, BlockState estado) {
        super(Maquinas.CONVERSOR_BE.get(), pos, estado);
    }

    public IEnergyStorage energia() {
        return energia;
    }

    public static void tick(Level nivel, BlockPos pos, BlockState estado, ConversorBE be) {
        var dados = DadosMaquinas.de("conversor");
        RedeVapor rede = BlocoVapor.rede(nivel, pos);
        if (dados.isEmpty() || rede == null) {
            return;
        }
        var d = dados.get();
        FaixaTrabalho.Estado situacao = d.faixa().orElseThrow().estado(rede.pressao());
        if (situacao == FaixaTrabalho.Estado.ESTOURO) {
            nivel.destroyBlock(pos, true);
            return;
        }
        boolean gerando = false;
        int espaco = be.energia.getMaxEnergyStored() - be.energia.getEnergyStored();
        if (situacao != FaixaTrabalho.Estado.PARADA && espaco > 0) {
            double vapor = rede.retirar(d.numero("consumo"));
            int fe = (int) Math.min(espaco, vapor * d.numero("fe_por_vapor"));
            if (fe > 0) {
                be.energia.gerar(fe);
                gerando = true;
            }
        }
        int porTick = (int) d.numero("fe_por_tick");
        for (Direction dir : Direction.values()) {
            IEnergyStorage alvo = nivel.getCapability(Capabilities.EnergyStorage.BLOCK, pos.relative(dir), dir.getOpposite());
            if (alvo != null && alvo.canReceive()) {
                int enviado = alvo.receiveEnergy(Math.min(porTick, be.energia.getEnergyStored()), false);
                be.energia.extractEnergy(enviado, false);
            }
        }
        be.setChanged();
        EstadoMaquina novo = situacao == FaixaTrabalho.Estado.VAZANDO ? EstadoMaquina.PERIGO
                : (gerando ? EstadoMaquina.FUNCIONANDO : EstadoMaquina.PARADA);
        if (novo != estado.getValue(EstadoMaquina.PROPRIEDADE)) {
            nivel.setBlock(pos, estado.setValue(EstadoMaquina.PROPRIEDADE, novo), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.saveAdditional(tag, registros);
        tag.put("energia", energia.serializeNBT(registros));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.loadAdditional(tag, registros);
        energia.deserializeNBT(registros, tag.get("energia"));
    }
}
