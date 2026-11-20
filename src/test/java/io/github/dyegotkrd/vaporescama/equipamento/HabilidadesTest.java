package io.github.dyegotkrd.vaporescama.equipamento;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** As habilidades da água (PLAN-0029): nome e parâmetro fechados, faixa, e a soma das peças cortada no teto. */
class HabilidadesTest {
    private static com.mojang.serialization.DataResult<Habilidades> ler(String json) {
        return Habilidades.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    private static void erro(String json, String trecho) {
        var r = ler(json);
        assertTrue(r.isError(), "devia dar erro: " + json);
        assertTrue(r.error().orElseThrow().message().contains(trecho), r.error().orElseThrow().message());
    }

    @Test
    void nadoEFolegoAguaComParametroFechado() {
        assertEquals(0.25, ler("{\"nado\": {\"eficiencia\": 0.25}}").getOrThrow().valor("nado", "eficiencia"));
        assertEquals(1, ler("{\"folego_agua\": {\"bonus\": 1}}").getOrThrow().valor("folego_agua", "bonus"));
        erro("{\"nadar\": {\"eficiencia\": 0.25}}", "campo 'nadar': habilidade desconhecida");
        erro("{\"nado\": {\"velocidade\": 0.25}}", "campo 'nado.velocidade': parâmetro desconhecido");
        erro("{\"nado\": {}}", "campo 'nado.eficiencia' faltando");
        erro("{\"nado\": {\"eficiencia\": 1.5}}", "campo 'nado.eficiencia' fora da faixa");
        erro("{\"folego_agua\": {\"bonus\": -1}}", "campo 'folego_agua.bonus' fora da faixa");
    }

    @Test
    void pecasSomamECortamNoTeto() {
        var duas = ler("{\"nado\": {\"eficiencia\": 0.45}}").getOrThrow().mais(ler("{\"nado\": {\"eficiencia\": 0.45}}").getOrThrow());
        assertEquals(0.9, duas.valor("nado", "eficiencia"), 1e-9, "duas peças somam");
        assertEquals(0.5, Habilidades.comTeto(duas.valor("nado", "eficiencia"), 0.5), 1e-9, "acima do teto, o teto");
        assertEquals(0.3, Habilidades.comTeto(0.3, 0.5), 1e-9, "abaixo do teto, a soma");
    }
}
