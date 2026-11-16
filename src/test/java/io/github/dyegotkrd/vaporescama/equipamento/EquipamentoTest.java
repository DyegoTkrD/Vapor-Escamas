package io.github.dyegotkrd.vaporescama.equipamento;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class EquipamentoTest {
    private static com.mojang.serialization.DataResult<Equipamento> ler(String json) {
        return Equipamento.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    /** Data map quebrado: o erro diz o campo (o do jogo diria só "Not a number"). */
    @Test
    void campoDeTipoErradoDizOCampo() {
        var r = ler("{\"corte\": \"dois\"}");
        assertTrue(r.isError());
        assertTrue(r.error().orElseThrow().message().contains("campo 'corte'"), r.error().orElseThrow().message());
        assertTrue(ler("{\"dano\": -1}").error().orElseThrow().message().contains("campo 'dano'"));
        assertTrue(ler("{\"velocidade_ataque\": 0}").error().orElseThrow().message().contains("campo 'velocidade_ataque'"));
    }

    @Test
    void todosOsCamposSaoOpcionais() {
        assertEquals(new Equipamento(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Habilidades.NENHUMA), ler("{}").getOrThrow());
        assertEquals(Optional.of(2), ler("{\"corte\": 2}").getOrThrow().corte());
    }

    /** Toda entrada do arquivo do mod carrega, e o jogo base fica no máximo em 1 (GDD: T1 do mod em 2). */
    @Test
    void arquivoDoModCarregaEJogoBaseFicaAte1() throws Exception {
        var r = EquipamentoTest.class.getResourceAsStream("/data/vaporescama/data_maps/item/equipamento.json");
        assertNotNull(r);
        JsonObject valores;
        try (var leitor = new InputStreamReader(r, StandardCharsets.UTF_8)) {
            valores = JsonParser.parseReader(leitor).getAsJsonObject().getAsJsonObject("values");
        }
        assertFalse(valores.isEmpty());
        for (var e : valores.entrySet()) {
            JsonElement v = e.getValue();
            Equipamento eq = Equipamento.CODEC.parse(JsonOps.INSTANCE, v).getOrThrow(m -> new AssertionError(e.getKey() + ": " + m));
            if (e.getKey().startsWith("minecraft:")) {
                assertTrue(eq.corte().orElse(0) <= 1, e.getKey() + " com corte acima de 1");
            }
        }
        assertEquals(Optional.of(2), Equipamento.CODEC.parse(JsonOps.INSTANCE, valores.get("vaporescama:lamina_de_chifre")).getOrThrow().corte());
    }
}
