package io.github.dyegotkrd.vaporescama.maquina;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Quais torretas de cada dono trabalham (PLAN-0040): as {@code limite} mais antigas entre as carregadas. Java puro, um
 * por nível, em memória: torreta descarregada não atira, então contar só as carregadas é exato. A ordem é o tempo de
 * jogo em que o dono a colocou (gravado no bloco); empate, pela posição.
 */
public final class Torretas {
    private record Torreta(long pos, long ordem) {}

    private static final Comparator<Torreta> ORDEM = Comparator.comparingLong(Torreta::ordem).thenComparingLong(Torreta::pos);
    private final Map<UUID, List<Torreta>> porDono = new HashMap<>();

    public void entrar(UUID dono, long pos, long ordem) {
        sair(dono, pos);
        List<Torreta> lista = porDono.computeIfAbsent(dono, k -> new ArrayList<>());
        lista.add(new Torreta(pos, ordem));
        lista.sort(ORDEM);
    }

    public void sair(UUID dono, long pos) {
        List<Torreta> lista = porDono.get(dono);
        if (lista != null && lista.removeIf(t -> t.pos() == pos) && lista.isEmpty()) {
            porDono.remove(dono);
        }
    }

    /** A torreta em {@code pos} está entre as {@code limite} mais antigas do dono? Fora do registro, não. */
    public boolean ativa(UUID dono, long pos, int limite) {
        List<Torreta> lista = porDono.getOrDefault(dono, List.of());
        for (int i = 0; i < Math.min(limite, lista.size()); i++) {
            if (lista.get(i).pos() == pos) {
                return true;
            }
        }
        return false;
    }

    public void limpar() {
        porDono.clear();
    }
}
