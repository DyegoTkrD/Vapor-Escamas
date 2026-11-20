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

    /**
     * PLAN-0010: todo mob tem cada animação que dispara, e cada ataque do JSON dele está na lista de disparáveis. A
     * Aranha-caldeira entra aqui (PLAN-0024): o Caldrax segue só num sentido (TASK-0014).
     */
    @Test
    void mobsTemTodaAnimacaoQueOCodigoPede() throws Exception {
        java.util.Map<String, java.util.List<String>> mobs = java.util.Map.of(
                io.github.dyegotkrd.vaporescama.entidade.AranhaCaldeira.ID, io.github.dyegotkrd.vaporescama.entidade.AranhaCaldeira.DISPARAVEIS,
                io.github.dyegotkrd.vaporescama.entidade.ToupeiraBroca.ID, io.github.dyegotkrd.vaporescama.entidade.ToupeiraBroca.DISPARAVEIS, // PLAN-0036
                io.github.dyegotkrd.vaporescama.entidade.SoldadoAutomato.ID, io.github.dyegotkrd.vaporescama.entidade.SoldadoAutomato.DISPARAVEIS,
                io.github.dyegotkrd.vaporescama.entidade.BesouroCouracado.ID, io.github.dyegotkrd.vaporescama.entidade.BesouroCouracado.DISPARAVEIS,
                io.github.dyegotkrd.vaporescama.entidade.LagartoDeFuligem.ID, io.github.dyegotkrd.vaporescama.entidade.LagartoDeFuligem.DISPARAVEIS,
                io.github.dyegotkrd.vaporescama.entidade.CaoMecanico.ID, io.github.dyegotkrd.vaporescama.entidade.CaoMecanico.DISPARAVEIS,
                io.github.dyegotkrd.vaporescama.entidade.AveDeFole.ID, io.github.dyegotkrd.vaporescama.entidade.AveDeFole.DISPARAVEIS);
        for (var e : mobs.entrySet()) {
            JsonObject animacoes = animacoes(e.getKey());
            for (String nome : java.util.List.of("idle", "walk")) {
                assertTrue(animacoes.has(nome), e.getKey() + ": " + nome);
            }
            for (String nome : e.getValue()) {
                assertTrue(animacoes.has(nome), e.getKey() + ": " + nome);
            }
            String caminho = "/data/vaporescama/monstro/" + e.getKey() + ".json";
            try (var leitor = new InputStreamReader(AnimacoesTest.class.getResourceAsStream(caminho), StandardCharsets.UTF_8)) {
                for (String ataque : JsonParser.parseReader(leitor).getAsJsonObject().getAsJsonObject("ataques").keySet()) {
                    assertTrue(e.getValue().contains("attack." + ataque), e.getKey() + ": ataque '" + ataque + "' fora dos disparáveis");
                }
            }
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
