package io.github.dyegotkrd.vaporescama.mundo;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Raridade relativa dos minérios (PLAN-0014), lida dos JSON de geração: tentativas por chunk × tamanho do veio ×
 * a parte da faixa de altura que cai na faixa conferida, somando as colocações de cada minério. A parte da faixa fora
 * do mundo (abaixo de y −64) não gera nada e é descontada. Duas faixas (rodada 1): o fundo, até o nível do mar, que é
 * toda a pedra de uma planície; e o mundo inteiro, que é a montanha, onde a faixa alta do ferro estelar acha pedra.
 * Não é a contagem real de blocos (o veio perde blocos no ar e fora da pedra); é a ordem que o design pede.
 */
class MineriosTest {
    private static final int FUNDO_DO_MUNDO = -64, TOPO_DO_MUNDO = 319, NIVEL_DO_MAR = 63;

    private static JsonObject json(String caminho) throws Exception {
        var r = MineriosTest.class.getResourceAsStream("/data/vaporescama/worldgen/" + caminho + ".json");
        assertNotNull(r, caminho);
        try (var leitor = new InputStreamReader(r, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(leitor).getAsJsonObject();
        }
    }

    private static int altura(JsonObject ancora) {
        if (ancora.has("absolute")) {
            return ancora.get("absolute").getAsInt();
        }
        if (ancora.has("above_bottom")) {
            return FUNDO_DO_MUNDO + ancora.get("above_bottom").getAsInt();
        }
        throw new IllegalArgumentException("âncora de altura não tratada no teste: " + ancora);
    }

    /**
     * Chance de o trapézio do jogo (TrapezoidHeight, sem platô) sortear y entre {@code de} e {@code ate}: y = mín +
     * U[0, k − k/2] + U[0, k/2], com k = máx − mín.
     */
    static double chanceNaFaixa(int min, int max, int de, int ate) {
        int k = max - min, l = k / 2, i1 = k - l;
        long dentro = 0;
        for (int a = 0; a <= i1; a++) {
            for (int b = 0; b <= l; b++) {
                int y = min + a + b;
                if (y >= de && y <= ate) {
                    dentro++;
                }
            }
        }
        return dentro / (double) ((long) (i1 + 1) * (l + 1));
    }

    /** Σ count × size × chance na faixa [de, ate], das colocações, cada uma pela feature configurada que ela aponta. */
    private static double blocos(int de, int ate, String... colocacoes) throws Exception {
        double total = 0;
        for (String c : colocacoes) {
            JsonObject p = json("placed_feature/" + c);
            String feature = p.get("feature").getAsString().replace("vaporescama:", "");
            int tamanho = json("configured_feature/" + feature).getAsJsonObject("config").get("size").getAsInt();
            int count = 0;
            double chance = 0;
            for (var mod : p.getAsJsonArray("placement")) {
                JsonObject m = mod.getAsJsonObject();
                switch (m.get("type").getAsString()) {
                    case "minecraft:count" -> count = m.get("count").getAsInt();
                    case "minecraft:height_range" -> {
                        JsonObject h = m.getAsJsonObject("height");
                        assertEquals("minecraft:trapezoid", h.get("type").getAsString(), c);
                        assertTrue(!h.has("plateau") || h.get("plateau").getAsInt() == 0, c + ": platô não tratado no teste");
                        chance = chanceNaFaixa(altura(h.getAsJsonObject("min_inclusive")), altura(h.getAsJsonObject("max_inclusive")), de, ate);
                    }
                    default -> { }
                }
            }
            total += count * tamanho * chance;
        }
        return total;
    }

    private static void ordem(String onde, int ate) throws Exception {
        double oricalco = blocos(FUNDO_DO_MUNDO, ate, "ore_orichalcum");
        double estelar = blocos(FUNDO_DO_MUNDO, ate, "ore_star_iron", "ore_star_iron_deep");
        double adamantino = blocos(FUNDO_DO_MUNDO, ate, "ore_adamantine");
        double cinabrio = blocos(FUNDO_DO_MUNDO, ate, "ore_cinnabar");
        double prata = blocos(FUNDO_DO_MUNDO, ate, "ore_moon_silver");
        String conta = String.format("%s: oricalco %.1f, ferro estelar %.1f, cinábrio %.1f, adamantino %.1f, prata lunar %.1f",
                onde, oricalco, estelar, cinabrio, adamantino, prata);
        System.out.println(conta);
        assertTrue(oricalco > estelar, conta);
        assertTrue(estelar > adamantino, conta);
        // tier 2 (PLAN-0023): o cinábrio entre o oricalco e o adamantino; a prata lunar, o mais raro do mod
        assertTrue(oricalco > cinabrio, conta);
        assertTrue(cinabrio > adamantino, conta);
        assertTrue(adamantino > prata, conta);
    }

    /** Planície: só a pedra até o nível do mar. A faixa alta do ferro estelar não conta; a funda tem de bastar. */
    @Test
    void ordemNoFundo() throws Exception {
        assertEquals(0, blocos(FUNDO_DO_MUNDO, NIVEL_DO_MAR, "ore_star_iron"), 1e-9, "a faixa alta do ferro estelar chega ao fundo");
        ordem("fundo (planície)", NIVEL_DO_MAR);
    }

    /** Montanha: o mundo inteiro, com a faixa alta do ferro estelar. */
    @Test
    void ordemNaMontanha() throws Exception {
        assertTrue(blocos(FUNDO_DO_MUNDO, TOPO_DO_MUNDO, "ore_star_iron") > 0, "a faixa alta do ferro estelar não gera nada");
        ordem("mundo inteiro (montanha)", TOPO_DO_MUNDO);
    }

    /** A conta do trapézio: inteiro dentro dá 1; metade de um triângulo simétrico, pouco mais de 1/2. */
    @Test
    void chanceDoTrapezio() {
        assertEquals(1.0, chanceNaFaixa(-16, 48, FUNDO_DO_MUNDO, TOPO_DO_MUNDO), 1e-12);
        double metade = chanceNaFaixa(-144, 16, FUNDO_DO_MUNDO, TOPO_DO_MUNDO); // adamantino: metade da faixa abaixo do mundo
        assertTrue(metade > 0.5 && metade < 0.51, "adamantino dentro do mundo: " + metade);
        assertEquals(0.0, chanceNaFaixa(100, 256, FUNDO_DO_MUNDO, NIVEL_DO_MAR), 1e-12);
    }
}
