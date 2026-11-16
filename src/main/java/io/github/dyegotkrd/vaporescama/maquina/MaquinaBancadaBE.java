package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.FaixaTrabalho;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;

/**
 * Base das estações de equipamento (PLAN-0009; Arquitetura, invariante 8), extraída da montadora no segundo uso, a
 * bancada de ajuste: várias entradas e uma saída, o resultado calculado das entradas (não de receita), progresso
 * acelerado pela pressão ({@link FaixaTrabalho#fatorPressao}), consumo de vapor na faixa, funil (entra só nas
 * entradas, sai só da saída) e gravação. Começa só com a saída vazia; ao terminar, cada entrada perde uma unidade.
 */
public abstract class MaquinaBancadaBE<D extends DadosMaquinas.Estacao> extends MaquinaBE<D> implements BlocoMaquina.ComItens {
    private final int entradas;
    protected final ItemStackHandler interno;
    private final IItemHandler externo;
    private double progresso;
    /** O resultado a que o progresso pertence; outro zera. Nulo depois de carregar: adota o primeiro que vir. */
    private ItemStack doProgresso = ItemStack.EMPTY;

    /** {@code aceitas}: o que cada entrada guarda, na ordem (as mesmas constantes que a tela usa). */
    protected MaquinaBancadaBE(BlockEntityType<?> tipo, BlockPos pos, BlockState estado, Class<D> tipoDados,
                               List<BiPredicate<Level, ItemStack>> aceitas) {
        super(tipo, pos, estado, tipoDados);
        this.entradas = aceitas.size();
        this.interno = new ItemStackHandler(entradas + 1) {
            @Override
            public boolean isItemValid(int slot, ItemStack item) {
                return slot == entradas || aceitas.get(slot).test(level, item);
            }

            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
            }
        };
        this.externo = new IItemHandler() {
            public int getSlots() { return interno.getSlots(); }
            public ItemStack getStackInSlot(int slot) { return interno.getStackInSlot(slot); }
            public ItemStack insertItem(int slot, ItemStack item, boolean simular) {
                return slot < entradas ? interno.insertItem(slot, item, simular) : item;
            }
            public ItemStack extractItem(int slot, int qtd, boolean simular) {
                return slot == entradas ? interno.extractItem(slot, qtd, simular) : ItemStack.EMPTY;
            }
            public int getSlotLimit(int slot) { return interno.getSlotLimit(slot); }
            public boolean isItemValid(int slot, ItemStack item) { return slot < entradas && interno.isItemValid(slot, item); }
        };
    }

    /** O que as entradas fazem agora, ou vazio (não começa). */
    public abstract Optional<ItemStack> resultado();

    public int saida() {
        return entradas;
    }

    public double progresso() {
        return progresso;
    }

    @Override
    protected boolean trabalhar(Level nivel, BlockPos pos, D d, FaixaTrabalho.Estado situacao) {
        Optional<ItemStack> resultado = resultado();
        ItemStack atual = resultado.orElse(ItemStack.EMPTY);
        if (doProgresso == null) {
            doProgresso = atual;
        } else if (!ItemStack.isSameItemSameComponents(atual, doProgresso)) {
            doProgresso = atual;
            if (progresso > 0) {
                progresso = 0;
                alterou();
            }
        }
        if (resultado.isEmpty() || situacao == FaixaTrabalho.Estado.PARADA || !interno.getStackInSlot(entradas).isEmpty()) {
            return false;
        }
        RedeVapor rede = BlocoVapor.mexer(nivel, pos);
        double pressao = rede.pressao();
        double consumo = d.consumo() * (situacao == FaixaTrabalho.Estado.VAZANDO ? d.fatorVazamento() : 1);
        if (rede.retirar(consumo) < consumo) {
            return false;
        }
        progresso += d.faixa().fatorPressao(pressao, d.fatorMaximo());
        if (progresso >= d.duracao()) {
            progresso = 0;
            for (int i = 0; i < entradas; i++) {
                interno.extractItem(i, 1, false);
            }
            interno.setStackInSlot(entradas, resultado.get());
        }
        return true;
    }

    @Override
    public IItemHandler itens() {
        return externo;
    }

    @Override
    public IItemHandler itensDaTela() {
        return interno;
    }

    @Override
    protected int numeroProprio(int i) {
        return switch (i) {
            case MenuMaquina.PROGRESSO -> (int) progresso;
            case MenuMaquina.DURACAO -> doProgresso == null || doProgresso.isEmpty() ? 0 : dados().map(DadosMaquinas.Estacao::duracao).orElse(0);
            default -> 0;
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.saveAdditional(tag, registros);
        tag.put("itens", interno.serializeNBT(registros));
        tag.putDouble("progresso", progresso);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.loadAdditional(tag, registros);
        interno.deserializeNBT(registros, tag.getCompound("itens"));
        progresso = tag.getDouble("progresso");
        doProgresso = null;
    }
}
