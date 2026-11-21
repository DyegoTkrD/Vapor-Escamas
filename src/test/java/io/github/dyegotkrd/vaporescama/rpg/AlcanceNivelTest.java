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
 * A conta do nível 10 (PLAN-0011) e a do 20 (PLAN-0038): monta, a partir dos arquivos do repositório, toda descoberta possível na Fase 1 e
 * exige que quem tem uma armadura só chegue ao 10, sozinho ou como o pior jogador de um grupo de até quatro sem repetir
 * o chefão, e que os 75% de maior XP não cheguem (PLAN-0018). A conta do 10 usa só as chaves do tier 1, congeladas
 * em {@code rpg/chaves_tier1.txt} (PLAN-0038, Fase 1): chave da Fase 2 não mexe nela. Chave do tier 1 nova só entra
 * no arquivo por decisão; a que sumir do jogo derruba {@link #chavesDoTier1Existem}.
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

    /**
     * Toda chave de descoberta que o jogo dá hoje, lida dos arquivos (PLAN-0038, auditoria: cada {@code ganhar(} do código
     * tem a sua fonte aqui). Máquina pela tag; parte pelo {@code monstro/*.json}; covil e chefão pela estrutura
     * {@code covil_<chefão>}; processado pelas receitas de triturador, lavadora, forja, dissecação, fundição e pelo data
     * map da montadora (a máquina é o tipo do bloco-entidade: as médias dão a chave da comum); reforço pelo data map;
     * drop pela tag.
     */
    static TreeSet<String> chavesPossiveis() throws IOException {
        TreeSet<String> c = new TreeSet<>();
        Path tag = GERADO.resolve("tags/block/maquinas.json");
        assertTrue(Files.exists(tag), tag + " não existe: rodar ./gradlew runData");
        json(tag).getAsJsonArray("values").forEach(v -> c.add("maquina:" + v.getAsString().substring(MOD.length())));
        for (Path m : jsons(MAIN.resolve("monstro"))) {
            // As quatro pernas da aranha são uma descoberta só (AranhaCaldeira.chaveParte, PLAN-0025)
            json(m).getAsJsonObject("partes").keySet().forEach(parte -> c.add("parte:" + nome(m) + "/"
                    + (nome(m).equals("aranha_caldeira") && parte.startsWith("perna_") ? "perna" : parte)));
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
        for (Path r : jsons(GERADO.resolve("recipe/lavadora"))) { // PLAN-0026: geradas pelo runData
            String item = doMod(json(r).get("resultado"));
            if (item != null) {
                c.add("processado:lavadora/" + item);
            }
        }
        for (Path r : jsons(MAIN.resolve("recipe/forja"))) { // PLAN-0041
            String item = doMod(json(r).get("resultado"));
            if (item != null) {
                c.add("processado:forja_a_vapor/" + item);
            }
        }
        for (Path r : jsons(MAIN.resolve("recipe/dissecacao"))) {
            if (!json(r).has("resultados")) {
                continue; // PLAN-0030: receita só de fluido (o reagente vira gás) não dá chave de item
            }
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

    /** As chaves do tier 1, congeladas no recurso de teste. */
    static TreeSet<String> chavesTier1() throws IOException {
        Path arquivo = recurso("/rpg/chaves_tier1.txt");
        TreeSet<String> c = new TreeSet<>();
        Files.readAllLines(arquivo).stream().map(String::strip).filter(l -> !l.isEmpty()).forEach(c::add);
        return c;
    }

    @Test
    void chavesDoTier1Existem() throws IOException {
        var possiveis = chavesPossiveis();
        for (String k : chavesTier1()) {
            assertTrue(possiveis.contains(k), "chave do tier 1 '" + k + "' sumiu: nenhuma descoberta do jogo a dá");
        }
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
    void umaArmaduraChegaAo10EOs75PorCentoNao() throws IOException {
        var regras = RpgTest.regrasDoMod();
        var chaves = chavesTier1();
        conta(regras, chaves, 10, true);
        // PLAN-0038: "teto 10 no tier 1" provado; quem não entra no tier 2 não passa do 10
        int total = chaves.stream().mapToInt(k -> regras.xpPorTipo().get(Descobertas.tipo(k))).sum();
        assertTrue(total < regras.progressao().inicio(11), "o tier 1 sozinho (" + total + " XP) passa do 10: o 11 está em " + regras.progressao().inicio(11));
    }

    /**
     * A conta do 20 (PLAN-0038), com o critério do 10 e todas as chaves do jogo: solo com uma armadura chega; o pior
     * jogador de um grupo de 2 a 4, sem repetir chefão, chega; os 75% de maior XP não. Uma armadura conhece todos os
     * reforços de armadura, porque o tier 2 tira reforço na bancada de ajuste (PLAN-0031, tag {@code removedores_de_reforco}).
     */
    @Test
    void tudoChegaAo20EOs75PorCentoNao() throws IOException {
        assertTrue(Files.exists(GERADO.resolve("tags/item/removedores_de_reforco.json")),
                "sem removedor de reforço: uma armadura não conhece todos os reforços, e a conta do 20 tem de descontar");
        conta(RpgTest.regrasDoMod(), chavesPossiveis(), Progressao.MAXIMO, false);
    }

    /** Imprime a tabela por tipo e confere as três asserções para chegar a {@code nivel} com {@code chaves}. */
    private static void conta(DadosRpg.Regras regras, TreeSet<String> chaves, int nivel, boolean umaArmadura) throws IOException {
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
        int setenta = (int) Math.floor(chaves.size() * 0.75);
        int topo = xps.subList(0, setenta).stream().mapToInt(Integer::intValue).sum();
        int dez = regras.progressao().inicio(nivel);
        // Uma armadura só (PLAN-0018, rodada 1): cada reforço de armadura gasta um encaixe e tirar reforço é do tier 2,
        // então só cabem tantas chaves reforco:*/armadura quanto a soma dos encaixes das peças de armadura.
        int encaixes = 0;
        for (var e : json(MAIN.resolve("data_maps/item/equipamento.json")).getAsJsonObject("values").entrySet()) {
            var v = e.getValue().getAsJsonObject();
            if (v.has("armadura") && v.has("encaixes")) {
                encaixes += v.get("encaixes").getAsInt();
            }
        }
        long deArmadura = chaves.stream().filter(k -> k.startsWith("reforco:") && k.endsWith("/armadura")).count();
        int foraDaArmadura = umaArmadura ? (int) Math.max(0, deArmadura - encaixes) * regras.xpPorTipo().get("reforco") : 0;
        int solo = total - foraDaArmadura;
        StringBuilder t = new StringBuilder("| Tipo | Chaves | XP |\n|---|---|---|\n");
        porTipo.forEach((tipo, v) -> t.append("| ").append(tipo).append(" | ").append(v[0]).append(" | ").append(v[1]).append(" |\n"));
        t.append("| total | ").append(chaves.size()).append(" | ").append(total).append(" |\n");
        System.out.println(t + "uma armadura: " + encaixes + " encaixes para " + deArmadura + " reforços de armadura; fora " + foraDaArmadura
                + " XP; solo " + solo + "\n75% de maior XP: " + setenta + " chaves, " + topo + " XP; nível " + nivel + " em " + dez + "\n" + chaves);
        assertTrue(solo >= dez, "solo com uma armadura (" + solo + " XP) não chega ao " + nivel + " (" + dez + ")");
        assertTrue(topo < dez, "os 75% de maior XP (" + topo + " XP) já chegam ao " + nivel + " (" + dez + ")");
        // Em grupo (PLAN-0017 + PLAN-0018): soldado e besouro voltam a nascer, mas a parte do chefão só volta com outra
        // isca. O pior jogador do grupo, sem repetir nenhum chefão e com uma armadura só, ainda chega ao 10.
        long partesDeChefe = chaves.stream().filter(k -> k.startsWith("parte:") && chaves.contains("chefe:" + k.substring(6, k.indexOf('/')))).count();
        for (int n = 2; n <= 4; n++) {
            int pior = piorPrimeiraQuebra(regras, n), grupo = solo - (int) partesDeChefe * (regras.xpPorTipo().get("parte") - pior);
            System.out.println("grupo de " + n + ": o pior recebe " + pior + " por parte na 1ª quebra; " + partesDeChefe + " partes de chefão; com uma armadura " + grupo);
            assertTrue(grupo >= dez, "grupo de " + n + ": o pior jogador com uma armadura, sem repetir o chefão, fica em " + grupo + " XP, abaixo do " + nivel + " (" + dez + ")");
        }
    }

    /** PLAN-0038: toda máquina e todo covil do tier 2 abrem pelo menos uma página do Guia (o inverso de {@link #chavesDoGuiaExistem}). */
    @Test
    void maquinaECovilDoTier2TemPagina() throws IOException {
        var abrem = new TreeSet<String>();
        Guia.ler(JsonParser.parseString(Files.readString(GUIA))).forEach(p -> abrem.addAll(p.abreCom()));
        var tier1 = chavesTier1();
        var semPagina = chavesPossiveis().stream().filter(k -> (k.startsWith("maquina:") || k.startsWith("covil:")) && !tier1.contains(k) && !abrem.contains(k)).toList();
        assertTrue(semPagina.isEmpty(), "sem página no Guia: " + semPagina);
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
