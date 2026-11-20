package io.github.dyegotkrd.vaporescama.fluido;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import java.util.function.IntSupplier;

/**
 * Fluido do mod (PLAN-0026): a capacidade do NeoForge, em mB. A conta da repartição é Java puro (invariante 4) e o
 * tanque é o {@link FluidTank} com a capacidade lida do JSON a cada uso, para o /reload valer no tanque já posto.
 */
public final class Fluidos {
    private Fluidos() {}

    /**
     * Reparte {@code total} mB entre destinos com {@code espacos} livres: partes iguais entre os que ainda têm espaço, a
     * sobra da divisão para o primeiro deles; o que um destino não cabe vai aos outros. Soma das partes =
     * {@code min(total, soma dos espaços)}; nenhuma parte passa do espaço.
     */
    public static int[] repartir(int total, int[] espacos) {
        int[] partes = new int[espacos.length];
        int resto = Math.max(0, total);
        while (resto > 0) {
            int abertos = 0;
            for (int i = 0; i < espacos.length; i++) {
                if (espacos[i] - partes[i] > 0) {
                    abertos++;
                }
            }
            if (abertos == 0) {
                break;
            }
            int cota = resto / abertos, sobra = resto % abertos, dado = 0;
            boolean primeiro = true;
            for (int i = 0; i < espacos.length; i++) {
                int livre = espacos[i] - partes[i];
                if (livre <= 0) {
                    continue;
                }
                int q = Math.min(livre, cota + (primeiro ? sobra : 0));
                primeiro = false;
                partes[i] += q;
                dado += q;
            }
            resto -= dado; // dado ≥ 1: o primeiro aberto recebe cota + sobra, e resto > 0
        }
        return partes;
    }

    /**
     * {@link FluidTank} de capacidade lida do dado (sem dado: 0, inerte). O {@code FluidTank} usa o campo da capacidade
     * no {@code fill}, então ele é acertado antes; com a capacidade nova abaixo do conteúdo (/reload), não enche e não
     * corta o que já está dentro.
     */
    public static class Tanque extends FluidTank {
        private final IntSupplier capacidadeDoDado;
        private final Runnable mudou;

        public Tanque(IntSupplier capacidadeDoDado, Runnable mudou) {
            super(0);
            this.capacidadeDoDado = capacidadeDoDado;
            this.mudou = mudou;
        }

        @Override
        public int getCapacity() {
            return Math.max(0, capacidadeDoDado.getAsInt());
        }

        @Override
        public int fill(FluidStack recurso, FluidAction acao) {
            capacity = getCapacity();
            return getFluidAmount() >= capacity ? 0 : super.fill(recurso, acao);
        }

        @Override
        protected void onContentsChanged() {
            mudou.run();
        }
    }
}
