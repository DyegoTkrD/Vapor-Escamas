package io.github.dyegotkrd.vaporescama.entidade;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** PLAN-0037: os números das montarias ({@code montaria/<id>.json}). */
class DadosMontariaTest {
    private static JsonObject json(String id) throws Exception {
        var r = DadosMontariaTest.class.getResourceAsStream("/data/vaporescama/montaria/" + id + ".json");
        assertNotNull(r, id);
        try (var leitor = new InputStreamReader(r, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(leitor).getAsJsonObject();
        }
    }

    @Test
    void asDuasCarregam() throws Exception {
        for (String id : DadosMontaria.MONTARIAS) {
            assertNotNull(DadosMontaria.ler(id, json(id)), id);
        }
        assertEquals(0.25, DadosMontaria.ler("andarilho_de_pistao", json("andarilho_de_pistao")).velocidade());
    }

    /** Caso "dados incompletos": cada campo faltando é recusado, e o erro diz o arquivo e o campo. */
    @Test
    void campoFaltandoERecusadoComArquivoECampo() throws Exception {
        for (String id : DadosMontaria.MONTARIAS) {
            for (String campo : json(id).keySet()) {
                JsonObject j = json(id);
                j.remove(campo);
                var e = assertThrows(IllegalArgumentException.class, () -> DadosMontaria.ler(id, j), id + " sem " + campo);
                assertTrue(e.getMessage().startsWith("data/vaporescama/montaria/" + id + ".json: ") && e.getMessage().contains("'" + campo + "' faltando"),
                        e.getMessage());
            }
        }
        var e = assertThrows(IllegalArgumentException.class, () -> DadosMontaria.ler("cavalo", json("arraia_de_cobre")));
        assertTrue(e.getMessage().contains("montaria desconhecida: 'cavalo'"), e.getMessage());
    }

    /** Caso "dimensão permitida": lista vazia libera todas; a da arraia só o Overworld. */
    @Test
    void permiteDimensao() throws Exception {
        var andarilho = DadosMontaria.ler("andarilho_de_pistao", json("andarilho_de_pistao"));
        assertTrue(andarilho.dimensoes().isEmpty());
        assertTrue(andarilho.permite("minecraft:the_nether"));
        var arraia = DadosMontaria.ler("arraia_de_cobre", json("arraia_de_cobre"));
        assertEquals(List.of("minecraft:overworld"), arraia.dimensoes());
        assertTrue(arraia.permite("minecraft:overworld"));
        assertFalse(arraia.permite("minecraft:the_nether"));
        assertFalse(arraia.permite("vaporescama:abismo"));
    }
}
