package io.github.dyegotkrd.vaporescama;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.dyegotkrd.vaporescama.entidade.Caldrax;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Nome de animação errado não dá erro em jogo: o modelo só fica parado. Este teste pega isso. */
class AnimacoesTest {
    private static JsonObject animacoes(String entidade) throws Exception {
        String caminho = "/assets/vaporescama/animations/entity/" + entidade + ".animation.json";
        var recurso = AnimacoesTest.class.getResourceAsStream(caminho);
        assertNotNull(recurso, caminho);
        try (var leitor = new InputStreamReader(recurso, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(leitor).getAsJsonObject().getAsJsonObject("animations");
        }
    }

    @Test
    void caldraxTemTodaAnimacaoQueOCodigoPede() throws Exception {
        JsonObject animacoes = animacoes(Caldrax.ID);
        assertTrue(animacoes.has("idle"), "idle");
        for (String nome : Caldrax.DISPARAVEIS) {
            assertTrue(animacoes.has(nome), nome);
        }
    }
}
