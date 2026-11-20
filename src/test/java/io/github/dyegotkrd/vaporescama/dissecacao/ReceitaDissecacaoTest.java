package io.github.dyegotkrd.vaporescama.dissecacao;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReceitaDissecacaoTest {
    private static com.mojang.serialization.DataResult<ReceitaDissecacao> ler(String json) {
        return ReceitaDissecacao.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    @Test
    void resultadosVazioERecusado() {
        var r = ler("{\"entrada\": {\"item\": \"minecraft:rotten_flesh\"}, \"resultados\": []}");
        assertTrue(r.isError());
        assertTrue(r.error().orElseThrow().message().contains("resultados"), r.error().orElseThrow().message());
    }

    @Test
    void tierMinimoAusenteVale1() {
        var r = ler("{\"entrada\": {\"item\": \"minecraft:rotten_flesh\"}, \"resultados\": [{\"id\": \"minecraft:leather\", \"count\": 2}]}").getOrThrow();
        assertEquals(1, r.tierMinimo());
        assertEquals(2, r.resultados().get(0).getCount());
        assertTrue(ler("{\"entrada\": {\"item\": \"minecraft:rotten_flesh\"}, \"resultados\": [{\"id\": \"minecraft:leather\"}], \"tier_minimo\": 0}").isError(),
                "tier 0 aceito");
    }

    /** PLAN-0030: receita só com {@code fluido} e tier 2 carrega, sem itens. */
    @Test
    void soFluidoComTier2Carrega() {
        var r = ler("{\"entrada\": {\"item\": \"minecraft:rotten_flesh\"}, \"tier_minimo\": 2, \"fluido\": {\"id\": \"minecraft:water\", \"amount\": 1000}}").getOrThrow();
        assertTrue(r.resultados().isEmpty());
        assertEquals(1000, r.fluido().getAmount());
        assertTrue(r.getResultItem(null).isEmpty(), "receita só de fluido devolve item no resultado");
    }

    /** PLAN-0030: {@code fluido} com tier 1 (explícito ou ausente) é recusado com o nome do campo; sem resultados nem fluido também. */
    @Test
    void fluidoNoTier1ESemNadaSaoRecusados() {
        String fluido = "\"fluido\": {\"id\": \"minecraft:water\", \"amount\": 1000}";
        for (String tier : new String[]{"", ", \"tier_minimo\": 1"}) {
            var r = ler("{\"entrada\": {\"item\": \"minecraft:rotten_flesh\"}, " + fluido + tier + "}");
            assertTrue(r.isError(), "fluido no tier 1 aceito: " + tier);
            assertTrue(r.error().orElseThrow().message().contains("'fluido'"), r.error().orElseThrow().message());
        }
        var vazia = ler("{\"entrada\": {\"item\": \"minecraft:rotten_flesh\"}, \"tier_minimo\": 2}");
        assertTrue(vazia.isError(), "receita sem resultados nem fluido aceita");
        assertTrue(vazia.error().orElseThrow().message().contains("resultados"), vazia.error().orElseThrow().message());
        assertTrue(ler("{\"entrada\": {\"item\": \"minecraft:rotten_flesh\"}, \"tier_minimo\": 2, \"fluido\": {\"id\": \"minecraft:water\", \"amount\": 0}}").isError(),
                "fluido com 0 mB aceito");
    }
}
