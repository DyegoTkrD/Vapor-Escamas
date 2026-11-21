package io.github.dyegotkrd.vaporescama.equipamento;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/** Data map {@code vaporescama:arma_de_fogo} (PLAN-0032): erro por campo, o arquivo do mod e a régua contra a lâmina e o "alvo longe". */
class ArmaDeFogoTest {
    private static final String BOA = "{\"corte\": 1, \"alcance\": 12, \"recarga\": 30, \"intervalo\": 10, \"tombo\": 0.5,"
            + " \"municoes\": [{\"consome\": [\"minecraft:gunpowder\"], \"dano\": 9}], \"cargas\": 2, \"marca\": 100}";

    private static DataResult<ArmaDeFogoTipo> ler(String json) {
        return ArmaDeFogoTipo.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    private static String com(String campo, String valor) {
        JsonObject j = JsonParser.parseString(BOA).getAsJsonObject();
        j.add(campo, JsonParser.parseString(valor));
        return j.toString();
    }

    private static void erro(String json, String trecho) {
        var r = ler(json);
        assertTrue(r.isError(), "aceitou: " + json);
        assertTrue(r.error().orElseThrow().message().contains(trecho), r.error().orElseThrow().message());
    }

    @Test
    void campoErradoDizOCampo() {
        assertTrue(ler(BOA).isSuccess(), () -> ler(BOA).error().orElseThrow().message());
        erro(com("tombo", "2"), "campo 'tombo' fora de 0 a 1");
        erro(com("tombo", "-0.1"), "campo 'tombo' fora de 0 a 1");
        erro(com("corte", "\"dois\""), "campo 'corte'");
        erro(com("alcance", "0"), "campo 'alcance'");
        erro(com("recarga", "0"), "campo 'recarga'");
        erro(com("intervalo", "-1"), "campo 'intervalo'");
        erro(com("municoes", "[]"), "campo 'municoes'");
        erro(com("municoes", "[{\"consome\": [], \"dano\": 9}]"), "campo 'consome'");
        erro(com("municoes", "[{\"consome\": [\"a:b\", \"c:d\", \"e:f\", \"g:h\"], \"dano\": 9}]"), "campo 'consome'");
        erro(com("municoes", "[{\"consome\": [\"vaporescama:nao_existe\"], \"dano\": 9}]"), "campo 'consome'");
        erro(com("municoes", "[{\"consome\": [\"minecraft:gunpowder\"], \"dano\": 0}]"), "campo 'dano'");
        erro(com("cargas", "3"), "campo 'cargas'"); // PLAN-0038: a segunda carga guarda no máximo dois tiros
        erro(com("cargas", "0"), "campo 'cargas'");
        erro(com("marca", "-1"), "campo 'marca'");
    }

    static JsonObject valores() throws Exception {
        var r = ArmaDeFogoTest.class.getResourceAsStream("/data/vaporescama/data_maps/item/arma_de_fogo.json");
        assertNotNull(r);
        try (var leitor = new InputStreamReader(r, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(leitor).getAsJsonObject().getAsJsonObject("values");
        }
    }

    /** O arquivo do mod carrega (data map com erro é pulado inteiro pelo NeoForge: o erro morre aqui) e vai e volta pelo NBT. */
    @Test
    void arquivoDoModCarrega() throws Exception {
        var v = valores();
        assertEquals(java.util.Set.of("vaporescama:pistola_de_pederneira", "vaporescama:mosquete_a_vapor"), v.keySet());
        for (var e : v.entrySet()) {
            var t = ArmaDeFogoTipo.CODEC.parse(JsonOps.INSTANCE, e.getValue()).getOrThrow(m -> new AssertionError(e.getKey() + ": " + m));
            var nbt = ArmaDeFogoTipo.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, t).getOrThrow();
            assertEquals(t, ArmaDeFogoTipo.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, nbt).getOrThrow(), e.getKey() + " pelo NBT");
        }
    }

    /** O menor {@code longe_distancia} dos monstros que o declaram. */
    private static double menorLonge() throws Exception {
        double menor = Double.MAX_VALUE;
        var pasta = java.nio.file.Path.of(ArmaDeFogoTest.class.getResource("/data/vaporescama/monstro").toURI());
        try (var arquivos = java.nio.file.Files.list(pasta)) {
            for (var a : arquivos.toList()) {
                JsonObject j = JsonParser.parseString(java.nio.file.Files.readString(a)).getAsJsonObject();
                if (j.has("longe_distancia")) {
                    menor = Math.min(menor, j.get("longe_distancia").getAsDouble());
                }
            }
        }
        assertTrue(menor < Double.MAX_VALUE, "nenhum monstro com longe_distancia: o teste não prova nada");
        return menor;
    }

    /**
     * A régua (PLAN-0032): nenhuma arma de fogo passa de metade do dano por segundo da melhor lâmina montada (ciclo =
     * intervalo + recarga), e nenhum alcance chega ao menor {@code longe_distancia}: quem atira está sempre onde o
     * chefão responde. Imprime a tabela do log.
     */
    @Test
    void numerosDasArmasDeFogo() throws Exception {
        double lamina = ParteArmaTest.melhorDpsLamina(), longe = menorLonge();
        StringBuilder tabela = new StringBuilder(String.format(Locale.ROOT, "lâmina: %.2f de DPS; menor longe_distancia: %.0f%n", lamina, longe));
        tabela.append("| arma | dano | ciclo (s) | DPS | % da lâmina | alcance |\n");
        for (var e : valores().entrySet()) {
            var t = ArmaDeFogoTipo.CODEC.parse(JsonOps.INSTANCE, e.getValue()).getOrThrow();
            double ciclo = (t.intervalo() + t.recarga()) / 20.0, dps = t.danoMaximo() / ciclo;
            tabela.append(String.format(Locale.ROOT, "| %s | %.0f | %.2f | %.2f | %.0f%% | %.0f |%n", e.getKey(), t.danoMaximo(), ciclo, dps,
                    100 * dps / lamina, t.alcance()));
            assertTrue(dps <= lamina / 2 + 1e-9, e.getKey() + ": " + dps + " de DPS passa de metade da lâmina (" + lamina + ")");
            assertTrue(t.alcance() < longe, e.getKey() + ": alcance " + t.alcance() + " chega ao longe_distancia " + longe);
        }
        System.out.println(tabela);
    }
}
