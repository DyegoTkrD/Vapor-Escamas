package io.github.dyegotkrd.vaporescama;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LeitorJsonTest {
    private static LeitorJson ler(String json) {
        return LeitorJson.de(JsonParser.parseString(json));
    }

    private static void erro(String esperado, Runnable leitura) {
        var e = assertThrows(IllegalArgumentException.class, leitura::run);
        assertTrue(e.getMessage().startsWith(esperado), e.getMessage());
    }

    @Test
    void faltandoDizOCaminho() {
        LeitorJson l = ler("{\"ataques\": {\"cauda\": {\"forma\": {}}}}");
        erro("campo 'ataques.cauda.forma.alcance' faltando", () -> l.objeto("ataques").objeto("cauda").objeto("forma").numero("alcance"));
    }

    @Test
    void tipoErradoDizOCaminho() {
        LeitorJson l = ler("{\"a\": {\"n\": \"um\", \"b\": 1, \"t\": 2, \"o\": 3}}");
        erro("campo 'a.n' não é número", () -> l.objeto("a").numero("n"));
        erro("campo 'a.b' não é true nem false", () -> l.objeto("a").booleano("b"));
        erro("campo 'a.t' não é texto", () -> l.objeto("a").texto("t"));
        erro("campo 'a.o' não é objeto", () -> l.objeto("a").objeto("o"));
        erro("campo 'a.o' não é lista", () -> l.objeto("a").lista("o"));
    }

    @Test
    void foraDaFaixaDizOCaminho() {
        LeitorJson l = ler("{\"x\": {\"neg\": -1, \"fr\": 2, \"zero\": 0}}");
        erro("campo 'x.neg' fora da faixa", () -> l.objeto("x").numero("neg"));
        erro("campo 'x.fr' fora da faixa", () -> l.objeto("x").fracao("fr"));
        erro("campo 'x.zero' precisa ser maior que 0", () -> l.objeto("x").positivo("zero"));
        erro("campo 'x.zero' fora da faixa", () -> l.objeto("x").inteiro("zero", 1));
        assertEquals(-1, l.objeto("x").real("neg"));
    }

    @Test
    void inteiroComFracaoDizOCaminho() {
        LeitorJson l = ler("{\"duracao\": 1.5, \"escolha\": [{\"peso\": 1}, {\"peso\": 2.5}], \"janela\": [0, 1.5]}");
        erro("campo 'duracao' precisa ser inteiro", () -> l.inteiro("duracao", 1));
        erro("campo 'escolha[1].peso' precisa ser inteiro", () -> l.lista("escolha").get(1).inteiro("peso", 0));
        erro("campo 'janela[1]' precisa ser inteiro", () -> l.inteiros("janela", 2, 0));
        erro("campo 'janela' precisa de 3 números", () -> l.inteiros("janela", 3, 0));
    }

    @Test
    void valoresValidosPassam() {
        LeitorJson l = ler("{\"n\": 2.5, \"i\": 3, \"b\": true, \"t\": \"cone\", \"j\": [1, 4]}");
        assertEquals(2.5, l.numero("n"));
        assertEquals(3, l.inteiro("i", 1));
        assertTrue(l.booleano("b"));
        assertEquals("cone", l.texto("t"));
        assertArrayEquals(new int[]{1, 4}, l.inteiros("j", 2, 0));
    }
}
