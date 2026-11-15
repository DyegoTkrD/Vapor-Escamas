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
public class ConversorBE extends BlockEntity implements MenuMaquina.ComTela {
    /** Para fora não recebe FE (maxReceive 0); a geração interna enche direto. Capacidade do JSON (buffer_fe). */
    private final Buffer energia = new Buffer();

    private static final class Buffer extends EnergyStorage {
        Buffer() {
            super(Integer.MAX_VALUE, 0, Integer.MAX_VALUE);
        }

        /** Para outros mods: a capacidade e a vazão do JSON, não o limite interno. */
        @Override
        public int getMaxEnergyStored() {
            return DadosMaquinas.de("conversor", DadosMaquinas.Conversor.class).map(DadosMaquinas.Conversor::bufferFe).orElse(0);
        }

        @Override
        public int extractEnergy(int maximo, boolean simular) {
            int vazao = DadosMaquinas.de("conversor", DadosMaquinas.Conversor.class).map(DadosMaquinas.Conversor::fePorTick).orElse(0);
            return super.extractEnergy(Math.min(maximo, vazao), simular);
        }

        int gerar(int fe, int capacidade) {
            int entra = Math.max(0, Math.min(fe, capacidade - energy));
            energy += entra;
            return entra;
        }
    }

    public ConversorBE(BlockPos pos, BlockState estado) {
        super(Maquinas.CONVERSOR_BE.get(), pos, estado);
    }

    @Override
    public MenuMaquina.Tipo tipoTela() {
        return MenuMaquina.Tipo.CONVERSOR;
    }

    @Override
    public net.neoforged.neoforge.items.IItemHandler itensDaTela() {
        return new net.neoforged.neoforge.items.ItemStackHandler(0);
    }

    @Override
    public int numero(int i) {
        return switch (i) {
            case MenuMaquina.FE -> Math.min(Short.MAX_VALUE, energia.getEnergyStored());
            case MenuMaquina.FE_MAX -> DadosMaquinas.de("conversor", DadosMaquinas.Conversor.class).map(d -> Math.min(Short.MAX_VALUE, d.bufferFe())).orElse(0);
            default -> MenuMaquina.comum(level, worldPosition, "conversor", i);
        };
    }

    public IEnergyStorage energia() {
        return energia;
    }

    public static void tick(Level nivel, BlockPos pos, BlockState estado, ConversorBE be) {
        var dados = DadosMaquinas.de("conversor", DadosMaquinas.Conversor.class);
        RedeVapor rede = BlocoVapor.ler(nivel, pos);
        if (dados.isEmpty() || rede == null) {
            return;
        }
        var d = dados.get();
        FaixaTrabalho.Estado situacao = d.faixa().estado(rede.pressao());
        if (situacao == FaixaTrabalho.Estado.ESTOURO) {
            nivel.destroyBlock(pos, true);
            return;
        }
        boolean gerando = false;
        int capacidade = d.bufferFe();
        int espaco = capacidade - be.energia.getEnergyStored();
        if (situacao != FaixaTrabalho.Estado.PARADA && espaco > 0) {
            double consumo = d.consumo();
            double saiu = BlocoVapor.mexer(nivel, pos).retirar(consumo * (situacao == FaixaTrabalho.Estado.VAZANDO ? d.fatorVazamento() : 1));
            // Acima da faixa o excesso vaza: vira FE só o consumo normal (GDD: vazar é desperdício, não bônus).
            int fe = (int) Math.min(espaco, Math.min(saiu, consumo) * d.fePorVapor());
            if (fe > 0) {
                be.energia.gerar(fe, capacidade);
                gerando = true;
            }
        }
        int porTick = d.fePorTick();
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
