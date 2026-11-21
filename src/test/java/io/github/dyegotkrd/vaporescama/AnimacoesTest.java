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
        java.util.Map<String, java.util.List<String>> mobs = java.util.Map.ofEntries(
                java.util.Map.entry(io.github.dyegotkrd.vaporescama.entidade.AranhaCaldeira.ID, io.github.dyegotkrd.vaporescama.entidade.AranhaCaldeira.DISPARAVEIS),
                java.util.Map.entry(io.github.dyegotkrd.vaporescama.entidade.Colosso.ID, io.github.dyegotkrd.vaporescama.entidade.Colosso.DISPARAVEIS), // PLAN-0033
                java.util.Map.entry(io.github.dyegotkrd.vaporescama.entidade.ToupeiraBroca.ID, io.github.dyegotkrd.vaporescama.entidade.ToupeiraBroca.DISPARAVEIS), // PLAN-0036
                java.util.Map.entry(io.github.dyegotkrd.vaporescama.entidade.Leviata.ID, io.github.dyegotkrd.vaporescama.entidade.Leviata.DISPARAVEIS),
                java.util.Map.entry(io.github.dyegotkrd.vaporescama.entidade.VespaRainha.ID, io.github.dyegotkrd.vaporescama.entidade.VespaRainha.DISPARAVEIS), // PLAN-0035
                java.util.Map.entry(io.github.dyegotkrd.vaporescama.entidade.SoldadoAutomato.ID, io.github.dyegotkrd.vaporescama.entidade.SoldadoAutomato.DISPARAVEIS),
                java.util.Map.entry(io.github.dyegotkrd.vaporescama.entidade.BesouroCouracado.ID, io.github.dyegotkrd.vaporescama.entidade.BesouroCouracado.DISPARAVEIS),
                java.util.Map.entry(io.github.dyegotkrd.vaporescama.entidade.LagartoDeFuligem.ID, io.github.dyegotkrd.vaporescama.entidade.LagartoDeFuligem.DISPARAVEIS),
                java.util.Map.entry(io.github.dyegotkrd.vaporescama.entidade.CaoMecanico.ID, io.github.dyegotkrd.vaporescama.entidade.CaoMecanico.DISPARAVEIS),
                java.util.Map.entry(io.github.dyegotkrd.vaporescama.entidade.AveDeFole.ID, io.github.dyegotkrd.vaporescama.entidade.AveDeFole.DISPARAVEIS),
                // Tier 2 (PLAN-0028)
                java.util.Map.entry(io.github.dyegotkrd.vaporescama.entidade.TecelaoDeCabos.ID, io.github.dyegotkrd.vaporescama.entidade.TecelaoDeCabos.DISPARAVEIS),
                java.util.Map.entry(io.github.dyegotkrd.vaporescama.entidade.OperarioDeForja.ID, io.github.dyegotkrd.vaporescama.entidade.OperarioDeForja.DISPARAVEIS),
                java.util.Map.entry(io.github.dyegotkrd.vaporescama.entidade.AtiradorDeRebites.ID, io.github.dyegotkrd.vaporescama.entidade.AtiradorDeRebites.DISPARAVEIS),
                java.util.Map.entry(io.github.dyegotkrd.vaporescama.entidade.ZangaoDeLatao.ID, io.github.dyegotkrd.vaporescama.entidade.ZangaoDeLatao.DISPARAVEIS),
                java.util.Map.entry(io.github.dyegotkrd.vaporescama.entidade.VermeBroca.ID, java.util.List.copyOf(new java.util.ArrayList<String>() {{
                    addAll(io.github.dyegotkrd.vaporescama.entidade.VermeBroca.DISPARAVEIS);
                    add("idle_enterrado"); // as animações de fundo do verme enterrado (VermeBroca.base)
                    add("walk_enterrado");
                }})),
                java.util.Map.entry(io.github.dyegotkrd.vaporescama.entidade.SapoAlambique.ID, io.github.dyegotkrd.vaporescama.entidade.SapoAlambique.DISPARAVEIS),
                java.util.Map.entry(io.github.dyegotkrd.vaporescama.entidade.PiranhaDeRebite.ID, io.github.dyegotkrd.vaporescama.entidade.PiranhaDeRebite.DISPARAVEIS),
                java.util.Map.entry(io.github.dyegotkrd.vaporescama.entidade.EnguiaDeBobina.ID, io.github.dyegotkrd.vaporescama.entidade.EnguiaDeBobina.DISPARAVEIS),
                java.util.Map.entry(io.github.dyegotkrd.vaporescama.entidade.SanguessugaDeFole.ID, io.github.dyegotkrd.vaporescama.entidade.SanguessugaDeFole.DISPARAVEIS),
                java.util.Map.entry(io.github.dyegotkrd.vaporescama.entidade.CaranguejoEscafandro.ID, io.github.dyegotkrd.vaporescama.entidade.CaranguejoEscafandro.DISPARAVEIS));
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
