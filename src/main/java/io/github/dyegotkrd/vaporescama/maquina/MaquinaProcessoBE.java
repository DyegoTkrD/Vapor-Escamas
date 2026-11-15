package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.FaixaTrabalho;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.Optional;
import java.util.function.BiPredicate;

/**
 * Base das máquinas de processo (entrada → receita → saída), extraída do triturador no segundo uso, a fornalha
 * (PLAN-0006; Arquitetura, invariante 8): os dois compartimentos, o funil (entra só na entrada, sai só da saída),
 * o progresso, "não cabe na saída, não começa", o consumo de vapor na faixa e a gravação. A subclasse diz qual é a
 * receita de um item.
 */
public abstract class MaquinaProcessoBE<D extends DadosMaquinas.Processo> extends MaquinaBE<D> implements BlocoMaquina.ComItens {
    public static final int ENTRADA = 0;
    public static final int SAIDA = 1;
    /** A saída guarda o que o processo puser; o jogador não põe nada nela (a tela barra pelo {@code saida}). */
    public static final BiPredicate<Level, ItemStack> SAIDA_ACEITA = (nivel, item) -> true;

    /** O que um item da entrada vira: a receita de onde veio, resultado, ticks de trabalho, chance de um a mais e experiência. */
    public record Receita(ResourceLocation id, ItemStack resultado, int duracao, float chanceExtra, float experiencia) {}

    private final BiPredicate<Level, ItemStack> entradaAceita;
    protected final ItemStackHandler interno = new ItemStackHandler(2) {
        @Override
        public boolean isItemValid(int slot, ItemStack item) {
            return (slot == ENTRADA ? entradaAceita : SAIDA_ACEITA).test(level, item);
        }

        @Override
        protected void onContentsChanged(int slot) {
            if (slot == ENTRADA) {
                entradaMudou();
            }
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
    /** O item a que o progresso pertence (um só, sem contar a pilha): outro item na entrada zera o progresso. */
    private ItemStack itemDoProgresso = ItemStack.EMPTY;
    /** Receita do item da entrada, resolvida uma vez até a entrada, o dado ou a receita mudar; nula se não resolvida. */
    private Receita guardada;
    private D dadosDaGuardada;

    protected MaquinaProcessoBE(BlockEntityType<?> tipo, BlockPos pos, BlockState estado, Class<D> tipoDados,
                                BiPredicate<Level, ItemStack> entradaAceita) {
        super(tipo, pos, estado, tipoDados);
        this.entradaAceita = entradaAceita;
    }

    /** Receita do item da entrada, ou vazio se ele não tem. */
    protected abstract Optional<Receita> receita(Level nivel, ItemStack entrada, D dados);

    /** Ao terminar um item, depois de pôr o resultado na saída (a fornalha solta a experiência). */
    protected void aoTerminar(Level nivel, BlockPos pos, Receita receita) {}

    @Override
    public IItemHandler itens() {
        return externo;
    }

    /** Na tela o jogador pode tirar a entrada de volta; a saída não aceita item (MenuMaquina). */
    @Override
    public IItemHandler itensDaTela() {
        return interno;
    }

    /** Outro item na entrada (troca, ou a pilha acabou): o progresso era do item anterior. O mesmo item a mais não zera. */
    private void entradaMudou() {
        ItemStack atual = interno.getStackInSlot(ENTRADA);
        if (!ItemStack.isSameItemSameComponents(atual, itemDoProgresso)) {
            itemDoProgresso = atual.copyWithCount(1);
            progresso = 0;
            guardada = null;
        }
    }

    /**
     * Receita do item da entrada, buscada uma vez e guardada. Busca de novo quando o item muda, quando o dado da
     * máquina muda (a duração depende dele) ou quando a receita guardada deixa de existir (/reload das receitas).
     */
    private Optional<Receita> receitaAtual(Level nivel, D d) {
        ItemStack entrada = interno.getStackInSlot(ENTRADA);
        if (entrada.isEmpty()) {
            return Optional.empty();
        }
        if (guardada == null || dadosDaGuardada != d || nivel.getRecipeManager().byKey(guardada.id()).isEmpty()) {
            guardada = receita(nivel, entrada, d).orElse(null);
            dadosDaGuardada = d;
        }
        return Optional.ofNullable(guardada);
    }

    public boolean aceitaNaEntrada(ItemStack item) {
        return entradaAceita.test(level, item);
    }

    public int progresso() {
        return progresso;
    }

    @Override
    protected int numeroProprio(int i) {
        return switch (i) {
            case MenuMaquina.PROGRESSO -> progresso;
            case MenuMaquina.DURACAO -> guardada == null || interno.getStackInSlot(ENTRADA).isEmpty() ? 0 : guardada.duracao();
            default -> 0;
        };
    }

    @Override
    protected boolean trabalhar(Level nivel, BlockPos pos, D d, FaixaTrabalho.Estado situacao) {
        Optional<Receita> receita = receitaAtual(nivel, d);
        boolean trabalhando = false;
        if (receita.isPresent() && situacao != FaixaTrabalho.Estado.PARADA) {
            Receita r = receita.get();
            ItemStack resultado = r.resultado().copy();
            if (interno.insertItem(SAIDA, resultado, true).isEmpty()) {
                double consumo = d.consumo() * (situacao == FaixaTrabalho.Estado.VAZANDO ? d.fatorVazamento() : 1);
                if (BlocoVapor.mexer(nivel, pos).retirar(consumo) >= consumo) {
                    trabalhando = true;
                    if (++progresso >= r.duracao()) {
                        progresso = 0;
                        interno.extractItem(ENTRADA, 1, false);
                        if (nivel.random.nextFloat() < r.chanceExtra()) {
                            resultado.grow(1);
                        }
                        ItemStack sobra = interno.insertItem(SAIDA, resultado, false);
                        if (!sobra.isEmpty()) {
                            net.minecraft.world.Containers.dropItemStack(nivel, pos.getX(), pos.getY() + 1, pos.getZ(), sobra);
                        }
                        aoTerminar(nivel, pos, r);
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
        itemDoProgresso = interno.getStackInSlot(ENTRADA).copyWithCount(1);
        guardada = null;
        progresso = tag.getInt("progresso");
    }
}
