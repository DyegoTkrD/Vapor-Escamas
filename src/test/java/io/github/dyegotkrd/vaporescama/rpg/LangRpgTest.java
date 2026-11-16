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
