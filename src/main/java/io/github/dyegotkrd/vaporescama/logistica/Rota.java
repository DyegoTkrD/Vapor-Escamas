package io.github.dyegotkrd.vaporescama.logistica;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Rota dos tubos de item (PLAN-0027), Java puro: busca em largura a partir do extrator, sem cache (o extrator refaz a
 * cada {@code recalculo} ticks). Posições são {@code long} ({@code BlockPos.asLong} no jogo); quem chama diz o que há
 * em volta de cada posição. Tubo e filtro levam adiante; inventário é destino e não leva adiante.
 */
public final class Rota {
    private Rota() {}

    public enum Tipo { NADA, TUBO, FILTRO, INVENTARIO }

    public record Vizinho(long pos, Tipo tipo) {}

    /** O que há em volta de uma posição (só posições carregadas, no jogo). */
    @FunctionalInterface
    public interface Vizinhos {
        List<Vizinho> de(long pos);
    }

    /**
     * Um destino: o inventário, o tubo por onde se chega a ele ({@code via}, que dá a face), os filtros do caminho
     * (o item precisa passar em todos) e quantos tubos há até ele.
     */
    public record Destino(long pos, long via, List<Long> filtros, int distancia) {}

    private record No(long pos, int distancia, List<Long> filtros) {}

    /**
     * Destinos a partir de {@code inicio} (o extrator), já em ordem ({@link #ordenar}). Passa por no máximo
     * {@code alcance} tubos; cada tubo entra uma vez (ciclo termina) e cada destino uma vez por face: a fornalha do jogo
     * recebe minério por cima e combustível pelo lado, então o mesmo inventário por outra face é outro destino.
     * {@code origem} (o inventário de onde o extrator tira) nunca é destino.
     */
    public static List<Destino> calcular(long inicio, long origem, Vizinhos vizinhos, int alcance) {
        Set<Long> tubos = new HashSet<>(Set.of(inicio));
        List<Destino> destinos = new ArrayList<>();
        ArrayDeque<No> fila = new ArrayDeque<>(List.of(new No(inicio, 0, List.of())));
        while (!fila.isEmpty()) {
            No no = fila.poll();
            for (Vizinho v : vizinhos.de(no.pos())) {
                switch (v.tipo()) {
                    case INVENTARIO -> {
                        if (v.pos() != origem) { // cada tubo sai da fila uma vez: cada par inventário e face, também
                            destinos.add(new Destino(v.pos(), no.pos(), no.filtros(), no.distancia()));
                        }
                    }
                    case TUBO, FILTRO -> {
                        if (no.distancia() < alcance && tubos.add(v.pos())) {
                            List<Long> filtros = no.filtros();
                            if (v.tipo() == Tipo.FILTRO) {
                                filtros = new ArrayList<>(filtros);
                                filtros.add(v.pos());
                                filtros = List.copyOf(filtros);
                            }
                            fila.add(new No(v.pos(), no.distancia() + 1, filtros));
                        }
                    }
                    case NADA -> {}
                }
            }
        }
        return ordenar(destinos);
    }

    /** Os atrás de filtro primeiro, depois os sem filtro; em cada grupo, o mais perto primeiro. */
    public static List<Destino> ordenar(List<Destino> destinos) {
        List<Destino> r = new ArrayList<>(destinos);
        r.sort(Comparator.comparing((Destino d) -> d.filtros().isEmpty()).thenComparingInt(Destino::distancia));
        return List.copyOf(r);
    }
}
