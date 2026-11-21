package io.github.dyegotkrd.vaporescama.rpg;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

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

    private static final Logger LOGGER = LogUtils.getLogger();
    /** O par inválido chega no tick: um aviso só, não um por tick. */
    private static volatile boolean avisouPar;

    /** Perks que valem de 0 a 1 (fração, ou 1 = ligado). */
    public static final Set<String> FRACOES = Set.of("dano_parte", "tombo_extra", "recarga_esquiva", "folego_esquiva", "economia_vapor",
            "manometro_exato", "recarga_arma", "economia_municao", "tombo_bala", "recarga_rolando", "drone_chamariz",
            // PLAN-0038, níveis 11 a 20
            "ler_parte", "folego_golpe", "contra_golpe", "tombo_longo", "ver_rede", "economia_fluido", "estouro_contido",
            "partida_rapida", "aviso_vazamento", "passo_firme", "segunda_carga", "bala_marcada");
    /** Perks que só ligam (1 = ligado): a aba Classe e o retorno não mostram valor. */
    public static final Set<String> SO_LIGAM = Set.of("manometro_exato", "recarga_rolando", "drone_chamariz", "ler_parte", "ver_rede",
            "estouro_contido", "aviso_vazamento", "segunda_carga");
    /** Todo perk que tem mecânica; outro nome no JSON é recusado. */
    public static final Set<String> CONHECIDOS = Set.of("dano_parte", "tombo_extra", "recarga_esquiva", "folego_esquiva",
            "economia_vapor", "manometro_exato", "pressao_extra", "recarga_arma", "economia_municao", "tombo_bala", "bala_perfurante",
            "recarga_rolando", "torretas", "drone_chamariz",
            "ler_parte", "folego_golpe", "contra_golpe", "tombo_longo", "ver_rede", "economia_fluido", "estouro_contido",
            "partida_rapida", "aviso_vazamento", "passo_firme", "segunda_carga", "bala_marcada");

    public record Classe(Map<String, NavigableMap<Integer, Double>> perks) {
        public Classe {
            perks = Map.copyOf(perks);
        }
    }

    public static double valor(NavigableMap<Integer, Double> degraus, int nivel) {
        var e = degraus.floorEntry(nivel);
        return e == null ? 0 : e.getValue();
    }

    /**
     * Valor de cada perk ativo; classe vazia ou desconhecida não soma nada. Secundária igual à principal (save editado)
     * é ignorada, com um aviso no log: lançar aqui derrubaria o tick do servidor.
     */
    public static Map<String, Double> ativos(int nivel, String principal, String secundaria, int teto, Map<String, Classe> classes) {
        if (!principal.isEmpty() && principal.equals(secundaria)) {
            if (!avisouPar) {
                avisouPar = true;
                LOGGER.warn("Vapor & Escama: principal e secundária iguais ('{}'): a secundária é ignorada", principal);
            }
            secundaria = "";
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
