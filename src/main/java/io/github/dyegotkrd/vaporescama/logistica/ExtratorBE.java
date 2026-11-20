package io.github.dyegotkrd.vaporescama.logistica;

import io.github.dyegotkrd.vaporescama.maquina.BlocoVapor;
import io.github.dyegotkrd.vaporescama.maquina.MaquinaBE;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.MenuMaquina;
import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.FaixaTrabalho;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.List;

/**
 * Extrator (PLAN-0027) sobre o molde de máquina: na faixa, soma o fator da pressão ao progresso; ao chegar no
 * {@code intervalo}, tira até {@code itens_por_vez} de uma pilha do inventário da frente e entrega aos destinos da
 * {@link Rota}, na ordem dela. Simula antes, tira da origem só o que vai entrar, e devolve o que sobrar: item não some
 * nem duplica. Gasta vapor só quando entrega. Não guarda item.
 */
public class ExtratorBE extends MaquinaBE<DadosMaquinas.Extrator> {
    private static final ItemStackHandler NADA = new ItemStackHandler(0);
    private double progresso;
    /** Rota até o próximo recálculo; nula para refazer. Não grava: refazer custa uma busca. */
    private List<Rota.Destino> rota;
    private long rotaEm;

    public ExtratorBE(BlockPos pos, BlockState estado) {
        super(Maquinas.EXTRATOR_BE.get(), pos, estado, DadosMaquinas.Extrator.class);
    }

    public double progresso() {
        return progresso;
    }

    @Override
    protected boolean trabalhar(Level nivel, BlockPos pos, DadosMaquinas.Extrator d, FaixaTrabalho.Estado situacao) {
        if (situacao == FaixaTrabalho.Estado.PARADA) {
            progresso = 0;
            return false;
        }
        // A faixa do JSON, como nas estações: o pressao_extra do dono não muda a velocidade.
        double pressao = BlocoVapor.ler(nivel, pos).pressao();
        progresso += d.faixa().fatorPressao(pressao, d.fatorMaximo());
        if (progresso < d.intervalo()) {
            return true;
        }
        if (mover(nivel, pos, d)) {
            progresso -= d.intervalo();
            double consumo = d.consumo() * (situacao == FaixaTrabalho.Estado.VAZANDO ? d.fatorVazamento() : 1);
            BlocoVapor.mexer(nivel, pos).retirar(consumo);
        } else {
            progresso = d.intervalo(); // nada a levar: tenta de novo no próximo tick, sem acumular entregas
        }
        return true;
    }

    /** Uma entrega: a primeira pilha da origem que algum destino aceita. Devolve se moveu algo. */
    private boolean mover(Level nivel, BlockPos pos, DadosMaquinas.Extrator d) {
        Direction frente = getBlockState().getValue(ExtratorBlock.FRENTE);
        BlockPos posOrigem = pos.relative(frente);
        IItemHandler origem = nivel.isLoaded(posOrigem) ? nivel.getCapability(Capabilities.ItemHandler.BLOCK, posOrigem, frente.getOpposite()) : null;
        if (origem == null) {
            return false;
        }
        if (rota == null || nivel.getGameTime() - rotaEm >= d.recalculo()) {
            rota = Rota.calcular(pos.asLong(), posOrigem.asLong(), p -> vizinhos(nivel, pos, frente, p), d.alcance());
            rotaEm = nivel.getGameTime();
        }
        for (int slot = 0; slot < origem.getSlots(); slot++) {
            ItemStack amostra = origem.extractItem(slot, d.itensPorVez(), true);
            if (!amostra.isEmpty() && entregar(nivel, origem, slot, amostra) > 0) {
                return true;
            }
        }
        return false;
    }

    /** Entrega {@code amostra} (simulada) do compartimento da origem; devolve quantos entraram. */
    private int entregar(Level nivel, IItemHandler origem, int slot, ItemStack amostra) {
        int restante = amostra.getCount(), entregue = 0;
        for (Rota.Destino destino : rota) {
            if (restante <= 0) {
                break;
            }
            IItemHandler alvo = inventario(nivel, destino);
            if (alvo == null || !passaNosFiltros(nivel, destino, amostra)) {
                continue;
            }
            int cabe = restante - ItemHandlerHelper.insertItemStacked(alvo, amostra.copyWithCount(restante), true).getCount();
            if (cabe <= 0) {
                continue;
            }
            int antes = contar(origem, amostra);
            // Tira só o que cabe; se a origem der menos que simulou (outro mod), entrega só o que saiu.
            ItemStack tirado = origem.extractItem(slot, cabe, false);
            ItemStack sobra = ItemHandlerHelper.insertItemStacked(alvo, tirado, false);
            if (!sobra.isEmpty()) {
                devolver(nivel, origem, sobra);
            }
            if (contar(origem, amostra) >= antes) {
                continue; // o destino é a própria origem por outra posição (baú duplo, inventário de outro mod): nada andou
            }
            int foi = tirado.getCount() - sobra.getCount();
            entregue += foi;
            restante -= foi;
            if (tirado.getCount() < cabe) {
                break; // a origem acabou
            }
        }
        return entregue;
    }

    private static int contar(IItemHandler h, ItemStack item) {
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) {
            if (ItemStack.isSameItemSameComponents(h.getStackInSlot(i), item)) {
                n += h.getStackInSlot(i).getCount();
            }
        }
        return n;
    }

    /** O que o destino recusou depois de simular volta à origem; sem lugar, cai no mundo. Nunca some. */
    private void devolver(Level nivel, IItemHandler origem, ItemStack sobra) {
        ItemStack resto = ItemHandlerHelper.insertItemStacked(origem, sobra, false);
        if (!resto.isEmpty()) {
            Containers.dropItemStack(nivel, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, resto);
        }
    }

    private static IItemHandler inventario(Level nivel, Rota.Destino destino) {
        BlockPos p = BlockPos.of(destino.pos());
        if (!nivel.isLoaded(p)) {
            return null;
        }
        Direction face = Direction.fromDelta(BlockPos.getX(destino.via()) - p.getX(), BlockPos.getY(destino.via()) - p.getY(),
                BlockPos.getZ(destino.via()) - p.getZ());
        return nivel.getCapability(Capabilities.ItemHandler.BLOCK, p, face);
    }

    private static boolean passaNosFiltros(Level nivel, Rota.Destino destino, ItemStack item) {
        for (long f : destino.filtros()) {
            if (!(nivel.getBlockEntity(BlockPos.of(f)) instanceof TuboFiltroBE filtro) || !filtro.passa(item)) {
                return false;
            }
        }
        return true;
    }

    /** Do extrator, só as costas; de um tubo, as seis faces. Só posição carregada. */
    private static List<Rota.Vizinho> vizinhos(Level nivel, BlockPos extrator, Direction frente, long pos) {
        BlockPos de = BlockPos.of(pos);
        List<Rota.Vizinho> r = new ArrayList<>();
        for (Direction d : pos == extrator.asLong() ? List.of(frente.getOpposite()) : List.of(Direction.values())) {
            BlockPos p = de.relative(d);
            if (!nivel.isLoaded(p)) {
                continue;
            }
            var bloco = nivel.getBlockState(p).getBlock();
            Rota.Tipo tipo = bloco instanceof TuboFiltroBlock ? Rota.Tipo.FILTRO
                    : bloco instanceof TuboItemBlock ? Rota.Tipo.TUBO
                    : !(bloco instanceof BlocoItem) && nivel.getCapability(Capabilities.ItemHandler.BLOCK, p, d.getOpposite()) != null
                    ? Rota.Tipo.INVENTARIO : Rota.Tipo.NADA;
            r.add(new Rota.Vizinho(p.asLong(), tipo));
        }
        return r;
    }

    @Override
    public MenuMaquina.Tipo tipoTela() {
        return MenuMaquina.Tipo.EXTRATOR;
    }

    @Override
    public IItemHandler itensDaTela() {
        return NADA;
    }

    @Override
    protected int numeroProprio(int indice) {
        return 0;
    }
}
