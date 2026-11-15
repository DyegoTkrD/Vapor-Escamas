package io.github.dyegotkrd.vaporescama.maquina;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/** Receitas geradas pelo runData (src/generated): o que o loop do M3 exige delas (PLAN-0007). */
class ReceitasTest {
    static JsonObject receita(String nome) throws Exception {
        String caminho = "/data/vaporescama/recipe/" + nome + ".json";
        var r = ReceitasTest.class.getResourceAsStream(caminho);
        assertNotNull(r, caminho + " não existe: rodar ./gradlew runData");
        try (var leitor = new InputStreamReader(r, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(leitor).getAsJsonObject();
        }
    }

    /** Se a receita usa o item numa casa do desenho (receita com forma). */
    static boolean pede(JsonObject receita, String item) {
        var chaves = receita.getAsJsonObject("key");
        String desenho = String.join("", receita.getAsJsonArray("pattern").asList().stream().map(e -> e.getAsString()).toList());
        for (String c : chaves.keySet()) {
            var ing = chaves.get(c);
            if (ing.isJsonObject() && item.equals(ing.getAsJsonObject().has("item") ? ing.getAsJsonObject().get("item").getAsString() : null)
                    && desenho.contains(c)) {
                return true;
            }
        }
        return false;
    }

    /** A glândula é o núcleo da caldeira: sem caçar o Caldrax, não há vapor (GDD, seção 7). */
    @Test
    void caldeiraPedeAGlandula() throws Exception {
        assertTrue(pede(receita("caldeira"), "vaporescama:glandula_de_pressao"), "a caldeira deixou de pedir a glândula");
    }
}
