package io.github.dyegotkrd.vaporescama.maquina;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertNull;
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

    /**
     * PLAN-0007, Fase 3: o chassi sai de ferro e tubo. PLAN-0009: a lâmina de chifre fica sem receita (as armas saem da
     * montadora), e a montadora pede o chassi.
     */
    @Test
    void chassiMontadoraESemReceitaDaLaminaDeChifre() throws Exception {
        assertTrue(pede(receita("chassi"), "vaporescama:tubo"), "o chassi deixou de pedir o tubo");
        assertNull(ReceitasTest.class.getResourceAsStream("/data/vaporescama/recipe/lamina_de_chifre.json"), "a lâmina de chifre ainda tem receita");
        assertTrue(pede(receita("montadora"), "vaporescama:chassi"), "a montadora deixou de pedir o chassi");
    }

    /** PLAN-0009, revisão rodada 1: glândula e escama ganham destino nas estações de equipamento. */
    @Test
    void montadoraPedeGlandulaEAjustePedeEscama() throws Exception {
        assertTrue(pede(receita("montadora"), "vaporescama:glandula_de_pressao"), "a montadora não pede a glândula");
        assertTrue(pede(receita("bancada_ajuste"), "vaporescama:escama_termica"), "a bancada de ajuste não pede a escama");
    }

    /** PLAN-0007, Fase 1: a bancada pede escama; sem glândula nem chifre, a primeira morte basta para caldeira e lâmina. */
    @Test
    void bancadaComEscamaSemGlandulaNemChifre() throws Exception {
        JsonObject b = receita("bancada_de_dissecacao");
        assertTrue(pede(b, "vaporescama:escama_termica"), "a bancada deixou de pedir escama");
        assertFalse(pede(b, "vaporescama:glandula_de_pressao"), "a bancada pede a glândula");
        assertFalse(pede(b, "vaporescama:chifre_incandescente"), "a bancada pede o chifre");
    }

    /** PLAN-0009, Fase 5: partes, ferramentas e a bancada de ajuste pedem oricalco pela tag, nunca pelo item. */
    @Test
    void oricalcoSemprePelaTag() throws Exception {
        for (String r : new String[]{"chassi_de_oricalco", "empunhadura_de_oricalco", "orichalcum_pickaxe", "orichalcum_axe",
                "orichalcum_shovel", "orichalcum_hoe", "bancada_ajuste"}) {
            var chaves = receita(r).getAsJsonObject("key");
            assertTrue(chaves.entrySet().stream().anyMatch(e -> e.getValue().isJsonObject()
                    && "c:ingots/orichalcum".equals(e.getValue().getAsJsonObject().has("tag") ? e.getValue().getAsJsonObject().get("tag").getAsString() : null)),
                    r + " não pede c:ingots/orichalcum");
            assertFalse(chaves.toString().contains("vaporescama:orichalcum_ingot"), r + " pede o lingote pelo item");
        }
    }

    /** PLAN-0014: a bússola de vapor pede o respiradouro, que só nasce no covil. */
    @Test
    void bussolaPedeORespiradouro() throws Exception {
        assertTrue(pede(receita("bussola_de_vapor"), "vaporescama:respiradouro"), "a bússola de vapor não pede o respiradouro");
    }

    /** PLAN-0011: o diário de campo sai de livro e lingote de cobre, sem forma. */
    @Test
    void diarioPedeOLivro() throws Exception {
        var ingredientes = receita("diario_de_campo").getAsJsonArray("ingredients").toString();
        assertTrue(ingredientes.contains("\"minecraft:book\""), "o diário não pede o livro: " + ingredientes);
        assertTrue(ingredientes.contains("c:ingots/copper"), "o diário não pede o cobre: " + ingredientes);
    }

    /**
     * PLAN-0037: as montarias saem da mesa de trabalho com as peças dos mobs do tier 2. Se um drop mudar de nome ou de
     * mob, a receita deixa de pedi-lo e este teste diz qual.
     */
    @Test
    void montariasPedemAsPecasDosMobs() throws Exception {
        var andarilho = receita("andarilho_de_pistao");
        for (String item : java.util.List.of("cabo_trancado", "placa_de_fornalha", "favo_de_oleo", "mola", "engrenagem", "chassi_de_oricalco")) {
            assertTrue(pede(andarilho, "vaporescama:" + item), "o andarilho não pede " + item);
        }
        var arraia = receita("arraia_de_cobre");
        for (String item : java.util.List.of("bobina_de_enguia", "nadadeira_de_latao", "bexiga_de_ar", "placa_de_escafandro")) {
            assertTrue(pede(arraia, "vaporescama:" + item), "a arraia não pede " + item);
        }
        assertEquals("minecraft:crafting_shaped", andarilho.get("type").getAsString());
    }
}
