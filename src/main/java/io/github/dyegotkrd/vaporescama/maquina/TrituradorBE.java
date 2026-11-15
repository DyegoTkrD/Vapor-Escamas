package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.FaixaTrabalho;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.Optional;

/**
 * Consome vapor dentro da faixa e tritura. Acima da faixa, tritura e vaza o dobro; no estouro, quebra e solta o que tinha.
 */
public class TrituradorBE extends MaquinaBE<DadosMaquinas.Triturador> implements BlocoMaquina.ComItens {
    public static final int ENTRADA = 0;
    public static final int SAIDA = 1;

    private final ItemStackHandler interno = new ItemStackHandler(2) {
        @Override
        public boolean isItemValid(int slot, ItemStack item) {
            return MenuMaquina.Tipo.TRITURADOR.slots[slot].aceita().test(level, item);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    /** O que funis e o jogador veem: só entram na entrada, só saem da saída. */
    private final IItemHandler externo = new IItemHandler() {
        public int getSlots() { return 2; }
        public ItemStack getStackInSlot(int slot) { return interno.getStackInSlot(slot); }
        public ItemStack insertItem(int slot, ItemStack item, boolean simular) {
            return slot == ENTRADA ? interno.insertItem(slot, item, simular) : item;
        }
        public ItemStack extractItem(int slot, int qtd, boolean simular) {
            return slot == SAIDA ? interno.extractItem(slot, qtd, simular) : ItemStack.EMPTY;
        }
        public int getSlotLimit(int slot) { return interno.getSlotLimit(slot); }
        public boolean isItemValid(int slot, ItemStack item) { return slot == ENTRADA && interno.isItemValid(slot, item); }
    };
    private int progresso;

    public TrituradorBE(BlockPos pos, BlockState estado) {
        super(Maquinas.TRITURADOR_BE.get(), pos, estado, DadosMaquinas.Triturador.class);
    }

    @Override
    public IItemHandler itens() {
        return externo;
    }

    @Override
    public MenuMaquina.Tipo tipoTela() {
        return MenuMaquina.Tipo.TRITURADOR;
    }

    /** Na tela o jogador pode tirar a entrada de volta; a saída não aceita item (MenuMaquina). */
    @Override
    public IItemHandler itensDaTela() {
        return interno;
    }

    @Override
    protected int numeroProprio(int i) {
        return switch (i) {
            case MenuMaquina.PROGRESSO -> progresso;
            case MenuMaquina.DURACAO -> dados().map(DadosMaquinas.Triturador::duracao).orElse(0);
            default -> 0;
        };
    }

    public static boolean temReceita(Level nivel, ItemStack item) {
        return nivel != null && !item.isEmpty() && nivel.getRecipeManager()
                .getRecipeFor(Maquinas.TIPO_TRITURADOR.get(), new SingleRecipeInput(item), nivel).isPresent();
    }

    public int progresso() {
        return progresso;
    }

    @Override
    protected boolean trabalhar(Level nivel, BlockPos pos, DadosMaquinas.Triturador d, FaixaTrabalho.Estado situacao) {
        ItemStack entrada = interno.getStackInSlot(ENTRADA);
        Optional<RecipeHolder<ReceitaTriturador>> receita = entrada.isEmpty() ? Optional.empty()
                : nivel.getRecipeManager().getRecipeFor(Maquinas.TIPO_TRITURADOR.get(), new SingleRecipeInput(entrada), nivel);
        boolean trabalhando = false;
        if (receita.isPresent() && situacao != FaixaTrabalho.Estado.PARADA) {
            ReceitaTriturador r = receita.get().value();
            ItemStack resultado = r.resultado().copy();
            if (interno.insertItem(SAIDA, resultado, true).isEmpty()) {
                double consumo = d.consumo() * (situacao == FaixaTrabalho.Estado.VAZANDO ? d.fatorVazamento() : 1);
                if (BlocoVapor.mexer(nivel, pos).retirar(consumo) >= consumo) {
                    trabalhando = true;
                    if (++progresso >= d.duracao()) {
                        progresso = 0;
                        interno.extractItem(ENTRADA, 1, false);
                        if (nivel.random.nextFloat() < r.chanceExtra()) {
                            resultado.grow(1);
                        }
                        ItemStack sobra = interno.insertItem(SAIDA, resultado, false);
                        if (!sobra.isEmpty()) {
                            net.minecraft.world.Containers.dropItemStack(nivel, pos.getX(), pos.getY() + 1, pos.getZ(), sobra);
                        }
                    }
                }
            }
        }
        if (!trabalhando && progresso > 0 && receita.isEmpty()) {
            progresso = 0;
            alterou();
        }
        return trabalhando;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.saveAdditional(tag, registros);
        tag.put("itens", interno.serializeNBT(registros));
        tag.putInt("progresso", progresso);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.loadAdditional(tag, registros);
        interno.deserializeNBT(registros, tag.getCompound("itens"));
        progresso = tag.getInt("progresso");
    }
}
