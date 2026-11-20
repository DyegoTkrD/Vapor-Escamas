package io.github.dyegotkrd.vaporescama.maquina;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

/** Receitas da lavadora (PLAN-0026): o codec e as 8 receitas geradas. */
class ReceitaLavadoraTest {
    private static com.mojang.serialization.DataResult<ReceitaLavadora> ler(String json) {
        return ReceitaLavadora.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    @Test
    void semFluidoOuComQuantidadeZeroERecusada() {
        String entrada = "\"entrada\": {\"tag\": \"c:raw_materials/iron\"}, \"resultado\": {\"id\": \"vaporescama:iron_dust\", \"count\": 3}";
        var sem = ler("{" + entrada + "}");
        assertTrue(sem.isError() && sem.error().orElseThrow().message().contains("fluido"), "sem fluido aceita: " + sem);
        assertTrue(ler("{" + entrada + ", \"fluido\": {\"id\": \"minecraft:water\", \"amount\": 0}}").isError(), "0 mB aceito");
        assertTrue(ler("{" + entrada + ", \"fluido\": {\"id\": \"minecraft:empty\", \"amount\": 250}}").isError(), "fluido vazio aceito");
        var boa = ler("{" + entrada + ", \"fluido\": {\"id\": \"minecraft:water\", \"amount\": 250}}").getOrThrow();
        assertEquals(250, boa.fluido().getAmount());
        assertEquals(0f, boa.chanceExtra());
    }

    /** Pelo classpath: main e generated são pastas diferentes. */
    private static Path recurso(String caminho) throws Exception {
        var url = ReceitaLavadoraTest.class.getResource(caminho);
        assertNotNull(url, caminho + " não está no classpath (gerado? rodar ./gradlew runData)");
        return Path.of(url.toURI());
    }

    private static JsonObject json(Path p) throws Exception {
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }

    private static String tagDaEntrada(JsonObject r) {
        var e = r.getAsJsonObject("entrada");
        return e.has("tag") ? e.get("tag").getAsString() : null;
    }

    /**
     * Toda receita gerada rende o pó do mesmo metal da entrada: 3 com água (PLAN-0026), 4 com o gás reagente
     * (PLAN-0030), nenhum outro fluido; todo metal que o triturador mói ({@code c:raw_materials/<metal>}) tem as duas.
     */
    @Test
    void cadaMetalDoTrituradorRendeTresComAguaEQuatroComGas() throws Exception {
        Path gerado = recurso("/data/vaporescama/recipe/lavadora/iron.json").getParent();
        Path triturador = recurso("/data/vaporescama/recipe/triturador/ferro_bruto.json").getParent();
        java.util.Map<String, Integer> rende = java.util.Map.of("minecraft:water", 3, "vaporescama:gas_reagente", 4);
        java.util.Map<String, Set<String>> porFluido = new TreeMap<>();
        try (var l = Files.list(gerado)) {
            for (Path p : l.toList()) {
                JsonObject r = json(p);
                String tag = tagDaEntrada(r);
                assertNotNull(tag, p + " sem tag na entrada");
                assertTrue(tag.startsWith("c:raw_materials/"), p + ": " + tag);
                String metal = tag.substring("c:raw_materials/".length());
                String fluido = r.getAsJsonObject("fluido").get("id").getAsString();
                assertTrue(rende.containsKey(fluido), p + ": fluido " + fluido);
                var res = r.getAsJsonObject("resultado");
                assertEquals("vaporescama:" + metal + "_dust", res.get("id").getAsString(), p.toString());
                assertEquals(rende.get(fluido), res.get("count").getAsInt(), p + " com " + fluido);
                assertTrue(porFluido.computeIfAbsent(fluido, k -> new TreeSet<>()).add(tag), p + ": metal repetido com " + fluido);
            }
        }
        Set<String> doTriturador = new TreeSet<>();
        try (var l = Files.list(triturador)) {
            for (Path p : l.toList()) {
                String tag = tagDaEntrada(json(p));
                if (tag != null && tag.startsWith("c:raw_materials/")) {
                    doTriturador.add(tag);
                }
            }
        }
        assertEquals(8, doTriturador.size(), "metais no triturador: " + doTriturador);
        for (String fluido : rende.keySet()) {
            assertEquals(doTriturador, porFluido.get(fluido), "metais do triturador sem receita com " + fluido + " na lavadora (ou a mais)");
        }
    }
}
