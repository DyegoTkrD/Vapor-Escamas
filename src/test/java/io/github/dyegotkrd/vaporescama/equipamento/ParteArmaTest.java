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

    static JsonObject valores(String arquivo) throws Exception {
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

    private static final String[] CHASSIS = {"vaporescama:chassi", "vaporescama:chassi_de_oricalco", "vaporescama:chassi_engrenado"};
    private static final String[] EMPUNHADURAS = {"minecraft:stick", "vaporescama:empunhadura_de_oricalco", "vaporescama:empunhadura_de_mola"};

    /** O maior DPS de lâmina montada dos arquivos do mod (chifre, qualquer chassi e empunhadura, engraxada): a régua das armas de fogo (PLAN-0032). */
    static double melhorDpsLamina() throws Exception {
        JsonObject partes = valores("parte_arma.json");
        double engraxada = Reforco.CODEC.parse(JsonOps.INSTANCE, valores("reforco.json").get("vaporescama:oleo_de_caldrax")).getOrThrow()
                .arma().orElseThrow().velocidadeAtaque();
        double melhor = 0;
        for (String c : CHASSIS) for (String e : EMPUNHADURAS) {
            ParteArma.Soma l = ParteArma.somar(List.of(parte(partes, "vaporescama:chifre_incandescente"), parte(partes, c), parte(partes, e)));
            melhor = Math.max(melhor, l.dano() * Math.min(2.0, l.velocidadeAtaque() + engraxada));
        }
        return melhor;
    }

    private static ParteArma parte(JsonObject partes, String item) {
        return ParteArma.CODEC.parse(JsonOps.INSTANCE, partes.get(item)).getOrThrow();
    }

    /**
     * Revisão da rodada 1 (números nos arquivos do mod): lâmina básica 9 a 1,6 e martelo básico 12 a 1,0; nenhuma
     * combinação de chassi, empunhadura e engraxada passa de 2,0 de velocidade; com as mesmas partes, o martelo tem
     * DPS abaixo da lâmina. Imprime a tabela do log.
     */
    @Test
    void numerosDasArmasDoTier1() throws Exception {
        JsonObject partes = valores("parte_arma.json");
        double engraxada = Reforco.CODEC.parse(JsonOps.INSTANCE, valores("reforco.json").get("vaporescama:oleo_de_caldrax")).getOrThrow()
                .arma().orElseThrow().velocidadeAtaque();
        StringBuilder tabela = new StringBuilder("| chassi | empunhadura | engraxada | lâmina | DPS | martelo | DPS |\n");
        for (String c : CHASSIS) for (String e : EMPUNHADURAS) for (boolean g : new boolean[]{false, true}) {
            ParteArma.Soma l = ParteArma.somar(List.of(parte(partes, "vaporescama:chifre_incandescente"), parte(partes, c), parte(partes, e)));
            ParteArma.Soma m = ParteArma.somar(List.of(parte(partes, "vaporescama:ponta_de_cauda"), parte(partes, c), parte(partes, e)));
            double vl = l.velocidadeAtaque() + (g ? engraxada : 0), vm = m.velocidadeAtaque() + (g ? engraxada : 0);
            String caso = c + " + " + e + (g ? " engraxada" : "");
            assertTrue(vl <= 2.0 + 1e-9 && vm <= 2.0 + 1e-9, caso + ": velocidade " + vl + " / " + vm + " passa de 2,0");
            assertTrue(m.dano() * vm < l.dano() * vl, caso + ": martelo " + m.dano() * vm + " de DPS, lâmina " + l.dano() * vl);
            // Relato do Dyego (2026-11-15): a lâmina engraxada mais forte passava de 20 de DPS contra o Caldrax; teto ~16 (netherite 12,8).
            assertTrue(l.dano() * vl <= 16 + 1e-9, caso + ": lâmina com " + l.dano() * vl + " de DPS passa de 16");
            tabela.append(String.format(java.util.Locale.ROOT, "| %s | %s | %s | %.1f / %.1f | %.2f | %.1f / %.1f | %.2f |%n",
                    c, e, g ? "sim" : "não", l.dano(), vl, l.dano() * vl, m.dano(), vm, m.dano() * vm));
        }
        System.out.println(tabela);
        ParteArma.Soma basica = ParteArma.somar(List.of(parte(partes, "vaporescama:chifre_incandescente"), parte(partes, CHASSIS[0]), parte(partes, EMPUNHADURAS[0])));
        ParteArma.Soma martelo = ParteArma.somar(List.of(parte(partes, "vaporescama:ponta_de_cauda"), parte(partes, CHASSIS[0]), parte(partes, EMPUNHADURAS[0])));
        assertEquals(9, basica.dano(), 1e-9, "dano da lâmina básica");
        assertEquals(1.6, basica.velocidadeAtaque(), 1e-9, "velocidade da lâmina básica");
        assertEquals(12, martelo.dano(), 1e-9, "dano do martelo básico");
        assertEquals(1.0, martelo.velocidadeAtaque(), 1e-9, "velocidade do martelo básico");
    }

    /** O maior DPS de lâmina do tier 1 (mesma combinação da tabela de {@link #numerosDasArmasDoTier1}). */
    private static double melhorLamina() throws Exception {
        JsonObject partes = valores("parte_arma.json");
        double engraxada = Reforco.CODEC.parse(JsonOps.INSTANCE, valores("reforco.json").get("vaporescama:oleo_de_caldrax")).getOrThrow()
                .arma().orElseThrow().velocidadeAtaque();
        double melhor = 0;
        for (String c : new String[]{"vaporescama:chassi", "vaporescama:chassi_de_oricalco", "vaporescama:chassi_engrenado"})
            for (String e : new String[]{"minecraft:stick", "vaporescama:empunhadura_de_oricalco", "vaporescama:empunhadura_de_mola"}) {
                ParteArma.Soma l = ParteArma.somar(List.of(parte(partes, "vaporescama:chifre_incandescente"), parte(partes, c), parte(partes, e)));
                melhor = Math.max(melhor, l.dano() * (l.velocidadeAtaque() + engraxada));
            }
        return melhor;
    }

    private static JsonObject recurso(String caminho) throws Exception {
        var r = ParteArmaTest.class.getResourceAsStream("/data/vaporescama/" + caminho);
        assertNotNull(r, caminho);
        try (var leitor = new InputStreamReader(r, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(leitor).getAsJsonObject();
        }
    }

    /**
     * Torreta (PLAN-0040, "Números da torreta"): DPS de uma torreta × o maior degrau de {@code torretas} ≤ metade da
     * melhor lâmina (a régua do PLAN-0032 para arma de fogo), e o alcance abaixo do menor {@code longe_distancia} dos
     * chefões (a torreta não alcança o chefão que o jogador deixou longe).
     */
    @Test
    void torretaNaoPassaDaMetadeDaMelhorLamina() throws Exception {
        JsonObject t = recurso("maquina/torreta_de_rebites.json");
        double dps = t.get("dano").getAsDouble() * 20 / t.get("intervalo").getAsDouble();
        int degrau = 0;
        for (String classe : new String[]{"cacador", "engenheiro"}) {
            JsonObject perks = recurso("rpg/classe/" + classe + ".json").getAsJsonObject("perks");
            if (perks.has("torretas")) {
                for (var e : perks.getAsJsonObject("torretas").entrySet()) {
                    degrau = Math.max(degrau, e.getValue().getAsInt());
                }
            }
        }
        degrau = Math.max(degrau, 2); // até o PLAN-0038 escrever o degrau 17 → 2 no engenheiro.json, vale o do plano
        double lamina = melhorLamina();
        assertTrue(dps * degrau <= lamina / 2 + 1e-9, "torretas: " + degrau + " × " + dps + " de DPS passa da metade da melhor lâmina (" + lamina + ")");
        double alcance = t.get("alcance").getAsDouble(), longe = Double.MAX_VALUE;
        for (String m : new String[]{"caldrax", "aranha_caldeira"}) {
            longe = Math.min(longe, recurso("monstro/" + m + ".json").get("longe_distancia").getAsDouble());
        }
        assertTrue(alcance < longe, "alcance da torreta " + alcance + " não fica abaixo do longe_distancia " + longe);
    }

    /** O drone-chamariz (PLAN-0040): recarga menor que a duração e chefão distraído mais que mob dizem o campo; o do mod carrega. */
    @Test
    void chamarizRecusaRecargaCurtaEChefeMaisDistraido() throws Exception {
        assertTrue(Chamariz.CODEC.parse(JsonOps.INSTANCE, valores("chamariz.json").get("vaporescama:drone_chamariz")).isSuccess());
        erro(ler(Chamariz.CODEC, "{\"distracao\": 80, \"distracao_chefe\": 40, \"imunidade\": 200, \"raio\": 12, "
                + "\"alcance_lancamento\": 12, \"duracao\": 80, \"recarga\": 79}"), "campo 'recarga' precisa ser ≥ duracao");
        erro(ler(Chamariz.CODEC, "{\"distracao\": 80, \"distracao_chefe\": 81, \"imunidade\": 200, \"raio\": 12, "
                + "\"alcance_lancamento\": 12, \"duracao\": 80, \"recarga\": 300}"), "campo 'distracao_chefe' precisa ser ≤ distracao");
        erro(ler(Chamariz.CODEC, "{\"distracao\": 80, \"distracao_chefe\": 40, \"imunidade\": 200, \"raio\": 0, "
                + "\"alcance_lancamento\": 12, \"duracao\": 80, \"recarga\": 300}"), "campo 'raio'");
    }

    private static <T> void idaEVolta(Codec<T> codec, String arquivo) throws Exception {
        for (var e : valores(arquivo).entrySet()) {
            T lido = codec.parse(JsonOps.INSTANCE, e.getValue()).getOrThrow(m -> new AssertionError(e.getKey() + ": " + m));
            var nbt = codec.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, lido).getOrThrow(m -> new AssertionError(e.getKey() + " (gravar): " + m));
            T volta = codec.parse(net.minecraft.nbt.NbtOps.INSTANCE, nbt).getOrThrow(m -> new AssertionError(e.getKey() + " (ler " + nbt + "): " + m));
            assertEquals(lido, volta, arquivo + " " + e.getKey() + " pelo NBT: " + nbt);
        }
    }

    /**
     * Revisão rodada 1: os data maps sincronizados vão ao cliente pelo codec em NBT; cada entrada dos arquivos do mod
     * vai e volta igual (habilidades por PASSTHROUGH, campo estrito, opcionais).
     */
    @Test
    void dataMapsVaoEVoltamPeloNbt() throws Exception {
        idaEVolta(ParteArma.CODEC, "parte_arma.json");
        idaEVolta(ArmaMontadaTipo.CODEC, "arma_montada.json");
        idaEVolta(Reforco.CODEC, "reforco.json");
        idaEVolta(Equipamento.CODEC, "equipamento.json");
    }
}
