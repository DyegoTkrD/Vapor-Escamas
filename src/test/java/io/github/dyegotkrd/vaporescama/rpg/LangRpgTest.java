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
}
