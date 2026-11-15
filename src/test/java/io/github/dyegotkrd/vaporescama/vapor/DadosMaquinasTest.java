package io.github.dyegotkrd.vaporescama.vapor;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DadosMaquinasTest {
    private static DadosMaquinas.Maquina ler(String maquina, String json) {
        return DadosMaquinas.ler(maquina, JsonParser.parseString(json).getAsJsonObject());
    }

    @Test
    void todoArquivoDoModCarrega() throws Exception {
        for (String maquina : DadosMaquinas.CAMPOS.keySet()) {
            // Pelo classpath: o diretório de trabalho do teste não é a raiz do projeto.
            var recurso = DadosMaquinasTest.class.getResourceAsStream("/data/vaporescama/maquina/" + maquina + ".json");
            assertTrue(recurso != null, maquina + ".json não está no classpath");
            String json = new String(recurso.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            DadosMaquinas.Maquina m = ler(maquina, json);
            assertTrue(m.volume() > 0, maquina);
        }
    }

    @Test
    void campoFaltandoDizQualCampo() {
        var erro = assertThrows(IllegalArgumentException.class, () -> ler("valvula", "{\"volume\": 1}"));
        assertTrue(erro.getMessage().contains("limite"), erro.getMessage());
    }

    @Test
    void faixaObrigatoriaNaCaldeira() {
        var erro = assertThrows(IllegalArgumentException.class, () -> ler("caldeira",
                "{\"volume\":4,\"aquecimento\":1,\"resfriamento\":1,\"calor_maximo\":1,\"producao\":1,\"potencia_explosao\":1}"));
        assertTrue(erro.getMessage().contains("faixa"), erro.getMessage());
    }

    @Test
    void numeroNegativoOuTextoERecusado() {
        assertThrows(IllegalArgumentException.class, () -> ler("tubo", "{\"volume\": -1}"));
        assertThrows(IllegalArgumentException.class, () -> ler("tubo", "{\"volume\": \"um\"}"));
        assertEquals(1, ler("tubo", "{\"volume\": 1}").volume());
    }
}
