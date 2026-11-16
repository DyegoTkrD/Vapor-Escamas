package io.github.dyegotkrd.vaporescama.mundo;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Raridade relativa dos minérios (PLAN-0014, Fase 5), lida dos JSON de geração: tentativas por chunk × tamanho do veio,
 * somando as colocações de cada minério. Não é a contagem real (o veio perde blocos no ar e fora da pedra); é a ordem
 * que o design pede: oricalco mais comum que ferro estelar, que é mais comum que adamantino.
 */
class MineriosTest {
    private static JsonObject json(String caminho) throws Exception {
        var r = MineriosTest.class.getResourceAsStream("/data/vaporescama/worldgen/" + caminho + ".json");
        assertNotNull(r, caminho);
        try (var leitor = new InputStreamReader(r, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(leitor).getAsJsonObject();
        }
    }

    /** Σ count × size das colocações, cada uma pela feature configurada que ela aponta. */
    private static double blocosPorChunk(String... colocacoes) throws Exception {
        double total = 0;
        for (String c : colocacoes) {
            JsonObject p = json("placed_feature/" + c);
            String feature = p.get("feature").getAsString().replace("vaporescama:", "");
            int tamanho = json("configured_feature/" + feature).getAsJsonObject("config").get("size").getAsInt();
            int count = 0;
            for (var mod : p.getAsJsonArray("placement")) {
                if (mod.getAsJsonObject().get("type").getAsString().equals("minecraft:count")) {
                    count = mod.getAsJsonObject().get("count").getAsInt();
                }
            }
            total += count * tamanho;
        }
        return total;
    }

    @Test
    void oricalcoMaisComumQueFerroEstelarQueAdamantino() throws Exception {
        double oricalco = blocosPorChunk("ore_orichalcum");
        double estelar = blocosPorChunk("ore_star_iron", "ore_star_iron_deep");
        double adamantino = blocosPorChunk("ore_adamantine");
        String conta = "oricalco " + oricalco + ", ferro estelar " + estelar + ", adamantino " + adamantino;
        System.out.println(conta);
        assertTrue(oricalco > estelar, conta);
        assertTrue(estelar > adamantino, conta);
    }
}
