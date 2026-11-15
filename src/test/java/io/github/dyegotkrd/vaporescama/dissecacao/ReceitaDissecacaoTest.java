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
}
