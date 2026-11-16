package io.github.dyegotkrd.vaporescama.montagem;

import io.github.dyegotkrd.vaporescama.equipamento.ArmaMontadaTipo;
import io.github.dyegotkrd.vaporescama.equipamento.Componentes;
import io.github.dyegotkrd.vaporescama.equipamento.ParteArma;
import io.github.dyegotkrd.vaporescama.maquina.BlocoMaquina;
import io.github.dyegotkrd.vaporescama.maquina.BlocoVapor;
import io.github.dyegotkrd.vaporescama.maquina.MaquinaBE;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.MenuMaquina;
import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.FaixaTrabalho;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;

/**
 * Montadora a vapor (PLAN-0009): cinco compartimentos de parte, de cima para baixo, e uma saída. Os itens postos de
 * cima, sem buraco, cada um com entrada no data map {@code parte_arma}, escolhem o tipo de arma ({@link ArmaMontadaTipo})
 * pelo golpe da cabeça e pela sequência de partes. Com vapor na faixa e a saída vazia, monta em {@code duracao} ticks
 * divididos pelo fator da pressão; gasta uma unidade de cada parte e põe a arma na saída com o componente {@code partes}.
 */
public class MontadoraBE extends MaquinaBE<DadosMaquinas.Montadora> implements BlocoMaquina.ComItens {
    public static final int PARTES = 5;
    public static final int SAIDA = PARTES;
    public static final BiPredicate<Level, ItemStack> PARTE_ACEITA = (nivel, item) -> ParteArma.de(item).isPresent();

    private final ItemStackHandler interno = new ItemStackHandler(PARTES + 1) {
        @Override
        public boolean isItemValid(int slot, ItemStack item) {
            return slot == SAIDA || PARTE_ACEITA.test(level, item);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    /** O que funis veem: entra só nos compartimentos de parte, sai só da saída. */
    private final IItemHandler externo = new IItemHandler() {
        public int getSlots() { return interno.getSlots(); }
        public ItemStack getStackInSlot(int slot) { return interno.getStackInSlot(slot); }
        public ItemStack insertItem(int slot, ItemStack item, boolean simular) {
            return slot < SAIDA ? interno.insertItem(slot, item, simular) : item;
        }
        public ItemStack extractItem(int slot, int qtd, boolean simular) {
            return slot == SAIDA ? interno.extractItem(slot, qtd, simular) : ItemStack.EMPTY;
        }
        public int getSlotLimit(int slot) { return interno.getSlotLimit(slot); }
        public boolean isItemValid(int slot, ItemStack item) { return slot < SAIDA && interno.isItemValid(slot, item); }
    };
    private double progresso;
    /** A arma a que o progresso pertence; outra montagem zera. Nula depois de carregar: adota a primeira que vir. */
    private ItemStack doProgresso = ItemStack.EMPTY;

    public MontadoraBE(BlockPos pos, BlockState estado) {
        super(Maquinas.MONTADORA_BE.get(), pos, estado, DadosMaquinas.Montadora.class);
    }

    /** A arma que as partes postas montam agora (com o componente), ou vazio. */
    public Optional<ItemStack> montagem() {
        int n = 0;
        while (n < PARTES && !interno.getStackInSlot(n).isEmpty()) {
            n++;
        }
        for (int i = n; i < PARTES; i++) {
            if (!interno.getStackInSlot(i).isEmpty()) {
                return Optional.empty(); // buraco na coluna
            }
        }
        List<ParteArma.Tipo> sequencia = new ArrayList<>();
        List<Holder<Item>> partes = new ArrayList<>();
        ArmaMontadaTipo.Golpe golpe = null;
        for (int i = 0; i < n; i++) {
            ItemStack pilha = interno.getStackInSlot(i);
            Optional<ParteArma> p = ParteArma.de(pilha);
            if (p.isEmpty()) {
                return Optional.empty();
            }
            sequencia.add(p.get().parte());
            partes.add(pilha.getItemHolder());
            if (p.get().golpe().isPresent()) {
                golpe = p.get().golpe().get();
            }
        }
        if (golpe == null) {
            return Optional.empty();
        }
        return ArmaMontadaTipo.para(golpe, sequencia).map(arma -> {
            ItemStack r = new ItemStack(arma);
            r.set(Componentes.PARTES.get(), List.copyOf(partes));
            return r;
        });
    }

    public double progresso() {
        return progresso;
    }

    @Override
    protected boolean trabalhar(Level nivel, BlockPos pos, DadosMaquinas.Montadora d, FaixaTrabalho.Estado situacao) {
        Optional<ItemStack> montagem = montagem();
        ItemStack atual = montagem.orElse(ItemStack.EMPTY);
        if (doProgresso == null) {
            doProgresso = atual;
        } else if (!ItemStack.isSameItemSameComponents(atual, doProgresso)) {
            doProgresso = atual;
            if (progresso > 0) {
                progresso = 0;
                alterou();
            }
        }
        if (montagem.isEmpty() || situacao == FaixaTrabalho.Estado.PARADA || !interno.getStackInSlot(SAIDA).isEmpty()) {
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
            for (int i = 0; i < PARTES; i++) {
                interno.extractItem(i, 1, false);
            }
            interno.setStackInSlot(SAIDA, montagem.get());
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
    public MenuMaquina.Tipo tipoTela() {
        return MenuMaquina.Tipo.MONTADORA;
    }

    @Override
    protected int numeroProprio(int i) {
        return switch (i) {
            case MenuMaquina.PROGRESSO -> (int) progresso;
            case MenuMaquina.DURACAO -> doProgresso == null || doProgresso.isEmpty() ? 0 : dados().map(DadosMaquinas.Montadora::duracao).orElse(0);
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
