package io.github.dyegotkrd.vaporescama.combate;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class DadosChefeTest {
    private static JsonObject json(String caminho) throws Exception {
        var r = DadosChefeTest.class.getResourceAsStream(caminho);
        assertNotNull(r, caminho);
        try (var leitor = new InputStreamReader(r, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(leitor).getAsJsonObject();
        }
    }

    /** O servidor decide pelo registro; a animação só acompanha. Se um lado mudar sozinho, o golpe deixa de bater com o que se vê. */
    @Test
    void duracaoDeCadaAnimacaoBateComORegistroDoAtaque() throws Exception {
        DadosChefe.Chefe c = DadosChefe.ler(json("/data/vaporescama/chefe/caldrax.json"));
        JsonObject anims = json("/assets/vaporescama/animations/entity/caldrax.animation.json").getAsJsonObject("animations");
        assertFalse(c.ataques().isEmpty());
        for (RegistroAtaque a : c.ataques().values()) {
            assertEquals(a.aviso(), ticks(anims, "telegraph." + a.nome()), "telegraph." + a.nome());
            assertEquals(a.golpe(), ticks(anims, "attack." + a.nome()), "attack." + a.nome());
            assertEquals(a.recuperacao(), ticks(anims, "recover." + a.nome()), "recover." + a.nome());
        }
    }

    private static int ticks(JsonObject anims, String nome) {
        if (!anims.has(nome)) {
            return 0; // sem animação: duração zero (ex.: superaquecimento não tem recuperação própria)
        }
        return (int) Math.round(anims.getAsJsonObject(nome).get("animation_length").getAsDouble() * 20);
    }

    @Test
    void campoFaltandoDizQualCampo() throws Exception {
        JsonObject j = json("/data/vaporescama/chefe/caldrax.json");
        j.remove("tombo_duracao");
        var e = assertThrows(IllegalArgumentException.class, () -> DadosChefe.ler(j));
        assertTrue(e.getMessage().contains("tombo_duracao"), e.getMessage());
        JsonObject g = json("/data/vaporescama/chefe/caldrax.json");
        g.remove("vida_janela_golpe");
        var eg = assertThrows(IllegalArgumentException.class, () -> DadosChefe.ler(g));
        assertTrue(eg.getMessage().contains("vida_janela_golpe"), eg.getMessage());
        JsonObject b = json("/data/vaporescama/chefe/caldrax.json");
        b.remove("bussola_raio");
        var eb = assertThrows(IllegalArgumentException.class, () -> DadosChefe.ler(b));
        assertTrue(eb.getMessage().contains("bussola_raio"), eb.getMessage());
        JsonObject r = json("/data/vaporescama/chefe/caldrax.json");
        r.remove("bussola_recarga");
        var er = assertThrows(IllegalArgumentException.class, () -> DadosChefe.ler(r));
        assertTrue(er.getMessage().contains("bussola_recarga"), er.getMessage());
    }

    @Test
    void formaDesconhecidaEEscolhaComAtaqueInexistenteSaoRecusadas() throws Exception {
        JsonObject j = json("/data/vaporescama/chefe/caldrax.json");
        j.getAsJsonObject("ataques").getAsJsonObject("cauda").getAsJsonObject("forma").addProperty("tipo", "estrela");
        assertTrue(assertThrows(IllegalArgumentException.class, () -> DadosChefe.ler(j)).getMessage().contains("cauda.forma"));
        JsonObject k = json("/data/vaporescama/chefe/caldrax.json");
        k.getAsJsonArray("escolha").get(0).getAsJsonObject().addProperty("ataque", "mordida");
        assertTrue(assertThrows(IllegalArgumentException.class, () -> DadosChefe.ler(k)).getMessage().contains("mordida"));
    }

    /** Revisão rodada 1: sem um ataque que a classe Java chama pelo nome, o tick quebraria; a carga recusa antes. */
    @Test
    void ataqueQueOCodigoUsaEObrigatorio() throws Exception {
        JsonObject j = json("/data/vaporescama/chefe/caldrax.json");
        j.getAsJsonObject("ataques").remove("superaquecimento");
        DadosChefe.Chefe c = DadosChefe.ler(j);
        var e = assertThrows(IllegalArgumentException.class, () -> DadosChefe.exigirDoCodigo("caldrax", c));
        assertTrue(e.getMessage().contains("superaquecimento"), e.getMessage());
        DadosChefe.exigirDoCodigo("caldrax", DadosChefe.ler(json("/data/vaporescama/chefe/caldrax.json")));
    }

    private static void recusa(JsonObject j, String campo) {
        var e = assertThrows(IllegalArgumentException.class, () -> DadosChefe.ler(j));
        assertTrue(e.getMessage().startsWith("campo '" + campo + "'"), e.getMessage());
    }

    /** Cada recusa nova diz o caminho do campo (TASK-0007). */
    @Test
    void recusasNovasDizemOCaminho() throws Exception {
        JsonObject a = json("/data/vaporescama/chefe/caldrax.json");
        a.getAsJsonObject("partes").getAsJsonObject("cauda").remove("exige_lamina");
        recusa(a, "partes.cauda.exige_lamina");
        JsonObject b = json("/data/vaporescama/chefe/caldrax.json");
        b.getAsJsonObject("ataques").getAsJsonObject("jato").remove("pesado");
        recusa(b, "ataques.jato.pesado");
        JsonObject c = json("/data/vaporescama/chefe/caldrax.json");
        c.getAsJsonObject("ataques").getAsJsonObject("cauda").remove("janela");
        recusa(c, "ataques.cauda.janela");
        JsonObject d = json("/data/vaporescama/chefe/caldrax.json");
        d.getAsJsonArray("escolha").get(2).getAsJsonObject().remove("ataque");
        recusa(d, "escolha[2].ataque");
        JsonObject e = json("/data/vaporescama/chefe/caldrax.json");
        e.getAsJsonObject("ataques").getAsJsonObject("jato").getAsJsonObject("forma").remove("alcance");
        recusa(e, "ataques.jato.forma.alcance");
        JsonObject f = json("/data/vaporescama/chefe/caldrax.json");
        f.addProperty("fracao_ricochete", 2);
        recusa(f, "fracao_ricochete");
        JsonObject g = json("/data/vaporescama/chefe/caldrax.json");
        g.getAsJsonObject("ataques").getAsJsonObject("cauda").add("janela", JsonParser.parseString("[1, 9]"));
        recusa(g, "ataques.cauda.janela");
        JsonObject h = json("/data/vaporescama/chefe/caldrax.json");
        h.addProperty("bussola_raio", DadosChefe.BUSSOLA_RAIO_MAX + 1); // a busca gera células demais (PLAN-0014, rodada 1)
        recusa(h, "bussola_raio");
        JsonObject k = json("/data/vaporescama/chefe/caldrax.json");
        k.addProperty("bussola_raio", DadosChefe.BUSSOLA_RAIO_MAX);
        assertEquals(DadosChefe.BUSSOLA_RAIO_MAX, DadosChefe.ler(k).numero("bussola_raio"));
    }

    @Test
    void cargaComErroMantemOAnteriorELimparZera() throws Exception {
        var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("vaporescama", "caldrax");
        DadosChefe dados = new DadosChefe();
        dados.apply(java.util.Map.of(id, json("/data/vaporescama/chefe/caldrax.json")), null, null);
        var bom = DadosChefe.de("caldrax").orElseThrow();
        JsonObject quebrado = json("/data/vaporescama/chefe/caldrax.json");
        quebrado.remove("vida");
        dados.apply(java.util.Map.of(id, quebrado), null, null);
        assertSame(bom, DadosChefe.de("caldrax").orElseThrow(), "o erro devia manter o anterior");
        DadosChefe.limpar();
        assertTrue(DadosChefe.de("caldrax").isEmpty());
        dados.apply(java.util.Map.of(id, json("/data/vaporescama/chefe/caldrax.json")), null, null);
        dados.apply(java.util.Map.of(), null, null); // o arquivo sumiu num /reload: o chefão para de agir, como diz o log
        assertTrue(DadosChefe.de("caldrax").isEmpty(), "arquivo sumido devia levar o dado junto");
    }

    /** O erro "falta caldrax.json" sai desta lista: sem o arquivo, o Caldrax aparece; com ele, nada. */
    @Test
    void chefaoEsperadoSemArquivoEApontado() {
        assertEquals(java.util.List.of("caldrax"), DadosChefe.ausentes(java.util.Set.of()));
        assertEquals(java.util.List.of(), DadosChefe.ausentes(java.util.Set.of(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("vaporescama", "caldrax"))));
    }

    /** PLAN-0007: os números do covil são obrigatórios; faltando um, o erro diz qual. */
    @Test
    void camposDoCovilSaoObrigatorios() throws Exception {
        for (String campo : java.util.List.of("raio_covil", "dias_retorno", "isca_aviso", "fora_ticks", "fora_cura", "glandula_primeira_morte")) {
            JsonObject j = json("/data/vaporescama/chefe/caldrax.json");
            j.remove(campo);
            recusa(j, campo);
        }
        JsonObject f = json("/data/vaporescama/chefe/caldrax.json");
        f.addProperty("fora_cura", 1.5);
        recusa(f, "fora_cura");
    }
}
