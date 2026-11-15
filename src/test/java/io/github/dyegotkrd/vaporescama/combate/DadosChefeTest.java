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
}
