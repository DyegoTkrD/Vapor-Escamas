package io.github.dyegotkrd.vaporescama.rpg;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A conta do nível 10 (PLAN-0011): monta, a partir dos arquivos do repositório, toda descoberta possível na Fase 1 e
 * exige que todas juntas cheguem ao 10 e que os 80% de maior XP não cheguem. Conteúdo novo mexe na conta: este teste
 * falha e a curva é reajustada em {@code progressao.json}.
 */
class AlcanceNivelTest {
    static final Path MAIN = recurso("/data/vaporescama/monstro").getParent(), GERADO = recurso("/data/vaporescama/tags/block/maquinas.json").getParent().getParent().getParent();
    static final Path GUIA = recurso("/assets/vaporescama/diario/guia.json");

    /** Pelo classpath (o JUnit não roda na raiz do projeto): main e generated são pastas diferentes. */
    static Path recurso(String caminho) {
        var url = AlcanceNivelTest.class.getResource(caminho);
        assertNotNull(url, caminho + " não está no classpath (gerado? rodar ./gradlew runData)");
        try {
            return Path.of(url.toURI());
        } catch (java.net.URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }
    private static final String MOD = "vaporescama:";

    private static JsonObject json(Path p) throws IOException {
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }

    private static List<Path> jsons(Path pasta) throws IOException {
        try (var l = Files.list(pasta)) {
            return l.filter(p -> p.toString().endsWith(".json")).sorted().toList();
        }
    }

    private static String nome(Path p) {
        return p.getFileName().toString().replaceAll("\\.json$", "");
    }

    /** Item do mod (o filtro do processado): devolve o caminho, ou nulo. */
    private static String doMod(JsonElement resultado) {
        String id = resultado.getAsJsonObject().get("id").getAsString();
        return id.startsWith(MOD) ? id.substring(MOD.length()) : null;
    }

    /** Toda chave de descoberta que a Fase 1 tem hoje. */
    static TreeSet<String> chavesPossiveis() throws IOException {
        TreeSet<String> c = new TreeSet<>();
        Path tag = GERADO.resolve("tags/block/maquinas.json");
        assertTrue(Files.exists(tag), tag + " não existe: rodar ./gradlew runData");
        json(tag).getAsJsonArray("values").forEach(v -> c.add("maquina:" + v.getAsString().substring(MOD.length())));
        for (Path m : jsons(MAIN.resolve("monstro"))) {
            json(m).getAsJsonObject("partes").keySet().forEach(parte -> c.add("parte:" + nome(m) + "/" + parte));
        }
        for (Path s : jsons(MAIN.resolve("worldgen/structure"))) {
            if (nome(s).startsWith("covil_")) {
                c.add("covil:" + nome(s));
                c.add("chefe:" + nome(s).substring("covil_".length())); // cada covil é de um chefão
            }
        }
        for (Path r : jsons(MAIN.resolve("recipe/triturador"))) {
            String item = doMod(json(r).get("resultado"));
            if (item != null) {
                c.add("processado:triturador/" + item);
            }
        }
        for (Path r : jsons(MAIN.resolve("recipe/dissecacao"))) {
            for (JsonElement res : json(r).getAsJsonArray("resultados")) {
                String item = doMod(res);
                if (item != null) {
                    c.add("processado:bancada_de_dissecacao/" + item);
                }
            }
        }
        for (Path r : jsons(MAIN.resolve("recipe"))) { // fundição do mod: a fornalha a vapor funde o que a comum funde
            JsonObject j = json(r);
            if (j.get("type").getAsString().equals("minecraft:smelting") && doMod(j.get("result")) != null) {
                c.add("processado:fornalha_vapor/" + doMod(j.get("result")));
            }
        }
        json(MAIN.resolve("data_maps/item/arma_montada.json")).getAsJsonObject("values").keySet()
                .forEach(arma -> c.add("processado:montadora/" + arma.substring(MOD.length())));
        var reforcos = json(MAIN.resolve("data_maps/item/reforco.json")).getAsJsonObject("values");
        for (String material : reforcos.keySet()) {
            for (String lado : List.of("arma", "armadura")) {
                if (reforcos.getAsJsonObject(material).has(lado)) {
                    c.add("reforco:" + material.substring(MOD.length()) + "/" + lado);
                }
            }
        }
        return c;
    }

    @Test
    void todasChegamAo10EOs80PorCentoNao() throws IOException {
        var regras = RpgTest.regrasDoMod();
        var chaves = chavesPossiveis();
        Map<String, int[]> porTipo = new TreeMap<>();
        List<Integer> xps = new ArrayList<>();
        for (String k : chaves) {
            int xp = regras.xpPorTipo().get(Descobertas.tipo(k));
            porTipo.computeIfAbsent(Descobertas.tipo(k), t -> new int[2])[0]++;
            porTipo.get(Descobertas.tipo(k))[1] += xp;
            xps.add(xp);
        }
        xps.sort(Comparator.reverseOrder());
        int total = xps.stream().mapToInt(Integer::intValue).sum();
        int oitenta = (int) Math.floor(chaves.size() * 0.8);
        int topo = xps.subList(0, oitenta).stream().mapToInt(Integer::intValue).sum();
        int dez = regras.progressao().inicio(Progressao.MAXIMO);
        StringBuilder t = new StringBuilder("| Tipo | Chaves | XP |\n|---|---|---|\n");
        porTipo.forEach((tipo, v) -> t.append("| ").append(tipo).append(" | ").append(v[0]).append(" | ").append(v[1]).append(" |\n"));
        t.append("| total | ").append(chaves.size()).append(" | ").append(total).append(" |\n");
        System.out.println(t + "80% de maior XP: " + oitenta + " chaves, " + topo + " XP; nível 10 em " + dez + "\n" + chaves);
        assertTrue(total >= dez, "todas as descobertas (" + total + " XP) não chegam ao 10 (" + dez + ")");
        assertTrue(topo < dez, "os 80% de maior XP (" + topo + " XP) já chegam ao 10 (" + dez + ")");
    }

    @Test
    void chavesDoGuiaExistem() throws IOException {
        var chaves = chavesPossiveis();
        for (var p : Guia.ler(JsonParser.parseString(Files.readString(GUIA)))) {
            for (String k : p.abreCom()) {
                assertTrue(chaves.contains(k), "a página '" + p.id() + "' abre com '" + k + "', que nenhuma descoberta dá");
            }
        }
    }
}
