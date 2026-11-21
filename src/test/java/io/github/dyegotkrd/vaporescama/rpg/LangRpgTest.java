package io.github.dyegotkrd.vaporescama.rpg;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.*;

/** Lang gerado (PLAN-0011): as duas línguas com as mesmas chaves, e texto para cada página do Guia, classe e perk. */
class LangRpgTest {
    private static JsonObject lang(String l) throws IOException {
        return JsonParser.parseString(Files.readString(AlcanceNivelTest.recurso("/assets/vaporescama/lang/" + l + ".json"))).getAsJsonObject();
    }

    @Test
    void duasLinguasComTextoParaTudo() throws IOException {
        var pt = lang("pt_br");
        var en = lang("en_us");
        assertEquals(pt.keySet(), en.keySet(), "pt_br e en_us com chaves diferentes");
        for (var p : Guia.ler(JsonParser.parseString(Files.readString(AlcanceNivelTest.GUIA)))) {
            for (String campo : new String[] {".titulo", ".texto"}) {
                assertTrue(pt.has("vaporescama.diario.guia." + p.id() + campo), "sem texto: página " + p.id() + campo);
            }
        }
        var regras = RpgTest.regrasDoMod();
        regras.classes().forEach((c, cl) -> {
            assertTrue(pt.has("vaporescama.classe." + c) && pt.has("vaporescama.classe." + c + ".foco"), "sem texto: classe " + c);
            cl.perks().keySet().forEach(perk -> assertTrue(pt.has("vaporescama.perk." + perk), "sem texto: perk " + perk));
        });
        for (String parte : new String[] {"chifre", "cauda", "caldeira", "carapaca"}) {
            assertTrue(pt.has("vaporescama.parte." + parte), "sem texto: parte " + parte);
        }
    }

    /** Palavra = sequência de letras; número, sinal e {@code %s} não contam (PLAN-0021, decisão e). */
    static int palavras(String texto) {
        var m = java.util.regex.Pattern.compile("\\p{L}+").matcher(texto.replaceAll("%(\\d+\\$)?[sd%]", ""));
        int n = 0;
        while (m.find()) {
            n++;
        }
        return n;
    }

    /**
     * PLAN-0021 (TASK-0052, "muito texto"): página do Guia até 40 palavras, aviso do chefe até 4, foco e perks de uma
     * classe até 40, nas duas línguas. A tabela vai para a saída do teste (o XML do relatório).
     */
    @Test
    void paginasComPoucoTexto() throws IOException {
        var paginas = Guia.ler(JsonParser.parseString(Files.readString(AlcanceNivelTest.GUIA)));
        var regras = RpgTest.regrasDoMod();
        java.util.List<String> erros = new java.util.ArrayList<>();
        for (String l : new String[] {"pt_br", "en_us"}) {
            var lang = lang(l);
            for (var p : paginas) {
                int n = palavras(lang.get("vaporescama.diario.guia." + p.id() + ".texto").getAsString());
                for (var r : p.rotulos()) { // rodada 2: os rótulos da gravura contam na página
                    assertTrue(lang.has("vaporescama.diario.rotulo." + r.chave()), "sem texto em " + l + ": rótulo " + r.chave());
                    int nr = palavras(lang.get("vaporescama.diario.rotulo." + r.chave()).getAsString());
                    if (nr > 4) {
                        erros.add("rótulo '" + r.chave() + "' (" + l + ") tem " + nr + " palavras; máximo 4");
                    }
                    n += nr;
                }
                System.out.printf("%s  página %-14s %3d%n", l, p.id(), n);
                if (n > 40) {
                    erros.add("página '" + p.id() + "' (" + l + ") tem " + n + " palavras; máximo 40");
                }
                for (String a : p.avisos()) {
                    assertTrue(lang.has("vaporescama.diario.aviso." + a), "sem texto em " + l + ": aviso " + a);
                }
            }
            for (var e : lang.entrySet()) {
                if (e.getKey().startsWith("vaporescama.diario.aviso.")) {
                    int n = palavras(e.getValue().getAsString());
                    System.out.printf("%s  aviso  %-14s %3d%n", l, e.getKey().substring(25), n);
                    if (n > 4) {
                        erros.add("aviso '" + e.getKey().substring(25) + "' (" + l + ") tem " + n + " palavras; máximo 4");
                    }
                }
            }
            for (var c : regras.classes().entrySet()) {
                int n = palavras(lang.get("vaporescama.classe." + c.getKey() + ".foco").getAsString());
                for (String perk : c.getValue().perks().keySet()) {
                    n += palavras(lang.get("vaporescama.perk." + perk).getAsString());
                }
                System.out.printf("%s  classe %-14s %3d%n", l, c.getKey(), n);
                if (n > 40) {
                    erros.add("classe '" + c.getKey() + "' (" + l + ") tem " + n + " palavras no foco e perks; máximo 40");
                }
            }
        }
        assertTrue(erros.isEmpty(), String.join("; ", erros));
    }

    /** PLAN-0015: o nome e cada efeito que um reforço do {@code reforco.json} soma tem texto nas duas línguas, e as linhas de uso também. */
    @Test
    void efeitosDosReforcosComTexto() throws IOException {
        var reforcos = JsonParser.parseString(Files.readString(AlcanceNivelTest.recurso("/data/vaporescama/data_maps/item/reforco.json")))
                .getAsJsonObject().getAsJsonObject("values");
        var chaves = new java.util.TreeSet<String>(java.util.List.of("vaporescama.uso.titulo", "vaporescama.uso.reforco", "vaporescama.uso.parte",
                "vaporescama.uso.receita", "vaporescama.uso.receita.parte", "vaporescama.uso.combustivel", "vaporescama.uso.quantidade", "vaporescama.uso.chance"));
        for (var r : reforcos.entrySet()) {
            chaves.add(r.getValue().getAsJsonObject().get("nome").getAsString()); // PLAN-0018: o nome do reforço também
            for (String lado : new String[] {"arma", "armadura"}) {
                var l = r.getValue().getAsJsonObject().getAsJsonObject(lado);
                if (l == null) {
                    continue;
                }
                for (var campo : l.entrySet()) {
                    if (!campo.getKey().equals("habilidades")) {
                        chaves.add("vaporescama.efeito." + campo.getKey());
                        continue;
                    }
                    for (var h : campo.getValue().getAsJsonObject().entrySet()) {
                        if (h.getValue().getAsJsonObject().isEmpty()) {
                            chaves.add("vaporescama.efeito." + h.getKey()); // habilidade sem parâmetro
                        }
                        h.getValue().getAsJsonObject().keySet().forEach(param -> chaves.add("vaporescama.efeito." + h.getKey() + "." + param));
                    }
                }
            }
        }
        assertTrue(chaves.size() > 6, "nenhum efeito lido de reforco.json");
        var pt = lang("pt_br");
        var en = lang("en_us");
        for (String c : chaves) {
            assertTrue(pt.has(c), "sem texto em pt_br: " + c);
            assertTrue(en.has(c), "sem texto em en_us: " + c);
        }
    }
}
