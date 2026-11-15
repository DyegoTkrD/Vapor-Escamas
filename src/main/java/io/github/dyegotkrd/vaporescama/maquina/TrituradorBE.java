package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.FaixaTrabalho;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Consome vapor dentro da faixa e tritura. Acima da faixa, tritura e vaza o dobro; no estouro, quebra e solta o que tinha.
 */
public class TrituradorBE extends BlockEntity implements BlocoMaquina.ComItens, MenuMaquina.ComTela {
    public static final int ENTRADA = 0;
    public static final int SAIDA = 1;

    private final ItemStackHandler interno = new ItemStackHandler(2) {
        @Override
        public boolean isItemValid(int slot, ItemStack item) {
            return slot != ENTRADA || temReceita(level, item);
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
        super(Maquinas.TRITURADOR_BE.get(), pos, estado);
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
    public int numero(int i) {
        return switch (i) {
            case MenuMaquina.PROGRESSO -> progresso;
            case MenuMaquina.DURACAO -> DadosMaquinas.de("triturador", DadosMaquinas.Triturador.class).map(DadosMaquinas.Triturador::duracao).orElse(0);
            default -> MenuMaquina.comum(level, worldPosition, "triturador", i);
        };
    }

    public static boolean temReceita(Level nivel, ItemStack item) {
        return nivel != null && !item.isEmpty() && nivel.getRecipeManager()
                .getRecipeFor(Maquinas.TIPO_TRITURADOR.get(), new SingleRecipeInput(item), nivel).isPresent();
    }

    public int progresso() {
        return progresso;
    }

    public static void tick(Level nivel, BlockPos pos, BlockState estado, TrituradorBE be) {
        var dados = DadosMaquinas.de("triturador", DadosMaquinas.Triturador.class);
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
        ItemStack entrada = be.interno.getStackInSlot(ENTRADA);
        var receita = entrada.isEmpty() ? java.util.Optional.<net.minecraft.world.item.crafting.RecipeHolder<ReceitaTriturador>>empty()
                : nivel.getRecipeManager().getRecipeFor(Maquinas.TIPO_TRITURADOR.get(), new SingleRecipeInput(entrada), nivel);
        boolean trabalhando = false;
        if (receita.isPresent() && situacao != FaixaTrabalho.Estado.PARADA) {
            ReceitaTriturador r = receita.get().value();
            ItemStack resultado = r.resultado().copy();
            if (be.interno.insertItem(SAIDA, resultado, true).isEmpty()) {
                double consumo = d.consumo() * (situacao == FaixaTrabalho.Estado.VAZANDO ? d.fatorVazamento() : 1);
                if (BlocoVapor.mexer(nivel, pos).retirar(consumo) >= consumo) {
                    trabalhando = true;
                    if (++be.progresso >= d.duracao()) {
                        be.progresso = 0;
                        be.interno.extractItem(ENTRADA, 1, false);
                        if (nivel.random.nextFloat() < r.chanceExtra()) {
                            resultado.grow(1);
                        }
                        ItemStack sobra = be.interno.insertItem(SAIDA, resultado, false);
                        if (!sobra.isEmpty()) {
                            net.minecraft.world.Containers.dropItemStack(nivel, pos.getX(), pos.getY() + 1, pos.getZ(), sobra);
                        }
                    }
                }
            }
        }
        if (!trabalhando && be.progresso > 0 && receita.isEmpty()) {
            be.progresso = 0;
        }
        EstadoMaquina novo = situacao == FaixaTrabalho.Estado.VAZANDO ? EstadoMaquina.PERIGO
                : (trabalhando ? EstadoMaquina.FUNCIONANDO : EstadoMaquina.PARADA);
        if (novo != estado.getValue(EstadoMaquina.PROPRIEDADE)) {
            nivel.setBlock(pos, estado.setValue(EstadoMaquina.PROPRIEDADE, novo), Block.UPDATE_CLIENTS);
        }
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
