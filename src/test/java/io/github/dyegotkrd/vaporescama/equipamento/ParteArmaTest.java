package io.github.dyegotkrd.vaporescama.equipamento;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/** Data maps de parte e de tipo de arma, habilidades e a soma das partes (PLAN-0009, Fase 2). */
class ParteArmaTest {
    private static <T> DataResult<T> ler(Codec<T> codec, String json) {
        return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    private static void erro(DataResult<?> r, String trecho) {
        assertTrue(r.isError(), "devia dar erro: " + trecho);
        String m = r.error().orElseThrow().message();
        assertTrue(m.contains(trecho), m);
    }

    @Test
    void cabecaSemCorteOuGolpeDizOCampo() {
        erro(ler(ParteArma.CODEC, "{\"parte\": \"cabeca\", \"golpe\": \"lamina\"}"), "campo 'corte' faltando");
        erro(ler(ParteArma.CODEC, "{\"parte\": \"cabeca\", \"corte\": 2}"), "campo 'golpe' faltando");
    }

    @Test
    void golpeOuCorteForaDaCabecaDaErro() {
        erro(ler(ParteArma.CODEC, "{\"parte\": \"chassi\", \"golpe\": \"lamina\"}"), "campo 'golpe' só vale na cabeça");
        erro(ler(ParteArma.CODEC, "{\"parte\": \"empunhadura\", \"corte\": 1}"), "campo 'corte' só vale na cabeça");
        erro(ler(ParteArma.CODEC, "{\"parte\": \"chassi\", \"dano\": \"um\"}"), "campo 'dano'");
        assertTrue(ler(ParteArma.CODEC, "{\"parte\": \"chassi\", \"dano\": -1}").isSuccess(), "negativo fora da cabeça vale");
    }

    @Test
    void tipoDeArmaPrecisaDeUmaCabecaEDe2A5Partes() {
        erro(ler(ArmaMontadaTipo.CODEC, "{\"golpe\": \"lamina\", \"partes\": [\"chassi\", \"empunhadura\"]}"), "exatamente uma cabeca");
        erro(ler(ArmaMontadaTipo.CODEC, "{\"golpe\": \"lamina\", \"partes\": [\"cabeca\", \"cabeca\", \"chassi\"]}"), "exatamente uma cabeca");
        erro(ler(ArmaMontadaTipo.CODEC, "{\"golpe\": \"lamina\", \"partes\": [\"cabeca\", \"chassi\", \"chassi\", \"chassi\", \"empunhadura\", \"empunhadura\"]}"),
                "2 a 5 partes (tem 6)");
        erro(ler(ArmaMontadaTipo.CODEC, "{\"golpe\": \"lamina\", \"partes\": [\"cabeca\"]}"), "2 a 5 partes (tem 1)");
        erro(ler(ArmaMontadaTipo.CODEC, "{\"golpe\": \"lança\", \"partes\": [\"cabeca\", \"chassi\"]}"), "campo 'golpe'");
        assertTrue(ler(ArmaMontadaTipo.CODEC, "{\"golpe\": \"martelo\", \"partes\": [\"cabeca\", \"chassi\", \"chassi\", \"empunhadura\", \"empunhadura\"]}").isSuccess());
    }

    @Test
    void habilidadeComNomeOuParametroErradoDizOCampo() {
        erro(ler(Habilidades.CODEC, "{\"incendiar\": {\"segundos\": \"x\"}}"), "campo 'incendiar.segundos'");
        erro(ler(Habilidades.CODEC, "{\"incendio\": {}}"), "campo 'incendio': habilidade desconhecida");
        erro(ler(Habilidades.CODEC, "{\"incendiar\": {}}"), "campo 'incendiar.segundos' faltando");
        erro(ler(Habilidades.CODEC, "{\"incendiar\": {\"segundos\": 1, \"dano\": 2}}"), "campo 'incendiar.dano': parâmetro desconhecido");
        erro(ler(Habilidades.CODEC, "{\"protecao_termica\": {\"reducao\": 2}}"), "campo 'protecao_termica.reducao' fora da faixa");
        // dentro do data map, o erro diz também o campo de fora
        erro(ler(ParteArma.CODEC, "{\"parte\": \"chassi\", \"habilidades\": {\"incendio\": {}}}"), "campo 'habilidades': campo 'incendio'");
        Habilidades f = ler(Habilidades.CODEC, "{\"folego\": {\"fator_custo\": 0.8}}").getOrThrow();
        assertEquals(1.0, f.valor("folego", "fator_regen"), 1e-9, "parâmetro opcional fica no padrão");
    }

    @Test
    void juntarSomaEFatorMultiplica() {
        Habilidades a = ler(Habilidades.CODEC, "{\"incendiar\": {\"segundos\": 2}, \"atordoar\": {\"fator\": 1.5}}").getOrThrow();
        Habilidades b = ler(Habilidades.CODEC, "{\"incendiar\": {\"segundos\": 3}, \"atordoar\": {\"fator\": 2}}").getOrThrow();
        Habilidades s = a.mais(b);
        assertEquals(5, s.valor("incendiar", "segundos"), 1e-9);
        assertEquals(3, s.valor("atordoar", "fator"), 1e-9);
        assertEquals(1, Habilidades.NENHUMA.valor("atordoar", "fator"), 1e-9, "fator ausente é neutro");
        assertEquals(0, Habilidades.NENHUMA.valor("incendiar", "segundos"), 1e-9);
    }

    private static ParteArma parte(ParteArma.Tipo t, Integer corte, double dano, double vel, int dur) {
        return new ParteArma(t, t == ParteArma.Tipo.CABECA ? Optional.of(ArmaMontadaTipo.Golpe.LAMINA) : Optional.empty(),
                Optional.ofNullable(corte), dano, vel, dur, Habilidades.NENHUMA);
    }

    @Test
    void somaUsaOCorteDaCabecaESomaORestoComTresECincoPartes() {
        var tres = ParteArma.somar(List.of(parte(ParteArma.Tipo.CABECA, 2, 6, 1.0, 200),
                parte(ParteArma.Tipo.CHASSI, null, 1, 0.4, 250), parte(ParteArma.Tipo.EMPUNHADURA, null, 0, 0.2, 50)));
        assertEquals(2, tres.corte(), "corte é o da cabeça, não a soma");
        assertEquals(7, tres.dano(), 1e-9);
        assertEquals(1.6, tres.velocidadeAtaque(), 1e-9);
        assertEquals(500, tres.durabilidade());
        var cinco = ParteArma.somar(List.of(parte(ParteArma.Tipo.CHASSI, null, 1, 0.1, 10), parte(ParteArma.Tipo.CABECA, 3, 5, 1, 100),
                parte(ParteArma.Tipo.CHASSI, null, 2, 0.1, 10), parte(ParteArma.Tipo.EMPUNHADURA, null, 0, 0.1, 10),
                parte(ParteArma.Tipo.EMPUNHADURA, null, -1, 0.1, 10)));
        assertEquals(3, cinco.corte());
        assertEquals(7, cinco.dano(), 1e-9);
        assertEquals(1.4, cinco.velocidadeAtaque(), 1e-9);
        assertEquals(140, cinco.durabilidade());
    }

    @Test
    void somaAplicaOsMinimos() {
        var s = ParteArma.somar(List.of(parte(ParteArma.Tipo.CABECA, 1, 1, 0.5, 5), parte(ParteArma.Tipo.CHASSI, null, -4, -2, -50)));
        assertEquals(0, s.dano(), 1e-9);
        assertTrue(s.velocidadeAtaque() > 0);
        assertEquals(1, s.durabilidade());
        assertEquals(0, ParteArma.somar(List.of(parte(ParteArma.Tipo.CHASSI, null, 1, 1, 1))).corte(), "sem cabeça, corte 0");
    }

    @Test
    void doisTiposComOMesmoGolpeEPartesSaoRepetidos() {
        var t = new ArmaMontadaTipo(ArmaMontadaTipo.Golpe.LAMINA, List.of(ParteArma.Tipo.CABECA, ParteArma.Tipo.CHASSI));
        var outro = new ArmaMontadaTipo(ArmaMontadaTipo.Golpe.MARTELO, List.of(ParteArma.Tipo.CABECA, ParteArma.Tipo.CHASSI));
        var a = ResourceKey.create(Registries.ITEM, ResourceLocation.parse("x:a"));
        var b = ResourceKey.create(Registries.ITEM, ResourceLocation.parse("x:b"));
        var c = ResourceKey.create(Registries.ITEM, ResourceLocation.parse("x:c"));
        assertEquals(Map.of(t, List.of(a, b)).keySet(), ArmaMontadaTipo.repetidos(new java.util.LinkedHashMap<>(Map.of(a, t, b, t, c, outro))).keySet());
        assertTrue(ArmaMontadaTipo.repetidos(Map.of(a, t, c, outro)).isEmpty());
    }

    private static JsonObject valores(String arquivo) throws Exception {
        var r = ParteArmaTest.class.getResourceAsStream("/data/vaporescama/data_maps/item/" + arquivo);
        assertNotNull(r, arquivo);
        try (var leitor = new InputStreamReader(r, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(leitor).getAsJsonObject().getAsJsonObject("values");
        }
    }

    /** Os arquivos do mod carregam (data map com erro é pulado inteiro pelo NeoForge: o erro morre aqui, no build). */
    @Test
    void arquivosDoModCarregam() throws Exception {
        for (var e : valores("parte_arma.json").entrySet()) {
            ParteArma.CODEC.parse(JsonOps.INSTANCE, e.getValue()).getOrThrow(m -> new AssertionError(e.getKey() + ": " + m));
        }
        for (var e : valores("arma_montada.json").entrySet()) {
            ArmaMontadaTipo.CODEC.parse(JsonOps.INSTANCE, e.getValue()).getOrThrow(m -> new AssertionError(e.getKey() + ": " + m));
        }
    }
}
