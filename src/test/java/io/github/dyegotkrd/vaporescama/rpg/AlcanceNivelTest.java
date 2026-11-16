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
 * exige que todas juntas cheguem ao 10 e que os 80% de maior XP não cheguem; o pior jogador de um grupo de até quatro,
 * sem repetir o chefão, também chega (PLAN-0018). Conteúdo novo mexe na conta: este teste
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
        Path drops = GERADO.resolve("tags/item/drops_de_monstro.json"); // PLAN-0018: a página de cada drop do mod
        assertTrue(Files.exists(drops), drops + " não existe: rodar ./gradlew runData");
        json(drops).getAsJsonArray("values").forEach(v -> {
            if (v.getAsString().startsWith(MOD)) {
                c.add("drop:" + v.getAsString().substring(MOD.length()));
            }
        });
        return c;
    }

    /**
     * O pior jogador de um grupo de {@code n} na primeira quebra de uma parte (PLAN-0017): quem quebrou tirou quase tudo
     * e os outros, só o mínimo de contribuição. Os números da repartição vêm do {@code progressao.json}.
     */
    private static int piorPrimeiraQuebra(DadosRpg.Regras r, int n) {
        var dano = new java.util.HashMap<java.util.UUID, Double>();
        java.util.UUID quebrou = new java.util.UUID(0, 0);
        dano.put(quebrou, 1.0);
        for (int i = 1; i < n; i++) {
            dano.put(new java.util.UUID(0, i), 0.05);
        }
        return java.util.Collections.min(io.github.dyegotkrd.vaporescama.combate.Regras.repartirParte(dano, 1, 0.05, quebrou,
                r.xpPorTipo().get("parte"), r.parteFatorPorJogador(), r.partePiso()).values());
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
        // Em grupo (PLAN-0017 + PLAN-0018): soldado e besouro voltam a nascer, mas a parte do chefão só volta com outra
        // isca. O pior jogador do grupo, sem repetir nenhum chefão, ainda chega ao 10.
        long partesDeChefe = chaves.stream().filter(k -> k.startsWith("parte:") && chaves.contains("chefe:" + k.substring(6, k.indexOf('/')))).count();
        for (int n = 2; n <= 4; n++) {
            int pior = piorPrimeiraQuebra(regras, n), grupo = total - (int) partesDeChefe * (regras.xpPorTipo().get("parte") - pior);
            System.out.println("grupo de " + n + ": o pior recebe " + pior + " por parte na 1ª quebra; " + partesDeChefe + " partes de chefão; total " + grupo);
            assertTrue(grupo >= dez, "grupo de " + n + ": o pior jogador sem repetir o chefão fica em " + grupo + " XP, abaixo do 10 (" + dez + ")");
        }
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
