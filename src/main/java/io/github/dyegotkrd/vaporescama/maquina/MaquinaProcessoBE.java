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
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.wrapper.RangedWrapper;

import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;

/**
 * Base das máquinas de processo (entrada → receita → saída), extraída do triturador no segundo uso, a fornalha
 * (PLAN-0006; Arquitetura, invariante 8): a entrada e as saídas (uma, ou três na bancada do PLAN-0007), o funil
 * (entra só na entrada, sai só das saídas), o progresso, "não cabe nas saídas, não começa", o consumo de vapor na faixa e a gravação. A subclasse diz qual é a
 * receita de um item.
 */
public abstract class MaquinaProcessoBE<D extends DadosMaquinas.Processo> extends MaquinaBE<D> implements BlocoMaquina.ComItens {
    public static final int ENTRADA = 0;
    public static final int SAIDA = 1;
    /** A saída guarda o que o processo puser; o jogador não põe nada nela (a tela barra pelo {@code saida}). */
    public static final BiPredicate<Level, ItemStack> SAIDA_ACEITA = (nivel, item) -> true;

    /**
     * O que um item da entrada vira: a receita de onde veio, os resultados (todos precisam caber nas saídas), ticks de trabalho,
     * chance de um a mais do primeiro resultado e experiência.
     */
    public record Receita(ResourceLocation id, List<ItemStack> resultados, int duracao, float chanceExtra, float experiencia, int quantidade) {
        public Receita(ResourceLocation id, List<ItemStack> resultados, int duracao, float chanceExtra, float experiencia) {
            this(id, resultados, duracao, chanceExtra, experiencia, 1);
        }

        public Receita(ResourceLocation id, ItemStack resultado, int duracao, float chanceExtra, float experiencia) {
            this(id, List.of(resultado), duracao, chanceExtra, experiencia, 1);
        }
    }

    private final BiPredicate<Level, ItemStack> entradaAceita;
    /** Quantas saídas, a partir de {@link #SAIDA}: uma no triturador e na fornalha, três na bancada. */
    private final int saidas;
    protected final ItemStackHandler interno;
    private final IItemHandler externo;
    private int progresso;
    /** O item a que o progresso pertence (um só, sem contar a pilha): outro item na entrada zera o progresso. */
    private ItemStack itemDoProgresso = ItemStack.EMPTY;
    /** Receita do item da entrada, resolvida uma vez até a entrada, o dado ou a receita mudar; nula se não resolvida. */
    private Receita guardada;
    private D dadosDaGuardada;

    protected MaquinaProcessoBE(BlockEntityType<?> tipo, BlockPos pos, BlockState estado, Class<D> tipoDados,
                                BiPredicate<Level, ItemStack> entradaAceita) {
        this(tipo, pos, estado, tipoDados, entradaAceita, 1);
    }

    protected MaquinaProcessoBE(BlockEntityType<?> tipo, BlockPos pos, BlockState estado, Class<D> tipoDados,
                                BiPredicate<Level, ItemStack> entradaAceita, int saidas) {
        super(tipo, pos, estado, tipoDados);
        this.entradaAceita = entradaAceita;
        this.saidas = saidas;
        this.interno = new ItemStackHandler(1 + saidas) {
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
        // O que funis e o jogador veem: só entram na entrada, só saem das saídas.
        this.externo = new IItemHandler() {
            public int getSlots() { return interno.getSlots(); }
            public ItemStack getStackInSlot(int slot) { return interno.getStackInSlot(slot); }
            public ItemStack insertItem(int slot, ItemStack item, boolean simular) {
                return slot == ENTRADA ? interno.insertItem(slot, item, simular) : item;
            }
            public ItemStack extractItem(int slot, int qtd, boolean simular) {
                return slot >= SAIDA ? interno.extractItem(slot, qtd, simular) : ItemStack.EMPTY;
            }
            public int getSlotLimit(int slot) { return interno.getSlotLimit(slot); }
            public boolean isItemValid(int slot, ItemStack item) { return slot == ENTRADA && interno.isItemValid(slot, item); }
        };
    }

    /** As saídas, para pôr resultado em qualquer uma (empilha primeiro onde já há o mesmo item). */
    private IItemHandler saidas(IItemHandlerModifiable itens) {
        return new RangedWrapper(itens, SAIDA, SAIDA + saidas);
    }

    /** Todos os resultados cabem juntos nas saídas: simulado numa cópia delas. */
    private boolean cabe(List<ItemStack> resultados) {
        ItemStackHandler copia = new ItemStackHandler(interno.getSlots());
        for (int i = SAIDA; i < interno.getSlots(); i++) {
            copia.setStackInSlot(i, interno.getStackInSlot(i).copy());
        }
        IItemHandler destino = saidas(copia);
        return resultados.stream().allMatch(r -> ItemHandlerHelper.insertItemStacked(destino, r.copy(), false).isEmpty());
    }

    /** Receita do item da entrada, ou vazio se ele não tem. */
    /** Fator no vapor consumido por tick (1; o triturador do Engenheiro gasta menos, PLAN-0011). */
    protected double fatorConsumo() {
        return 1;
    }

    protected abstract Optional<Receita> receita(Level nivel, ItemStack entrada, D dados);

    /** Ao terminar um item, depois de pôr o resultado na saída (a fornalha solta a experiência). */
    protected void aoTerminar(Level nivel, BlockPos pos, Receita receita) {}

    /**
     * Além de caber na saída e ter a entrada: o que mais a receita pede para andar este tick (a lavadora, PLAN-0026: o
     * fluido da receita no tanque). Conferido a cada tick, então faltar no meio para a máquina.
     */
    protected boolean podeComecar(Receita receita) {
        return true;
    }

    /** O que escolhe a receita mudou fora da entrada (o fluido da lavadora): busca de novo e zera o progresso, que era da outra. */
    protected void esquecerReceita() {
        guardada = null;
        if (progresso > 0) {
            progresso = 0;
            alterou();
        }
    }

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
            // Receita que pede mais de um item (a isca, PLAN-0014) espera a entrada juntar a quantidade.
            if (cabe(r.resultados()) && interno.getStackInSlot(ENTRADA).getCount() >= r.quantidade() && podeComecar(r)) {
                double consumo = d.consumo() * fatorConsumo() * (situacao == FaixaTrabalho.Estado.VAZANDO ? d.fatorVazamento() : 1);
                if (BlocoVapor.mexer(nivel, pos).retirar(consumo) >= consumo) {
                    trabalhando = true;
                    if (++progresso >= r.duracao()) {
                        progresso = 0;
                        interno.extractItem(ENTRADA, r.quantidade(), false);
                        IItemHandler destino = saidas(interno);
                        for (int i = 0; i < r.resultados().size(); i++) {
                            ItemStack resultado = r.resultados().get(i).copy();
                            if (i == 0 && nivel.random.nextFloat() < r.chanceExtra()) {
                                resultado.grow(1);
                            }
                            ItemStack sobra = ItemHandlerHelper.insertItemStacked(destino, resultado, false);
                            if (!sobra.isEmpty()) {
                                net.minecraft.world.Containers.dropItemStack(nivel, pos.getX(), pos.getY() + 1, pos.getZ(), sobra);
                            }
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
