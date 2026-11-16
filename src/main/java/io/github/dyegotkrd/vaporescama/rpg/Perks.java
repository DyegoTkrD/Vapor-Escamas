package io.github.dyegotkrd.vaporescama.rpg;

import java.util.HashMap;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;

/**
 * Perks por degrau (PLAN-0011): cada perk é uma mecânica em Java e os degraus (nível → valor) vêm do JSON da classe.
 * Vale o maior degrau ≤ nível efetivo: o do jogador na principal; {@code min(nível, teto)} na secundária.
 */
public final class Perks {
    private Perks() {}

    /** Perks que valem de 0 a 1 (fração, ou 1 = ligado). */
    public static final Set<String> FRACOES = Set.of("dano_parte", "tombo_extra", "recarga_esquiva", "economia_vapor", "manometro_exato");
    /** Todo perk que tem mecânica; outro nome no JSON é recusado. */
    public static final Set<String> CONHECIDOS = Set.of("dano_parte", "tombo_extra", "recarga_esquiva", "economia_vapor",
            "manometro_exato", "pressao_extra");

    public record Classe(Map<String, NavigableMap<Integer, Double>> perks) {
        public Classe {
            perks = Map.copyOf(perks);
        }
    }

    public static double valor(NavigableMap<Integer, Double> degraus, int nivel) {
        var e = degraus.floorEntry(nivel);
        return e == null ? 0 : e.getValue();
    }

    /** Valor de cada perk ativo; classe vazia ou desconhecida não soma nada. */
    public static Map<String, Double> ativos(int nivel, String principal, String secundaria, int teto, Map<String, Classe> classes) {
        if (!principal.isEmpty() && principal.equals(secundaria)) {
            throw new IllegalArgumentException("principal e secundária iguais: " + principal);
        }
        Map<String, Double> saida = new HashMap<>();
        somar(saida, classes.get(principal), nivel);
        somar(saida, classes.get(secundaria), Math.min(nivel, teto));
        return saida;
    }

    private static void somar(Map<String, Double> saida, Classe c, int nivel) {
        if (c != null) {
            c.perks().forEach((perk, degraus) -> {
                double v = valor(degraus, nivel);
                if (v > 0) {
                    saida.merge(perk, v, Math::max);
                }
            });
        }
    }
}
