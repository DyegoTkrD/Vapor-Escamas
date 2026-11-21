package io.github.dyegotkrd.vaporescama.rpg;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.*;

/** Núcleo do RPG em Java puro (PLAN-0011, Fase 1). */
class RpgTest {
    static final Path DADOS = AlcanceNivelTest.recurso("/data/vaporescama/rpg/progressao.json").getParent();

    static Map<ResourceLocation, JsonElement> arquivosDoMod() throws IOException {
        Map<ResourceLocation, JsonElement> m = new HashMap<>();
        try (var todos = Files.walk(DADOS)) {
            for (Path p : todos.filter(f -> f.toString().endsWith(".json")).toList()) {
                String id = DADOS.relativize(p).toString().replace('\\', '/').replaceAll("\\.json$", "");
                m.put(ResourceLocation.fromNamespaceAndPath("vaporescama", id), JsonParser.parseString(Files.readString(p)));
            }
        }
        return m;
    }

    static DadosRpg.Regras regrasDoMod() throws IOException {
        return DadosRpg.ler(arquivosDoMod());
    }

    private static final Progressao CURVA = new Progressao(List.of(0, 20, 50, 85, 125, 170, 220, 270, 325, 380, 450, 530, 620, 720, 830, 950, 1080, 1220, 1370, 1530));

    @Test
    void nivelNoLimiteExatoDeCadaNivel() {
        assertEquals(1, CURVA.nivel(0));
        for (int n = 2; n <= 20; n++) {
            int limite = CURVA.curva().get(n - 1);
            assertEquals(n, CURVA.nivel(limite), "no limite do nível " + n);
            assertEquals(n - 1, CURVA.nivel(limite - 1), "um abaixo do limite do nível " + n);
        }
        assertEquals(20, CURVA.nivel(100_000), "acima do máximo fica no 20");
        assertEquals(-1, CURVA.proximo(20));
        assertEquals(1530, CURVA.proximo(19));
        assertEquals(380, CURVA.inicio(10));
    }

    @Test
    void curvaNaoCrescenteRecusada() {
        assertThrows(IllegalArgumentException.class, () -> new Progressao(List.of(0, 20, 20, 85, 125, 170, 220, 270, 325, 380, 450, 530, 620, 720, 830, 950, 1080, 1220, 1370, 1530)));
        assertThrows(IllegalArgumentException.class, () -> new Progressao(List.of(5, 20, 50, 85, 125, 170, 220, 270, 325, 380, 450, 530, 620, 720, 830, 950, 1080, 1220, 1370, 1530)));
        assertThrows(IllegalArgumentException.class, () -> new Progressao(List.of(0, 20)));
    }

    /**
     * PLAN-0038: o teto é 20. A curva do mod carrega com 20 números e a de 19 é recusada dizendo quantos; o XP no limite
     * do 11 e do 20 sai da curva do JSON (não de número escrito aqui).
     */
    @Test
    void curvaDoModTemVinteNiveis() throws IOException {
        assertEquals(20, Progressao.MAXIMO);
        var curva = regrasDoMod().progressao();
        int onze = curva.inicio(11), vinte = curva.inicio(20);
        assertEquals(10, curva.nivel(onze - 1), "um abaixo do 11");
        assertEquals(11, curva.nivel(onze), "no início do 11");
        assertEquals(19, curva.nivel(vinte - 1), "um abaixo do 20");
        assertEquals(20, curva.nivel(vinte), "no início do 20");
        assertEquals(-1, curva.proximo(20), "o 20 não tem próximo");
        var dezenove = new java.util.ArrayList<>(curva.curva().subList(0, 19));
        var e = assertThrows(IllegalArgumentException.class, () -> new Progressao(dezenove));
        assertTrue(e.getMessage().contains("precisa de 20 números"), e.getMessage());
        e = assertThrows(IllegalArgumentException.class, () -> erroNaCurva(dezenove));
        assertTrue(e.getMessage().contains("curva"), e.getMessage());
    }

    private static void erroNaCurva(List<Integer> curva) throws IOException {
        var m = arquivosDoMod();
        var arr = new com.google.gson.JsonArray();
        curva.forEach(arr::add);
        m.get(ResourceLocation.fromNamespaceAndPath("vaporescama", "progressao")).getAsJsonObject().add("curva", arr);
        DadosRpg.ler(m);
    }

    /**
     * PLAN-0038, "sem número bruto": perk que já tinha degrau de 1 a 10 não ganha, acima do 10, valor maior que o do 10.
     * Os níveis 11 a 20 dão perk novo (informação, economia, opção), não o mesmo número mais alto.
     */
    @Test
    void perkDoTier1NaoCresceAcimaDoDez() throws IOException {
        regrasDoMod().classes().forEach((classe, c) -> c.perks().forEach((perk, degraus) -> {
            var ate10 = degraus.headMap(10, true);
            if (!ate10.isEmpty()) {
                double teto = java.util.Collections.max(ate10.values());
                degraus.tailMap(10, false).forEach((n, v) -> assertTrue(v <= teto,
                        classe + "." + perk + " no " + n + " vale " + v + ", acima do que tinha até o 10 (" + teto + ")"));
            }
        }));
    }

    @Test
    void descobertaDaXpSoNaPrimeiraVez() {
        Set<String> chaves = new HashSet<>();
        Map<String, Integer> xp = Map.of("maquina", 10, "parte", 30);
        assertEquals(10, Descobertas.registrar(chaves, "maquina:caldeira", xp));
        assertEquals(0, Descobertas.registrar(chaves, "maquina:caldeira", xp), "a segunda vez deu XP");
        assertEquals(30, Descobertas.registrar(chaves, "parte:caldrax/chifre", xp));
        assertEquals(Set.of("maquina:caldeira", "parte:caldrax/chifre"), chaves);
        assertThrows(IllegalArgumentException.class, () -> Descobertas.registrar(chaves, "conquista:x", xp), "tipo desconhecido");
        assertThrows(IllegalArgumentException.class, () -> Descobertas.registrar(chaves, "maquina:", xp));
        assertThrows(IllegalArgumentException.class, () -> Descobertas.registrar(chaves, "semtipo", xp));
    }

    /** PLAN-0018: a página de drop só vale para item do mod, como o processado. */
    @Test
    void chaveDropSoDoMod() {
        assertEquals(java.util.Optional.of("drop:engrenagem"), Descobertas.chaveDrop(net.minecraft.resources.ResourceLocation.parse("vaporescama:engrenagem")));
        assertEquals(java.util.Optional.empty(), Descobertas.chaveDrop(net.minecraft.resources.ResourceLocation.parse("minecraft:rotten_flesh")));
        assertEquals("drop", Descobertas.tipo("drop:engrenagem"));
    }

    private static Map<String, Perks.Classe> classes() {
        return Map.of("cacador", new Perks.Classe(Map.of("dano_parte", new TreeMap<>(Map.of(2, 0.1, 5, 0.2, 9, 0.3)))),
                "engenheiro", new Perks.Classe(Map.of("pressao_extra", new TreeMap<>(Map.of(2, 1.0, 5, 2.0, 9, 3.0)))));
    }

    @Test
    void perksDaPrincipalESecundariaComTeto() {
        assertEquals(Map.of("dano_parte", 0.3, "pressao_extra", 2.0), Perks.ativos(10, "cacador", "engenheiro", 5, classes()),
                "principal no 10 com todos os degraus; secundária para no teto 5");
        assertEquals(Map.of("dano_parte", 0.1, "pressao_extra", 1.0), Perks.ativos(4, "cacador", "engenheiro", 5, classes()));
        assertEquals(Map.of(), Perks.ativos(1, "cacador", "", 5, classes()), "nível 1 ainda sem degrau");
        assertEquals(Map.of(), Perks.ativos(10, "", "", 5, classes()), "sem classe, nada");
        assertEquals(Map.of(), Perks.ativos(10, "admin", "", 5, classes()), "classe desconhecida, nada");
        assertEquals(Map.of("dano_parte", 0.3), Perks.ativos(10, "cacador", "cacador", 5, classes()),
                "secundária igual à principal (save editado): ignorada, sem exceção no tick");
    }

    @Test
    void guiaAbreComQualquerChaveNaOrdemDoArquivo() throws IOException {
        var paginas = Guia.ler(JsonParser.parseString(Files.readString(AlcanceNivelTest.GUIA)));
        assertEquals(List.of("inicio", "respiradouros"), Guia.abertas(paginas, Set.of()).stream().map(Guia.Pagina::id).toList());
        assertEquals(List.of("inicio", "respiradouros", "caldeira", "valvula", "montagem"), Guia.abertas(paginas, Set.of("maquina:bancada_ajuste", "maquina:caldeira"))
                .stream().map(Guia.Pagina::id).toList(), "montagem abre com uma das duas chaves");
        var e = assertThrows(IllegalArgumentException.class, () -> Guia.ler(JsonParser.parseString("{\"paginas\": [{\"id\": \"x\"}]}")));
        assertTrue(e.getMessage().contains("paginas[0].abre_com"), e.getMessage());
    }

    /** PLAN-0021: o {@code guia.json} com uma página trocada; o resto é o do mod. */
    private static IllegalArgumentException guiaComPagina(int indice, String pagina) throws IOException {
        var json = JsonParser.parseString(Files.readString(AlcanceNivelTest.GUIA)).getAsJsonObject();
        json.getAsJsonArray("paginas").set(indice, JsonParser.parseString(pagina));
        return assertThrows(IllegalArgumentException.class, () -> Guia.ler(json));
    }

    @Test
    void guiaPedeGravura() throws IOException {
        var paginas = Guia.ler(JsonParser.parseString(Files.readString(AlcanceNivelTest.GUIA)));
        assertEquals(40, paginas.size()); // 10 da Fase 1, uma por mob do tier 2 (PLAN-0028), mina, luta_aranha e pecas_aranha (PLAN-0025), armas_de_fogo (PLAN-0032), cinco da água (PLAN-0029), torreta_e_drone (PLAN-0040), as duas montarias (PLAN-0037) e as 12 do PLAN-0038 (além do 10, seis de máquina do tier 2, quatro de chefão, tirar e trocar)
        for (var p : paginas) {
            assertTrue(p.icone().isPresent(), "página sem ícone no índice: " + p.id());
        }
        var e = guiaComPagina(2, "{\"id\": \"caldeira\", \"abre_com\": [], \"tipo\": \"maquina\"}");
        assertEquals("paginas[2]: precisa de item, fluxo ou imagem", e.getMessage());
        e = guiaComPagina(4, "{\"id\": \"triturador\", \"abre_com\": [], \"tipo\": \"estacao\", \"item\": \"vaporescama:triturador\"}");
        assertTrue(e.getMessage().contains("paginas[4].receita") && e.getMessage().contains("faltando"), e.getMessage());
        e = guiaComPagina(3, "{\"id\": \"rede_vapor\", \"abre_com\": [], \"tipo\": \"fluxo\", \"fluxo\": [\"vaporescama:tubo\"]}");
        assertTrue(e.getMessage().contains("paginas[3].fluxo"), e.getMessage());
        String seis = "\"vaporescama:tubo\", ".repeat(5) + "\"vaporescama:tubo\"";
        e = guiaComPagina(3, "{\"id\": \"rede_vapor\", \"abre_com\": [], \"tipo\": \"fluxo\", \"fluxo\": [" + seis + "]}");
        assertTrue(e.getMessage().contains("paginas[3].fluxo") && e.getMessage().contains("tem 6"), e.getMessage());
    }

    @Test
    void guiaRecusaTipoDesconhecido() throws IOException {
        var e = guiaComPagina(2, "{\"id\": \"caldeira\", \"abre_com\": [], \"tipo\": \"maquna\", \"item\": \"vaporescama:caldeira\"}");
        assertTrue(e.getMessage().contains("campo 'paginas[2].tipo'") && e.getMessage().contains("maquna"), e.getMessage());
        e = guiaComPagina(2, "{\"id\": \"caldeira\", \"abre_com\": [], \"item\": \"vaporescama:caldeira\"}");
        assertTrue(e.getMessage().contains("campo 'paginas[2].tipo' faltando"), e.getMessage());
    }

    /** O tipo chefe: os avisos são ataques que o código do chefão dispara (os mesmos que o {@code caldrax.json} tem de ter). */
    @Test
    void avisosSaoAtaquesDoChefe() throws IOException {
        var luta = Guia.ler(JsonParser.parseString(Files.readString(AlcanceNivelTest.GUIA))).stream().filter(p -> p.id().equals("luta")).findFirst().orElseThrow();
        assertEquals("chefe", luta.tipo());
        assertEquals(Set.copyOf(luta.avisos()), Set.copyOf(io.github.dyegotkrd.vaporescama.combate.DadosMonstro.ataquesDeclarados("caldrax")), "um aviso por ataque");
        var e = guiaComPagina(5, "{\"id\": \"luta\", \"abre_com\": [], \"tipo\": \"chefe\", \"imagem\": \"vaporescama:x.png\", \"chefe\": \"caldrax\", \"avisos\": [\"investda\"]}");
        assertTrue(e.getMessage().contains("paginas[5].avisos[0]") && e.getMessage().contains("investda"), e.getMessage());
        e = guiaComPagina(5, "{\"id\": \"luta\", \"abre_com\": [], \"tipo\": \"chefe\", \"imagem\": \"vaporescama:x.png\", \"chefe\": \"caldrx\", \"avisos\": []}");
        assertTrue(e.getMessage().contains("paginas[5].chefe") && e.getMessage().contains("caldrx"), e.getMessage());
    }

    /** PLAN-0025: a página da luta com a aranha mostra ataques dela; aviso do Caldrax numa página da aranha é recusado. */
    @Test
    void avisosDaAranhaSaoAtaquesDela() throws IOException {
        var luta = Guia.ler(JsonParser.parseString(Files.readString(AlcanceNivelTest.GUIA))).stream().filter(p -> p.id().equals("luta_aranha")).findFirst().orElseThrow();
        assertEquals("aranha_caldeira", luta.chefe().orElseThrow());
        assertTrue(io.github.dyegotkrd.vaporescama.combate.DadosMonstro.ataquesDeclarados("aranha_caldeira").containsAll(luta.avisos()), luta.avisos().toString());
        var e = guiaComPagina(5, "{\"id\": \"luta_aranha\", \"abre_com\": [], \"tipo\": \"chefe\", \"imagem\": \"vaporescama:x.png\", \"chefe\": \"aranha_caldeira\", \"avisos\": [\"investida\"]}");
        assertTrue(e.getMessage().contains("paginas[5].avisos[0]") && e.getMessage().contains("investida"), e.getMessage());
    }

    /** Rodada 2: rótulos só em máquina sem receita (até 4), mesa só em estação, detalhe só em chefe. */
    @Test
    void camposDaRodada2SoNoTipoCerto() throws IOException {
        var paginas = Guia.ler(JsonParser.parseString(Files.readString(AlcanceNivelTest.GUIA)));
        var porId = new HashMap<String, Guia.Pagina>();
        paginas.forEach(p -> porId.put(p.id(), p));
        assertEquals(3, porId.get("inicio").rotulos().size());
        assertEquals(java.util.Optional.of("vaporescama:triturador"), porId.get("triturador").mesa());
        assertTrue(porId.get("luta").detalhe().isPresent());
        String r = "{\"item\": \"vaporescama:caldeira\", \"chave\": \"maquina\"}";
        var e = guiaComPagina(2, "{\"id\": \"caldeira\", \"abre_com\": [], \"tipo\": \"maquina\", \"item\": \"vaporescama:caldeira\", \"mesa\": \"vaporescama:caldeira\"}");
        assertTrue(e.getMessage().contains("paginas[2].mesa") && e.getMessage().contains("estacao"), e.getMessage());
        e = guiaComPagina(2, "{\"id\": \"caldeira\", \"abre_com\": [], \"tipo\": \"maquina\", \"item\": \"vaporescama:caldeira\", \"detalhe\": \"vaporescama:x.png\"}");
        assertTrue(e.getMessage().contains("paginas[2].detalhe") && e.getMessage().contains("chefe"), e.getMessage());
        e = guiaComPagina(2, "{\"id\": \"caldeira\", \"abre_com\": [], \"tipo\": \"maquina\", \"item\": \"vaporescama:caldeira\", \"receita\": \"vaporescama:caldeira\", \"rotulos\": [" + r + "]}");
        assertTrue(e.getMessage().contains("paginas[2].rotulos") && e.getMessage().contains("receita"), e.getMessage());
        e = guiaComPagina(2, "{\"id\": \"caldeira\", \"abre_com\": [], \"tipo\": \"maquina\", \"item\": \"vaporescama:caldeira\", \"rotulos\": [" + (r + ", ").repeat(4) + r + "]}");
        assertTrue(e.getMessage().contains("paginas[2].rotulos") && e.getMessage().contains("tem 5"), e.getMessage());
        e = guiaComPagina(3, "{\"id\": \"rede_vapor\", \"abre_com\": [], \"tipo\": \"fluxo\", \"fluxo\": [\"vaporescama:tubo\", \"vaporescama:valvula\"], \"rotulos\": [" + r + "]}");
        assertTrue(e.getMessage().contains("paginas[3].rotulos") && e.getMessage().contains("maquina"), e.getMessage());
    }

    /** A grade do índice: 25 por página, nada fora dos 104×138 da página do livro (TASK-0049: transbordava com 31). */
    @Test
    void indicePaginado() {
        int[][] casos = {{0, 0}, {25, 1}, {26, 2}, {31, 2}, {51, 3}};
        for (int[] c : casos) {
            assertEquals(c[1], Indice.paginas(c[0]), c[0] + " ícones");
            for (int i = 0; i < c[0]; i++) {
                var pos = Indice.posicao(i);
                assertTrue(pos.pagina() < c[1], "ícone " + i + " de " + c[0] + " na página " + pos.pagina());
                assertTrue(pos.x() >= 0 && pos.x() + Indice.ICONE <= 104 && pos.y() >= 0 && pos.y() + Indice.ICONE <= 138,
                        "ícone " + i + " fora da página: " + pos);
            }
        }
        assertEquals(new Indice.Posicao(1, 0, 0), Indice.posicao(25), "o 26º abre a segunda página");
        assertEquals(new Indice.Posicao(0, 4 * Indice.PASSO, 4 * Indice.PASSO), Indice.posicao(24));
    }

    @Test
    void jsonDoModCarrega() throws IOException {
        var r = regrasDoMod();
        assertEquals(Set.of("artilheiro", "cacador", "engenheiro"), r.classes().keySet());
        assertEquals(Descobertas.TIPOS, r.xpPorTipo().keySet());
        assertTrue(r.tetoSecundaria() >= 1 && r.tetoSecundaria() < Progressao.MAXIMO);
        assertEquals(10, r.tetoSecundaria(), "PLAN-0038: a secundária vai até o 10");
        assertEquals(0.5, r.parteFatorPorJogador(), 1e-9);
        assertEquals(0.5, r.partePiso(), 1e-9);
    }

    private static void erro(String arquivo, String campo, java.util.function.Consumer<JsonObject> estragar) throws IOException {
        var m = arquivosDoMod();
        var id = ResourceLocation.fromNamespaceAndPath("vaporescama", arquivo);
        JsonObject j = m.get(id).deepCopy().getAsJsonObject();
        estragar.accept(j);
        m.put(id, j);
        var e = assertThrows(IllegalArgumentException.class, () -> DadosRpg.ler(m));
        assertTrue(e.getMessage().contains("rpg/" + arquivo + ".json") && e.getMessage().contains("campo '" + campo + "'"), e.getMessage());
    }

    @Test
    void erroDizArquivoECampo() throws IOException {
        erro("progressao", "curva", j -> j.remove("curva"));
        erro("progressao", "curva", j -> j.getAsJsonArray("curva").set(3, new com.google.gson.JsonPrimitive(10)));
        erro("progressao", "xp_por_tipo.covil", j -> j.getAsJsonObject("xp_por_tipo").remove("covil"));
        erro("progressao", "xp_por_tipo.conquista", j -> j.getAsJsonObject("xp_por_tipo").addProperty("conquista", 5));
        erro("progressao", "teto_secundaria", j -> j.addProperty("teto_secundaria", 21));
        erro("progressao", "parte_piso", j -> j.addProperty("parte_piso", 1.5));
        erro("progressao", "parte_fator_por_jogador", j -> j.addProperty("parte_fator_por_jogador", -0.5));
        erro("classe/cacador", "perks.voar", j -> j.getAsJsonObject("perks").add("voar", new JsonObject()));
        erro("classe/engenheiro", "perks.economia_vapor.3", j -> j.getAsJsonObject("perks").getAsJsonObject("economia_vapor").addProperty("3", 1.5));
        erro("classe/cacador", "perks.dano_parte.21", j -> j.getAsJsonObject("perks").getAsJsonObject("dano_parte").addProperty("21", 0.5));
        erro("classe/artilheiro", "perks.tombo_bala.4", j -> j.getAsJsonObject("perks").getAsJsonObject("tombo_bala").addProperty("4", 1.5));
    }

    @Test
    void cargaComErroMantemAAnterior() throws IOException {
        DadosRpg.limpar();
        DadosRpg.carregar(arquivosDoMod());
        var antes = DadosRpg.regras();
        assertNotNull(antes);
        var m = arquivosDoMod();
        m.get(ResourceLocation.fromNamespaceAndPath("vaporescama", "progressao")).getAsJsonObject().remove("curva");
        DadosRpg.carregar(m);
        assertSame(antes, DadosRpg.regras(), "a carga com erro trocou os números");
        DadosRpg.limpar();
    }
}
