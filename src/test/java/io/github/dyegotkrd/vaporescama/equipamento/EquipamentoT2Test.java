package io.github.dyegotkrd.vaporescama.equipamento;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/** Equipamento do tier 2 (PLAN-0031): campos novos de parte, números do montante e da marreta e o esquema dos drops. */
class EquipamentoT2Test {
    private static DataResult<ParteArma> parte(String json) {
        return ParteArma.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    private static void erro(DataResult<?> r, String trecho) {
        assertTrue(r.isError(), "devia dar erro: " + trecho);
        String m = r.error().orElseThrow().message();
        assertTrue(m.contains(trecho), m);
    }

    private static JsonObject valores(String arquivo) throws Exception {
        var r = EquipamentoT2Test.class.getResourceAsStream("/data/vaporescama/data_maps/item/" + arquivo);
        assertNotNull(r, arquivo);
        try (var leitor = new InputStreamReader(r, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(leitor).getAsJsonObject().getAsJsonObject("values");
        }
    }

    private static Map<String, ParteArma> partes() throws Exception {
        Map<String, ParteArma> r = new HashMap<>();
        valores("parte_arma.json").entrySet().forEach(e -> r.put(e.getKey(), ParteArma.CODEC.parse(JsonOps.INSTANCE, e.getValue()).getOrThrow()));
        return r;
    }

    @Test
    void tipoDeParteDesconhecidoRecusado() {
        erro(parte("{\"parte\": \"lanca\"}"), "campo 'parte'");
        assertEquals(ParteArma.Tipo.GUARDA, parte("{\"parte\": \"guarda\"}").getOrThrow().parte());
        assertEquals(ParteArma.Tipo.POMO, parte("{\"parte\": \"pomo\"}").getOrThrow().parte());
    }

    @Test
    void reparoSoNoChassi() {
        erro(parte("{\"parte\": \"empunhadura\", \"reparo\": {\"tag\": \"c:ingots/iron\"}}"), "campo 'reparo' só vale no chassi");
        erro(parte("{\"parte\": \"cabeca\", \"golpe\": \"lamina\", \"corte\": 1, \"reparo\": {\"item\": \"minecraft:iron_ingot\"}}"),
                "campo 'reparo' só vale no chassi");
        assertTrue(parte("{\"parte\": \"chassi\", \"reparo\": {\"tag\": \"c:ingots/iron\"}}").getOrThrow().reparo().isPresent());
        assertTrue(parte("{\"parte\": \"chassi\", \"reparo\": {\"item\": \"minecraft:iron_ingot\"}}").getOrThrow().reparo().isPresent());
        assertTrue(parte("{\"parte\": \"chassi\"}").getOrThrow().reparo().isEmpty());
        erro(parte("{\"parte\": \"chassi\", \"encaixes\": 17}"), "campo 'encaixes'");
    }

    /** Encaixes da arma montada: os das partes somam aos do item; parte sem o campo vale 0 e não cria o número. */
    @Test
    void encaixesSomamDasPartes() {
        var cabeca = parte("{\"parte\": \"cabeca\", \"golpe\": \"lamina\", \"corte\": 2}").getOrThrow();
        var chassi = parte("{\"parte\": \"chassi\", \"encaixes\": 1}").getOrThrow();
        var pomo = parte("{\"parte\": \"pomo\", \"encaixes\": 2}").getOrThrow();
        assertEquals(0, cabeca.encaixes(), "sem o campo, 0");
        assertEquals(3, ParteArma.somar(List.of(cabeca, chassi, pomo)).encaixes());
        assertEquals(Optional.of(4), Equipamento.encaixes(Optional.of(1), 3), "item 1 + partes 3");
        assertEquals(Optional.of(1), Equipamento.encaixes(Optional.of(1), 0), "partes do tier 1: o do item");
        assertEquals(Optional.empty(), Equipamento.encaixes(Optional.empty(), 0), "nenhum: continua sem");
        assertEquals(Optional.of(16), Equipamento.encaixes(Optional.of(15), 3), "teto do codec");
    }

    private static double dps(ParteArma.Soma s, double maisDano, double maisVelocidade) {
        return (s.dano() + maisDano) * (s.velocidadeAtaque() + maisVelocidade);
    }

    /**
     * As contas da seção 3 do plano, nos arquivos do mod: montante de chifre e prata lunar 17,1 (19,0 engraxado e
     * dentado, +21% sobre o melhor do tier 1, 15,7); marreta de ponta de cauda 12,8 (14,7 com os dois); com a cabeça T2
     * da faixa-guia (dano 10 e 11) o montante fica em 22–24. Imprime a tabela.
     */
    @Test
    void numerosDasArmasDoTier2() throws Exception {
        Map<String, ParteArma> p = partes();
        JsonObject reforcos = valores("reforco.json");
        double engraxada = Reforco.CODEC.parse(JsonOps.INSTANCE, reforcos.get("vaporescama:oleo_de_caldrax")).getOrThrow().arma().orElseThrow().velocidadeAtaque();
        double dentada = Reforco.CODEC.parse(JsonOps.INSTANCE, reforcos.get("vaporescama:mandibula_mecanica")).getOrThrow().arma().orElseThrow().dano();
        ParteArma guarda = p.get("vaporescama:guarda_de_prata_lunar"), chassi = p.get("vaporescama:chassi_de_prata_lunar"),
                empunhadura = p.get("vaporescama:empunhadura_de_prata_lunar"), pomo = p.get("vaporescama:pomo_de_prata_lunar");
        double tier1 = dps(ParteArma.somar(List.of(p.get("vaporescama:chifre_incandescente"), p.get("vaporescama:chassi_engrenado"),
                p.get("vaporescama:empunhadura_de_oricalco"))), 0, engraxada);
        ParteArma.Soma montante = ParteArma.somar(List.of(p.get("vaporescama:chifre_incandescente"), guarda, chassi, empunhadura, pomo));
        ParteArma.Soma marreta = ParteArma.somar(List.of(p.get("vaporescama:ponta_de_cauda"), chassi, empunhadura, pomo));
        StringBuilder t = new StringBuilder(String.format(java.util.Locale.ROOT, "melhor do tier 1: %.2f%n", tier1));
        t.append(String.format(java.util.Locale.ROOT, "montante: %.1f / %.2f = %.2f; com os dois reforços %.2f%n", montante.dano(),
                montante.velocidadeAtaque(), dps(montante, 0, 0), dps(montante, dentada, engraxada)));
        t.append(String.format(java.util.Locale.ROOT, "marreta: %.1f / %.2f = %.2f; com os dois reforços %.2f%n", marreta.dano(),
                marreta.velocidadeAtaque(), dps(marreta, 0, 0), dps(marreta, dentada, engraxada)));
        assertEquals(15.7, tier1, 0.05, "melhor do tier 1");
        assertEquals(17.1, dps(montante, 0, 0), 0.05, "montante de chifre e prata lunar");
        assertEquals(19.0, dps(montante, dentada, engraxada), 0.05, "montante engraxado e dentado");
        assertEquals(12.8, dps(marreta, 0, 0), 0.05, "marreta de ponta de cauda e prata lunar");
        assertEquals(14.7, dps(marreta, dentada, engraxada), 0.05, "marreta engraxada e dentada");
        assertEquals(2, chassi.encaixes() + 1, "montante com chassi de prata lunar: 2 encaixes (o do item e o do chassi)");
        for (double dano : new double[]{10, 11}) {
            var cabecaT2 = new ParteArma(ParteArma.Tipo.CABECA, Optional.of(ArmaMontadaTipo.Golpe.LAMINA), Optional.of(3), dano, 1.0, 400, Habilidades.NENHUMA);
            double d = dps(ParteArma.somar(List.of(cabecaT2, guarda, chassi, empunhadura, pomo)), dentada, engraxada);
            t.append(String.format(java.util.Locale.ROOT, "montante com cabeça T2 de dano %.0f: %.2f%n", dano, d));
            assertTrue(d >= 22 - 0.05 && d <= 24 + 0.05, "cabeça T2 de dano " + dano + ": " + d + " fora de 22–24");
        }
        System.out.println(t);
    }

    /**
     * Esquema dos drops (seção 3 do plano), sobre os JSON do mod: nenhum item é parte e reforço ao mesmo tempo (o modo da
     * bancada ficaria ambíguo); toda cabeça corta até 3; nenhuma arma montável passa de 2,0 de velocidade, nem com os
     * reforços de velocidade que cabem nos encaixes dela (acima de 2,0 não conta: armadilha do repo).
     */
    @Test
    void esquemaDosDrops() throws Exception {
        Map<String, ParteArma> p = partes();
        JsonObject reforcos = valores("reforco.json");
        for (String item : reforcos.keySet()) {
            assertFalse(p.containsKey(item), item + " é parte e reforço");
        }
        p.forEach((item, parte) -> parte.corte().ifPresent(c -> assertTrue(c <= 3, item + ": corte " + c + " acima de 3")));
        List<Double> velocidades = new ArrayList<>();
        for (var e : reforcos.entrySet()) {
            Reforco.CODEC.parse(JsonOps.INSTANCE, e.getValue()).getOrThrow().arma().map(Reforco.Lado::velocidadeAtaque)
                    .filter(v -> v > 0).ifPresent(velocidades::add);
        }
        velocidades.sort(Comparator.reverseOrder());
        JsonObject equipamento = valores("equipamento.json");
        int combinacoes = 0;
        for (var e : valores("arma_montada.json").entrySet()) {
            ArmaMontadaTipo tipo = ArmaMontadaTipo.CODEC.parse(JsonOps.INSTANCE, e.getValue()).getOrThrow();
            int doItem = equipamento.has(e.getKey()) ? Equipamento.CODEC.parse(JsonOps.INSTANCE, equipamento.get(e.getKey()))
                    .getOrThrow().encaixes().orElse(0) : 0;
            List<List<ParteArma>> combos = new ArrayList<>(List.of(List.of()));
            for (ParteArma.Tipo t : tipo.partes()) {
                List<List<ParteArma>> mais = new ArrayList<>();
                for (List<ParteArma> c : combos) {
                    p.values().stream().filter(x -> x.parte() == t && x.golpe().map(g -> g == tipo.golpe()).orElse(true)).forEach(x -> {
                        List<ParteArma> n = new ArrayList<>(c);
                        n.add(x);
                        mais.add(n);
                    });
                }
                combos = mais;
            }
            for (List<ParteArma> c : combos) {
                ParteArma.Soma s = ParteArma.somar(c);
                int encaixes = Equipamento.encaixes(Optional.of(doItem), s.encaixes()).orElse(0);
                double v = s.velocidadeAtaque() + velocidades.stream().limit(encaixes).mapToDouble(Double::doubleValue).sum();
                assertTrue(v <= 2.0 + 1e-9, e.getKey() + " " + c + ": velocidade " + v + " passa de 2,0");
                combinacoes++;
            }
        }
        assertTrue(combinacoes > 0, "nenhuma arma montável: o teste não prova nada");
    }
}
