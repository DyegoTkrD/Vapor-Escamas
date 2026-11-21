package io.github.dyegotkrd.vaporescama.vapor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DadosMaquinasTest {
    private static DadosMaquinas.Maquina ler(String maquina, String json) {
        return DadosMaquinas.ler(maquina, JsonParser.parseString(json));
    }

    private static JsonObject doMod(String maquina) throws Exception {
        // Pelo classpath: o diretório de trabalho do teste não é a raiz do projeto.
        var recurso = DadosMaquinasTest.class.getResourceAsStream("/data/vaporescama/maquina/" + maquina + ".json");
        assertTrue(recurso != null, maquina + ".json não está no classpath");
        return JsonParser.parseString(new String(recurso.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static void recusa(String maquina, JsonObject json, String inicio) {
        var erro = assertThrows(IllegalArgumentException.class, () -> DadosMaquinas.ler(maquina, json));
        assertTrue(erro.getMessage().startsWith(inicio), erro.getMessage());
    }

    @Test
    void todoArquivoDoModCarrega() throws Exception {
        for (String maquina : DadosMaquinas.LEITORES.keySet()) {
            DadosMaquinas.Maquina m = DadosMaquinas.ler(maquina, doMod(maquina));
            // o redutor (PLAN-0022) e o tanque de fluido (PLAN-0026) ficam fora da rede
            assertTrue(m.volume() > 0 || m instanceof DadosMaquinas.Redutor || m instanceof DadosMaquinas.TanqueFluido, maquina);
        }
    }

    @Test
    void campoFaltandoDizQualCampo() throws Exception {
        recusa("valvula", JsonParser.parseString("{\"volume\": 1, \"intervalo\": 5}").getAsJsonObject(), "campo 'limite' faltando");
        JsonObject t = doMod("triturador");
        t.add("consumoo", t.remove("consumo")); // erro de digitação no nome
        recusa("triturador", t, "campo 'consumo' faltando");
        JsonObject c = doMod("caldeira");
        c.getAsJsonObject("faixa").remove("estouro");
        recusa("caldeira", c, "campo 'faixa.estouro' faltando");
        JsonObject g = doMod("caldeira");
        g.remove("glandulas_estouro");
        recusa("caldeira", g, "campo 'glandulas_estouro' faltando");
    }

    @Test
    void faixaDeCadaCampo() throws Exception {
        JsonObject t = doMod("triturador");
        t.addProperty("duracao", 1.5);
        recusa("triturador", t, "campo 'duracao' precisa ser inteiro");
        JsonObject f = doMod("triturador");
        f.addProperty("fator_vazamento", 0.5);
        recusa("triturador", f, "campo 'fator_vazamento' fora da faixa");
        JsonObject b = doMod("conversor");
        b.addProperty("buffer_fe", 0);
        recusa("conversor", b, "campo 'buffer_fe' fora da faixa");
        JsonObject m = doMod("manometro");
        m.addProperty("escala", 0);
        recusa("manometro", m, "campo 'escala' precisa ser maior que 0");
        JsonObject mf = doMod("manometro");
        mf.addProperty("faixa_alta", mf.get("faixa_baixa").getAsDouble());
        recusa("manometro", mf, "campo 'faixa_alta' precisa ser maior que faixa_baixa");
        JsonObject v = doMod("fornalha_vapor");
        v.addProperty("fator_velocidade", 0);
        recusa("fornalha_vapor", v, "campo 'fator_velocidade' precisa ser maior que 0");
        JsonObject mo = doMod("montadora");
        mo.addProperty("fator_maximo", 0.5);
        recusa("montadora", mo, "campo 'fator_maximo' fora da faixa");
        JsonObject aj = doMod("bancada_ajuste");
        aj.addProperty("duracao", 0);
        recusa("bancada_ajuste", aj, "campo 'duracao' fora da faixa");
        JsonObject gn = doMod("caldeira");
        gn.addProperty("glandulas_estouro", -1);
        recusa("caldeira", gn, "campo 'glandulas_estouro' fora da faixa");
        JsonObject x = doMod("caldeira");
        x.getAsJsonObject("faixa").addProperty("minima", 10);
        recusa("caldeira", x, "campo 'faixa' precisa de mínima ≤ máxima ≤ estouro");
    }

    @Test
    void numeroNegativoOuTextoERecusado() {
        assertThrows(IllegalArgumentException.class, () -> ler("tubo", "{\"volume\": -1}"));
        assertThrows(IllegalArgumentException.class, () -> ler("tubo", "{\"volume\": \"um\"}"));
        assertEquals(1, ler("tubo", "{\"volume\": 1, \"teto\": 15, \"vazamento\": 0.05, \"ticks_estouro\": 100}").volume());
        var erro = assertThrows(IllegalArgumentException.class, () -> ler("tanque_vapor", "{\"volume\": -16}"));
        assertTrue(erro.getMessage().startsWith("campo 'volume' fora da faixa"), erro.getMessage());
    }

    @Test
    void arquivoQuebradoDepoisDeUmBomMantemOBom() throws Exception {
        var id = ResourceLocation.fromNamespaceAndPath("vaporescama", "triturador");
        DadosMaquinas dados = new DadosMaquinas();
        dados.apply(Map.of(id, doMod("triturador")), null, null);
        var bom = DadosMaquinas.de("triturador", DadosMaquinas.Triturador.class).orElseThrow();
        JsonObject quebrado = doMod("triturador");
        quebrado.addProperty("duracao", 1.5);
        dados.apply(Map.of(id, quebrado), null, null);
        assertSame(bom, DadosMaquinas.de("triturador").orElseThrow());
        DadosMaquinas.limpar();
        assertTrue(DadosMaquinas.de("triturador").isEmpty());
    }

    /** PLAN-0022: teto negativo e ticks_estouro zero dizem o campo; o dado anterior fica. */
    @Test
    void tuboComTetoQuebradoMantemOAnterior() throws Exception {
        JsonObject t = doMod("tubo");
        t.addProperty("teto", -1);
        recusa("tubo", t, "campo 'teto' fora da faixa");
        JsonObject z = doMod("tubo_reforcado");
        z.addProperty("ticks_estouro", 0);
        recusa("tubo_reforcado", z, "campo 'ticks_estouro' fora da faixa");
        JsonObject v = doMod("tubo");
        v.addProperty("vazamento", 1.5);
        recusa("tubo", v, "campo 'vazamento' fora da faixa");
        var id = ResourceLocation.fromNamespaceAndPath("vaporescama", "tubo");
        DadosMaquinas dados = new DadosMaquinas();
        dados.apply(Map.of(id, doMod("tubo")), null, null);
        var bom = DadosMaquinas.de("tubo", DadosMaquinas.Tubo.class).orElseThrow();
        assertEquals(15, bom.teto());
        dados.apply(Map.of(id, t), null, null);
        assertSame(bom, DadosMaquinas.de("tubo").orElseThrow());
        DadosMaquinas.limpar();
    }

    /** PLAN-0040: cada campo da torreta com a sua faixa; o erro diz o campo. */
    @Test
    void torretaComCampoForaDaFaixaDizOCampo() throws Exception {
        var bom = (DadosMaquinas.Torreta) DadosMaquinas.ler("torreta_de_rebites", doMod("torreta_de_rebites"));
        assertEquals(40, bom.intervalo());
        String[][] casos = {{"tombo", "2", "campo 'tombo' fora da faixa"}, {"intervalo", "0", "campo 'intervalo' fora da faixa"},
                {"dano", "-1", "campo 'dano' fora da faixa"}, {"alcance", "0", "campo 'alcance' precisa ser maior que 0"},
                {"consumo_tiro", "-1", "campo 'consumo_tiro' fora da faixa"}, {"intervalo", "1.5", "campo 'intervalo' precisa ser inteiro"}};
        for (String[] c : casos) {
            JsonObject t = doMod("torreta_de_rebites");
            t.addProperty(c[0], Double.parseDouble(c[1]));
            recusa("torreta_de_rebites", t, c[2]);
        }
    }

    /** PLAN-0022: saída negativa no redutor diz o campo; o dado anterior fica. */
    @Test
    void redutorComSaidaNegativaMantemOAnterior() throws Exception {
        JsonObject r = doMod("redutor");
        r.addProperty("saida", -1);
        recusa("redutor", r, "campo 'saida' fora da faixa");
        var id = ResourceLocation.fromNamespaceAndPath("vaporescama", "redutor");
        DadosMaquinas dados = new DadosMaquinas();
        dados.apply(Map.of(id, doMod("redutor")), null, null);
        var bom = DadosMaquinas.de("redutor", DadosMaquinas.Redutor.class).orElseThrow();
        dados.apply(Map.of(id, r), null, null);
        assertSame(bom, DadosMaquinas.de("redutor").orElseThrow());
        DadosMaquinas.limpar();
    }

    /** PLAN-0026: capacidade 0 ou negativa e vazão 0 dizem o campo; o dado anterior fica. */
    @Test
    void fluidoComNumeroQuebradoMantemOAnterior() throws Exception {
        for (int capacidade : new int[]{0, -16000}) {
            JsonObject t = doMod("tanque_fluido");
            t.addProperty("capacidade", capacidade);
            recusa("tanque_fluido", t, "campo 'capacidade' fora da faixa");
        }
        JsonObject b = doMod("bomba");
        b.addProperty("vazao", 0);
        recusa("bomba", b, "campo 'vazao' fora da faixa");
        JsonObject a = doMod("bomba");
        a.addProperty("alcance", 0);
        recusa("bomba", a, "campo 'alcance' fora da faixa");
        for (String bancada : new String[]{"bancada", "bancada_de_dissecacao_media"}) { // PLAN-0030
            JsonObject bt = doMod(bancada);
            bt.addProperty("tanque", -1);
            recusa(bancada, bt, "campo 'tanque' fora da faixa");
        }
        assertEquals(0, ((DadosMaquinas.Bancada) ler("bancada", doMod("bancada").toString())).tanque());
        assertTrue(((DadosMaquinas.Bancada) ler("bancada_de_dissecacao_media", doMod("bancada_de_dissecacao_media").toString())).tanque() > 0);
        JsonObject l = doMod("lavadora");
        l.addProperty("tanque", 0);
        recusa("lavadora", l, "campo 'tanque' fora da faixa");
        var id = ResourceLocation.fromNamespaceAndPath("vaporescama", "tanque_fluido");
        DadosMaquinas dados = new DadosMaquinas();
        dados.apply(Map.of(id, doMod("tanque_fluido")), null, null);
        var bom = DadosMaquinas.de("tanque_fluido", DadosMaquinas.TanqueFluido.class).orElseThrow();
        assertEquals(16000, bom.capacidade());
        JsonObject quebrado = doMod("tanque_fluido");
        quebrado.addProperty("capacidade", -1);
        dados.apply(Map.of(id, quebrado), null, null);
        assertSame(bom, DadosMaquinas.de("tanque_fluido").orElseThrow());
    }

    /** PLAN-0027: intervalo zero ou alcance negativo no extrator dizem o campo; o dado anterior fica. */
    @Test
    void extratorComIntervaloZeroMantemOAnterior() throws Exception {
        JsonObject zero = doMod("extrator");
        zero.addProperty("intervalo", 0);
        recusa("extrator", zero, "campo 'intervalo' fora da faixa");
        JsonObject negativo = doMod("extrator");
        negativo.addProperty("alcance", -1);
        recusa("extrator", negativo, "campo 'alcance' fora da faixa");
        var id = ResourceLocation.fromNamespaceAndPath("vaporescama", "extrator");
        DadosMaquinas dados = new DadosMaquinas();
        dados.apply(Map.of(id, doMod("extrator")), null, null);
        var bom = DadosMaquinas.de("extrator", DadosMaquinas.Extrator.class).orElseThrow();
        assertEquals(8, bom.itensPorVez());
        dados.apply(Map.of(id, zero), null, null);
        assertSame(bom, DadosMaquinas.de("extrator").orElseThrow());
        DadosMaquinas.limpar();
    }

    /** PLAN-0041: a forja lê como estação, na faixa média; duração 0 é recusada pelo nome do campo. */
    @Test
    void forjaCarregaNaFaixaMediaEDuracaoZeroERecusada() throws Exception {
        var f = (DadosMaquinas.Forja) DadosMaquinas.ler("forja_a_vapor", doMod("forja_a_vapor"));
        assertEquals(new FaixaTrabalho(16, 24, 30), f.faixa());
        JsonObject j = doMod("forja_a_vapor");
        j.addProperty("duracao", 0);
        recusa("forja_a_vapor", j, "campo 'duracao' fora da faixa");
    }
}
