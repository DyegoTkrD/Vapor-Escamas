package io.github.dyegotkrd.vaporescama.rpg;

import java.util.List;

/**
 * Nível do jogador pelo XP acumulado (PLAN-0011): {@code curva} tem o XP que abre cada nível, do 1 ao {@link #MAXIMO}
 * (a primeira entrada é 0). XP além do máximo fica guardado sem subir. Java puro (invariante 4).
 */
public record Progressao(List<Integer> curva) {
    /** Teto por tier do GDD (PLAN-0038: 20 no tier 2); a curva, que se ajusta, fica no JSON. */
    public static final int MAXIMO = 20;

    public Progressao {
        if (curva.size() != MAXIMO) {
            throw new IllegalArgumentException("precisa de " + MAXIMO + " números, tem " + curva.size());
        }
        if (curva.get(0) != 0) {
            throw new IllegalArgumentException("o nível 1 começa em 0, não em " + curva.get(0));
        }
        for (int i = 1; i < MAXIMO; i++) {
            if (curva.get(i) <= curva.get(i - 1)) {
                throw new IllegalArgumentException("precisa ser crescente: o nível " + (i + 1) + " (" + curva.get(i)
                        + ") não passa do " + i + " (" + curva.get(i - 1) + ")");
            }
        }
        curva = List.copyOf(curva);
    }

    public int nivel(int xp) {
        int nivel = 1;
        for (int i = 1; i < MAXIMO; i++) {
            if (xp >= curva.get(i)) {
                nivel = i + 1;
            }
        }
        return nivel;
    }

    /** XP em que o nível começa. */
    public int inicio(int nivel) {
        return curva.get(nivel - 1);
    }

    /** XP do nível seguinte; -1 no máximo. */
    public int proximo(int nivel) {
        return nivel >= MAXIMO ? -1 : curva.get(nivel);
    }
}
