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
        JsonObject j = new JsonObject();
        j.addProperty("invulneravel", 6);
        j.addProperty("impulso", 0.9);
        var e = assertThrows(IllegalArgumentException.class, () -> Esquiva.ler(j));
        assertTrue(e.getMessage().startsWith("recarga"), e.getMessage());
    }

    @Test
    void recargaMenorQueInvulnerabilidadeRecusada() {
        JsonObject j = new JsonObject();
        j.addProperty("invulneravel", 10);
        j.addProperty("recarga", 5);
        j.addProperty("impulso", 0.9);
        assertThrows(IllegalArgumentException.class, () -> Esquiva.ler(j));
        j.addProperty("recarga", 10);
        assertEquals(10, Esquiva.ler(j).recarga());
    }
}
