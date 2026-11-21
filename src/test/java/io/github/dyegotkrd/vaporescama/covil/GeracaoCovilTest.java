package io.github.dyegotkrd.vaporescama.covil;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Relato do Dyego (2026-11-15): o covil gerou em cima de uma cidade antiga. O efeito na geração é provado pelo GameTest
 * covilLongeDasCidadesAntigas; este pega a exclusão quebrada já no build, que é o que o CI roda.
 */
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
        int n = zona.get("chunk_count").getAsInt();
        assertTrue(n >= 1 && n <= 16, "chunk_count " + n + " fora de 1..16 (o jogo recusa)");
    }

    /** PLAN-0025: a mina da aranha não nasce a 4 chunks ou menos de um covil do Caldrax (só cabe uma zona por conjunto). */
    @Test
    void minaLongeDoCovilDoCaldrax() throws Exception {
        var zona = json("/data/vaporescama/worldgen/structure_set/covil_aranha_caldeira.json").getAsJsonObject("placement").getAsJsonObject("exclusion_zone");
        assertNotNull(zona, "o structure_set da mina não tem exclusion_zone");
        assertEquals("vaporescama:covil_caldrax", zona.get("other_set").getAsString());
        int n = zona.get("chunk_count").getAsInt();
        assertTrue(n >= 1 && n <= 16, "chunk_count " + n + " fora de 1..16 (o jogo recusa)");
    }

    /**
     * PLAN-0033: a fábrica do Colosso é de superfície (a peça {@code fabrica}, no passo das estruturas de superfície), só
     * em planície e savana, e não nasce em cima de vila.
     */
    @Test
    void fabricaDoColossoNaSuperficieLongeDeVila() throws Exception {
        var e = json("/data/vaporescama/worldgen/structure/covil_colosso.json");
        assertEquals("fabrica", e.get("peca").getAsString());
        assertEquals("colosso", e.get("chefe").getAsString());
        assertEquals("surface_structures", e.get("step").getAsString());
        var zona = json("/data/vaporescama/worldgen/structure_set/covil_colosso.json").getAsJsonObject("placement").getAsJsonObject("exclusion_zone");
        assertNotNull(zona, "o structure_set da fábrica não tem exclusion_zone");
        assertEquals("minecraft:villages", zona.get("other_set").getAsString());
        var biomas = json("/data/vaporescama/tags/worldgen/biome/has_structure/covil_colosso.json").getAsJsonArray("values").toString();
        assertTrue(biomas.contains("minecraft:plains") && biomas.contains("#minecraft:is_savanna"), biomas);
    }

    /**
     * PLAN-0036: a galeria da toupeira (arena em y 10) não nasce a 4 chunks ou menos da mina da aranha (arena em y 8): as
     * duas ficam na mesma faixa de altura e se cortariam.
     */
    @Test
    void galeriaDaToupeiraLongeDaMina() throws Exception {
        var zona = json("/data/vaporescama/worldgen/structure_set/covil_toupeira_broca.json").getAsJsonObject("placement").getAsJsonObject("exclusion_zone");
        assertNotNull(zona, "o structure_set da galeria não tem exclusion_zone");
        assertEquals("vaporescama:covil_aranha_caldeira", zona.get("other_set").getAsString());
        int n = zona.get("chunk_count").getAsInt();
        assertTrue(n >= 1 && n <= 16, "chunk_count " + n + " fora de 1..16 (o jogo recusa)");
        var galeria = json("/data/vaporescama/worldgen/structure/covil_toupeira_broca.json");
        assertEquals("toupeira_broca", galeria.get("chefe").getAsString());
    }

    /** PLAN-0034: a lagoa da Leviatã também gera em pântano, como o covil do Caldrax; não cai em cima dele. */
    @Test
    void lagoaLongeDoCovilDoCaldrax() throws Exception {
        var zona = json("/data/vaporescama/worldgen/structure_set/covil_leviata.json").getAsJsonObject("placement").getAsJsonObject("exclusion_zone");
        assertNotNull(zona, "o structure_set da lagoa não tem exclusion_zone");
        assertEquals("vaporescama:covil_caldrax", zona.get("other_set").getAsString());
        int n = zona.get("chunk_count").getAsInt();
        assertTrue(n >= 1 && n <= 16, "chunk_count " + n + " fora de 1..16 (o jogo recusa)");
    }

    /** PLAN-0035: a colmeia da vespa, a céu aberto, não nasce a 4 chunks ou menos de uma vila. */
    @Test
    void colmeiaLongeDasVilas() throws Exception {
        var zona = json("/data/vaporescama/worldgen/structure_set/covil_vespa_rainha.json").getAsJsonObject("placement").getAsJsonObject("exclusion_zone");
        assertNotNull(zona, "o structure_set da colmeia não tem exclusion_zone");
        assertEquals("minecraft:villages", zona.get("other_set").getAsString());
        int n = zona.get("chunk_count").getAsInt();
        assertTrue(n >= 1 && n <= 16, "chunk_count " + n + " fora de 1..16 (o jogo recusa)");
    }
}
