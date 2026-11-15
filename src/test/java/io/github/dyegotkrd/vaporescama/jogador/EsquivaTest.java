package io.github.dyegotkrd.vaporescama.jogador;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EsquivaTest {
    @Test
    void jsonDoModLe() throws Exception {
        try (var in = getClass().getResourceAsStream("/data/vaporescama/combate/esquiva.json")) {
            var n = Esquiva.ler(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
            assertTrue(n.invulneravel() >= 1 && n.recarga() >= n.invulneravel());
        }
    }

    @Test
    void campoFaltandoDizQual() {
        JsonObject j = completo();
        j.remove("recarga");
        var e = assertThrows(IllegalArgumentException.class, () -> Esquiva.ler(j));
        assertTrue(e.getMessage().startsWith("campo 'recarga'"), e.getMessage());
    }

    @Test
    void recargaMenorQueInvulnerabilidadeRecusada() {
        JsonObject j = completo();
        j.addProperty("invulneravel", 10);
        j.addProperty("recarga", 5);
        assertThrows(IllegalArgumentException.class, () -> Esquiva.ler(j));
        j.addProperty("recarga", 10);
        assertEquals(10, Esquiva.ler(j).recarga());
    }

    private static JsonObject completo() {
        JsonObject j = new JsonObject();
        j.addProperty("invulneravel", 6);
        j.addProperty("recarga", 20);
        j.addProperty("impulso", 0.9);
        j.addProperty("folego_max", 100);
        j.addProperty("custo", 35);
        j.addProperty("espera_regen", 30);
        j.addProperty("regen", 1.5);
        return j;
    }

    @Test
    void folegoVoltaSoDepoisDaEsperaENaoPassaDoMaximo() {
        var n = Esquiva.ler(completo());
        assertEquals(30, n.folego(30, 100, 130), 1e-9);       // ainda na espera
        assertEquals(45, n.folego(30, 100, 140), 1e-9);       // 10 ticks recuperando × 1,5
        assertEquals(100, n.folego(30, 100, 10_000), 1e-9);   // teto
    }
}
