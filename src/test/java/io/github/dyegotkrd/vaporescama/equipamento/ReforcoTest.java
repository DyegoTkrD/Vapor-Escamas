package io.github.dyegotkrd.vaporescama.equipamento;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/** Data map de reforço e a regra de encaixe (PLAN-0009, Fase 4). */
class ReforcoTest {
    private static com.mojang.serialization.DataResult<Reforco> ler(String json) {
        return Reforco.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    private static void erro(String json, String trecho) {
        var r = ler(json);
        assertTrue(r.isError(), "devia dar erro: " + json);
        assertTrue(r.error().orElseThrow().message().contains(trecho), r.error().orElseThrow().message());
    }

    @Test
    void semNenhumLadoDaErro() {
        erro("{\"nome\": \"x\"}", "pelo menos um lado");
        erro("{\"arma\": {\"dano\": 1}}", "nome");
    }

    @Test
    void campoDesconhecidoDizONome() {
        erro("{\"nome\": \"x\", \"arma\": {\"velocidade\": 1}}", "campo 'velocidade' desconhecido");
        erro("{\"nome\": \"x\", \"arma\": {\"dano\": 1}, \"armas\": {}}", "campo 'armas' desconhecido");
        erro("{\"nome\": \"x\", \"armadura\": {\"habilidades\": {\"folego\": {\"fator_custo\": \"a\"}}}}", "campo 'folego.fator_custo'");
        assertTrue(ler("{\"nome\": \"x\", \"armadura\": {\"armadura\": 2}}").isSuccess());
    }

    @Test
    void arquivoDoModCarrega() throws Exception {
        var r = ReforcoTest.class.getResourceAsStream("/data/vaporescama/data_maps/item/reforco.json");
        assertNotNull(r);
        try (var leitor = new InputStreamReader(r, StandardCharsets.UTF_8)) {
            var valores = JsonParser.parseReader(leitor).getAsJsonObject().getAsJsonObject("values");
            assertFalse(valores.isEmpty());
            for (var e : valores.entrySet()) {
                Reforco.CODEC.parse(JsonOps.INSTANCE, e.getValue()).getOrThrow(m -> new AssertionError(e.getKey() + ": " + m));
            }
        }
    }

    @Test
    void regraDeEncaixe() {
        Holder<Item> oleo = Items.HONEY_BOTTLE.builtInRegistryHolder(), escama = Items.LEATHER.builtInRegistryHolder();
        var lado = Optional.of(new Reforco.Lado(0, 0.4, 0, 0, Habilidades.NENHUMA));
        assertTrue(Reforco.podeAjustar(1, List.of(), oleo, lado), "encaixe livre");
        assertFalse(Reforco.podeAjustar(1, List.of(escama), oleo, lado), "encaixe cheio");
        assertFalse(Reforco.podeAjustar(0, List.of(), oleo, lado), "item sem encaixe");
        assertFalse(Reforco.podeAjustar(2, List.of(oleo), oleo, lado), "reforço repetido");
        assertTrue(Reforco.podeAjustar(2, List.of(escama), oleo, lado), "segundo encaixe, outro reforço");
        assertFalse(Reforco.podeAjustar(1, List.of(), oleo, Optional.empty()), "material sem o lado do item");
    }
}
