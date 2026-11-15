package io.github.dyegotkrd.vaporescama.covil;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/** Relato do Dyego (2026-11-15): o covil gerou em cima de uma cidade antiga. O formato o servidor confere ao subir. */
class GeracaoCovilTest {
    static JsonObject json(String caminho) throws Exception {
        var r = GeracaoCovilTest.class.getResourceAsStream(caminho);
        assertNotNull(r, caminho + " não existe");
        try (var leitor = new InputStreamReader(r, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(leitor).getAsJsonObject();
        }
    }

    @Test
    void covilLongeDasCidadesAntigas() throws Exception {
        var zona = json("/data/vaporescama/worldgen/structure_set/covil_caldrax.json").getAsJsonObject("placement").getAsJsonObject("exclusion_zone");
        assertNotNull(zona, "o structure_set do covil não tem exclusion_zone");
        assertEquals("minecraft:ancient_cities", zona.get("other_set").getAsString());
        // cidade antiga: até 116 blocos do início (max_distance_from_center), ~7,3 chunks; o covil, ~1,3 chunk
        assertTrue(zona.get("chunk_count").getAsInt() >= 9, "chunk_count " + zona.get("chunk_count"));
    }

    @Test
    void covilForaDoDeepDark() throws Exception {
        var valores = json("/data/vaporescama/tags/worldgen/biome/has_structure/covil_caldrax.json").getAsJsonArray("values");
        valores.forEach(v -> assertFalse(v.getAsString().contains("deep_dark"), "a tag do covil tem " + v));
    }
}
