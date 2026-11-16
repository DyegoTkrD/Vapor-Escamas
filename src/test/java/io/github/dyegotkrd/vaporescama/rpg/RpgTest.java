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

    private static final Progressao CURVA = new Progressao(List.of(0, 20, 50, 85, 125, 170, 220, 270, 325, 380));

    @Test
    void nivelNoLimiteExatoDeCadaNivel() {
        assertEquals(1, CURVA.nivel(0));
        for (int n = 2; n <= 10; n++) {
            int limite = CURVA.curva().get(n - 1);
            assertEquals(n, CURVA.nivel(limite), "no limite do nível " + n);
            assertEquals(n - 1, CURVA.nivel(limite - 1), "um abaixo do limite do nível " + n);
        }
        assertEquals(10, CURVA.nivel(100_000), "acima do máximo fica no 10");
        assertEquals(-1, CURVA.proximo(10));
        assertEquals(380, CURVA.inicio(10));
    }

    @Test
    void curvaNaoCrescenteRecusada() {
        assertThrows(IllegalArgumentException.class, () -> new Progressao(List.of(0, 20, 20, 85, 125, 170, 220, 270, 325, 380)));
        assertThrows(IllegalArgumentException.class, () -> new Progressao(List.of(5, 20, 50, 85, 125, 170, 220, 270, 325, 380)));
        assertThrows(IllegalArgumentException.class, () -> new Progressao(List.of(0, 20)));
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
        assertEquals(List.of("inicio"), Guia.abertas(paginas, Set.of()).stream().map(Guia.Pagina::id).toList());
        assertEquals(List.of("inicio", "caldeira", "montagem"), Guia.abertas(paginas, Set.of("maquina:bancada_ajuste", "maquina:caldeira"))
                .stream().map(Guia.Pagina::id).toList(), "montagem abre com uma das duas chaves");
        var e = assertThrows(IllegalArgumentException.class, () -> Guia.ler(JsonParser.parseString("{\"paginas\": [{\"id\": \"x\"}]}")));
        assertTrue(e.getMessage().contains("paginas[0].abre_com"), e.getMessage());
    }

    @Test
    void jsonDoModCarrega() throws IOException {
        var r = regrasDoMod();
        assertEquals(Set.of("cacador", "engenheiro"), r.classes().keySet());
        assertEquals(Descobertas.TIPOS, r.xpPorTipo().keySet());
        assertTrue(r.tetoSecundaria() >= 1 && r.tetoSecundaria() < Progressao.MAXIMO);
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
        erro("progressao", "teto_secundaria", j -> j.addProperty("teto_secundaria", 11));
        erro("progressao", "parte_piso", j -> j.addProperty("parte_piso", 1.5));
        erro("progressao", "parte_fator_por_jogador", j -> j.addProperty("parte_fator_por_jogador", -0.5));
        erro("classe/cacador", "perks.voar", j -> j.getAsJsonObject("perks").add("voar", new JsonObject()));
        erro("classe/engenheiro", "perks.economia_vapor.3", j -> j.getAsJsonObject("perks").getAsJsonObject("economia_vapor").addProperty("3", 1.5));
        erro("classe/cacador", "perks.dano_parte.11", j -> j.getAsJsonObject("perks").getAsJsonObject("dano_parte").addProperty("11", 0.5));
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
