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

    /** PLAN-0009, Fase 7: fatores da habilidade folego. Custo 0,8 gasta 20% menos; regen 1,25 devolve o fôlego antes. */
    @Test
    void fatoresDoFolego() {
        var n = new Esquiva.Numeros(6, 20, 0.9, 100, 35, 30, 1.5);
        var engraxada = n.comFatores(0.8, 1);
        assertEquals(28, engraxada.custo(), 1e-9);
        assertEquals(1.5, engraxada.regen(), 1e-9);
        var forrada = n.comFatores(1, 1.25);
        assertEquals(35, forrada.custo(), 1e-9);
        // 40 ticks depois da esquiva (10 recuperando, depois da espera de 30), a partir de 30 de fôlego
        assertEquals(45, n.folego(30, 0, 40), 1e-9);
        assertEquals(48.75, forrada.folego(30, 0, 40), 1e-9);
        assertEquals(n, n.comFatores(1, 1), "fatores neutros não mudam nada");
    }
}
