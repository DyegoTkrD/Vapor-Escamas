package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.FaixaTrabalho;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Dentro da faixa, consome vapor, enche o buffer de FE e empurra para os vizinhos que aceitam FE. Não recebe FE. */
public class ConversorBE extends MaquinaBE<DadosMaquinas.Conversor> {
    /** Para fora não recebe FE (maxReceive 0); a geração interna enche direto. Capacidade do JSON (buffer_fe). */
    private final Buffer energia = new Buffer();

    private final class Buffer extends EnergyStorage {
        Buffer() {
            super(Integer.MAX_VALUE, 0, Integer.MAX_VALUE);
        }

        /** Para outros mods: a capacidade e a vazão do JSON, não o limite interno. */
        @Override
        public int getMaxEnergyStored() {
            return dados().map(DadosMaquinas.Conversor::bufferFe).orElse(0);
        }

        @Override
        public int extractEnergy(int maximo, boolean simular) {
            int vazao = dados().map(DadosMaquinas.Conversor::fePorTick).orElse(0);
            int extraido = super.extractEnergy(Math.min(maximo, vazao), simular);
            if (!simular && extraido > 0) {
                alterou();
            }
            return extraido;
        }

        int gerar(int fe, int capacidade) {
            int entra = Math.max(0, Math.min(fe, capacidade - energy));
            energy += entra;
            return entra;
        }
    }

    public ConversorBE(BlockPos pos, BlockState estado) {
        super(Maquinas.CONVERSOR_BE.get(), pos, estado, DadosMaquinas.Conversor.class);
    }

    @Override
    public MenuMaquina.Tipo tipoTela() {
        return MenuMaquina.Tipo.CONVERSOR;
    }

    /** O conversor não tem compartimento: a tela recebe sempre o mesmo manipulador vazio. */
    private static final ItemStackHandler SEM_ITENS = new ItemStackHandler(0);

    @Override
    public IItemHandler itensDaTela() {
        return SEM_ITENS;
    }

    @Override
    protected int numeroProprio(int i) {
        return switch (i) {
            case MenuMaquina.FE -> energia.getEnergyStored();
            case MenuMaquina.FE_MAX -> dados().map(DadosMaquinas.Conversor::bufferFe).orElse(0);
            default -> 0;
        };
    }

    public IEnergyStorage energia() {
        return energia;
    }

    @Override
    protected boolean trabalhar(Level nivel, BlockPos pos, DadosMaquinas.Conversor d, FaixaTrabalho.Estado situacao) {
        boolean gerando = false;
        int capacidade = d.bufferFe();
        int espaco = capacidade - energia.getEnergyStored();
        if (situacao != FaixaTrabalho.Estado.PARADA && espaco > 0) {
            double consumo = d.consumo();
            double saiu = BlocoVapor.mexer(nivel, pos).retirar(consumo * (situacao == FaixaTrabalho.Estado.VAZANDO ? d.fatorVazamento() : 1));
            // Acima da faixa o excesso vaza: vira FE só o consumo normal (GDD: vazar é desperdício, não bônus).
            int fe = (int) Math.min(espaco, Math.min(saiu, consumo) * d.fePorVapor());
            if (fe > 0) {
                energia.gerar(fe, capacidade);
                gerando = true;
            }
        }
        for (Direction dir : Direction.values()) {
            IEnergyStorage alvo = nivel.getCapability(Capabilities.EnergyStorage.BLOCK, pos.relative(dir), dir.getOpposite());
            if (alvo != null && alvo.canReceive()) {
                int enviado = alvo.receiveEnergy(Math.min(d.fePorTick(), energia.getEnergyStored()), false);
                energia.extractEnergy(enviado, false); // marca para salvar se tirou algo
            }
        }
        return gerando;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.saveAdditional(tag, registros);
        tag.put("energia", energia.serializeNBT(registros));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.loadAdditional(tag, registros);
        if (tag.contains("energia")) { // bloco-entidade de antes do conversor guardar FE, ou tag montada à mão
            energia.deserializeNBT(registros, tag.get("energia"));
        }
    }
}
