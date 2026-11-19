package io.github.dyegotkrd.vaporescama.fluido;

import io.github.dyegotkrd.vaporescama.maquina.BlocoVapor;
import io.github.dyegotkrd.vaporescama.maquina.MaquinaBE;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.MenuMaquina;
import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.FaixaTrabalho;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A única coisa que move fluido (PLAN-0026). A cada {@code intervalo} ticks, na faixa: lê a origem (bloco-fonte de
 * água, que não se gasta, ou bloco com capacidade de fluido), percorre os tubos de fluido da frente até {@code alcance},
 * reparte por igual entre os destinos ({@link Fluidos#repartir}) e gasta o vapor só quando move.
 */
public class BombaBE extends MaquinaBE<DadosMaquinas.Bomba> {
    private static final ItemStackHandler SEM_ITENS = new ItemStackHandler(0);
    private int espera;
    /** A última vez moveu algo: entre uma passagem e outra a bomba segue "funcionando" (sem piscar o estado). */
    private boolean ativa;

    public BombaBE(BlockPos pos, BlockState estado) {
        super(Maquinas.BOMBA_BE.get(), pos, estado, DadosMaquinas.Bomba.class);
    }

    @Override
    public MenuMaquina.Tipo tipoTela() {
        return MenuMaquina.Tipo.BOMBA;
    }

    @Override
    public net.neoforged.neoforge.items.IItemHandler itensDaTela() {
        return SEM_ITENS;
    }

    @Override
    protected int numeroProprio(int indice) {
        return 0;
    }

    @Override
    protected boolean trabalhar(Level nivel, BlockPos pos, DadosMaquinas.Bomba d, FaixaTrabalho.Estado situacao) {
        if (situacao == FaixaTrabalho.Estado.PARADA) {
            ativa = false;
            return false;
        }
        if (++espera < d.intervalo()) {
            return ativa;
        }
        espera = 0;
        ativa = bombear(nivel, pos, d, situacao) > 0;
        return ativa;
    }

    /** Uma passagem: devolve quantos mB chegaram aos destinos. */
    private int bombear(Level nivel, BlockPos pos, DadosMaquinas.Bomba d, FaixaTrabalho.Estado situacao) {
        Direction frente = getBlockState().getValue(BombaBlock.FRENTE);
        BlockPos posOrigem = pos.relative(frente.getOpposite());
        int maximo = d.vazao() * d.intervalo();
        boolean fonte = nivel.getFluidState(posOrigem).isSourceOfType(Fluids.WATER);
        IFluidHandler origem = fonte ? null : nivel.getCapability(Capabilities.FluidHandler.BLOCK, posOrigem, frente);
        FluidStack disponivel = fonte ? new FluidStack(Fluids.WATER, maximo)
                : origem == null ? FluidStack.EMPTY : origem.drain(maximo, IFluidHandler.FluidAction.SIMULATE);
        if (disponivel.isEmpty()) {
            return 0;
        }
        List<IFluidHandler> destinos = destinos(nivel, pos, frente, posOrigem, d.alcance());
        int[] espacos = destinos.stream().mapToInt(h -> h.fill(disponivel.copy(), IFluidHandler.FluidAction.SIMULATE)).toArray();
        int total = java.util.Arrays.stream(Fluidos.repartir(disponivel.getAmount(), espacos)).sum();
        if (total <= 0) {
            return 0;
        }
        double vapor = d.consumo() * d.intervalo() * (situacao == FaixaTrabalho.Estado.VAZANDO ? d.fatorVazamento() : 1);
        RedeVapor rede = BlocoVapor.mexer(nivel, pos);
        if (rede == null || rede.vapor() < vapor) {
            return 0;
        }
        rede.retirar(vapor);
        FluidStack tirado = fonte ? disponivel.copyWithAmount(total) : origem.drain(disponivel.copyWithAmount(total), IFluidHandler.FluidAction.EXECUTE);
        int[] partes = Fluidos.repartir(tirado.getAmount(), espacos);
        int entregue = 0;
        for (int i = 0; i < partes.length; i++) {
            if (partes[i] > 0) {
                entregue += destinos.get(i).fill(tirado.copyWithAmount(partes[i]), IFluidHandler.FluidAction.EXECUTE);
            }
        }
        if (origem != null && entregue < tirado.getAmount()) { // o simulado prometeu mais que o destino aceitou: volta
            origem.fill(tirado.copyWithAmount(tirado.getAmount() - entregue), IFluidHandler.FluidAction.EXECUTE);
        }
        return entregue;
    }

    /**
     * Os blocos com capacidade de fluido encostados nos tubos da frente, a até {@code alcance} tubos da bomba (o primeiro
     * tubo é o 1). Sem tubo na frente, o próprio bloco da frente. A origem e a bomba nunca são destino.
     */
    static List<IFluidHandler> destinos(Level nivel, BlockPos bomba, Direction frente, BlockPos origem, int alcance) {
        List<IFluidHandler> r = new ArrayList<>();
        Set<BlockPos> vistos = new HashSet<>(List.of(bomba, origem));
        BlockPos primeiro = bomba.relative(frente);
        if (!(nivel.getBlockState(primeiro).getBlock() instanceof TuboFluidoBlock)) {
            IFluidHandler h = vistos.add(primeiro) ? nivel.getCapability(Capabilities.FluidHandler.BLOCK, primeiro, frente.getOpposite()) : null;
            if (h != null) {
                r.add(h);
            }
            return r;
        }
        vistos.add(primeiro);
        ArrayDeque<BlockPos> fila = new ArrayDeque<>(List.of(primeiro));
        ArrayDeque<Integer> distancias = new ArrayDeque<>(List.of(1));
        while (!fila.isEmpty()) {
            BlockPos p = fila.poll();
            int dist = distancias.poll();
            for (Direction dir : Direction.values()) {
                BlockPos n = p.relative(dir);
                if (!nivel.isLoaded(n) || !vistos.add(n)) {
                    continue;
                }
                if (nivel.getBlockState(n).getBlock() instanceof TuboFluidoBlock) {
                    if (dist < alcance) { // busca em largura: o tubo é visto primeiro pelo caminho mais curto
                        fila.add(n);
                        distancias.add(dist + 1);
                    }
                    continue;
                }
                IFluidHandler h = nivel.getCapability(Capabilities.FluidHandler.BLOCK, n, dir.getOpposite());
                if (h != null) {
                    r.add(h);
                }
            }
        }
        return r;
    }
}
