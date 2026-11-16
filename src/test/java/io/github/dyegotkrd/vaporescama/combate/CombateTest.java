package io.github.dyegotkrd.vaporescama.combate;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class CombateTest {
    private static final Vetor ORIGEM = new Vetor(0, 0, 0);

    private static boolean em(Forma f, double x, double y, double z) {
        return f.contem(ORIGEM, 0, new Vetor(x, y, z)); // yaw 0: frente = +Z, direita = -X
    }

    @Test
    void conePelaBorda() {
        Forma cone = new Forma.Cone(5, 60, 0, 2);
        assertTrue(em(cone, 0, 1, 5));         // na ponta
        assertFalse(em(cone, 0, 1, 5.01));     // logo além
        assertTrue(em(cone, -2.4, 1, 4.2));    // perto da borda do ângulo (29,7°), a 4,8 blocos
        assertFalse(em(cone, -2.6, 1, 4.2));   // fora do ângulo (31,8°), a 4,9 blocos
        assertFalse(em(cone, 0, 1, -1));       // atrás
        assertFalse(em(cone, 0, 2.5, 3));      // acima
    }

    @Test
    void arcoPegaAtrasENaoNaFrente() {
        Forma cauda = new Forma.Arco(1, 5, 180, 120, 2);
        assertTrue(em(cauda, 0, 0.5, -3));
        assertFalse(em(cauda, 0, 0.5, 3));
        assertFalse(em(cauda, 0, 0.5, -0.5));  // dentro do raio interno
        assertFalse(em(cauda, 0, 0.5, -5.5));  // além do externo
    }

    /** A varrida do caldrax.json do mod (PLAN-0014): pega atrás e dos dois lados, e não na frente da cabeça. */
    @Test
    void varridaPegaLadosETrasENaoAFrente() throws Exception {
        var r = CombateTest.class.getResourceAsStream("/data/vaporescama/monstro/caldrax.json");
        assertNotNull(r);
        DadosMonstro.Criatura c;
        try (var leitor = new java.io.InputStreamReader(r, java.nio.charset.StandardCharsets.UTF_8)) {
            c = DadosMonstro.ler("caldrax", com.google.gson.JsonParser.parseReader(leitor).getAsJsonObject());
        }
        Forma cauda = c.ataques().get("cauda").forma();
        assertTrue(em(cauda, 0, 0.5, -3), "atrás");
        assertTrue(em(cauda, 3, 0.5, 0), "à esquerda");
        assertTrue(em(cauda, -3, 0.5, 0), "à direita");
        assertFalse(em(cauda, 0, 0.5, 3), "na frente");
        // o alvo fica a cauda_desvio_aviso graus da frente: tem de cair dentro do arco, nos dois sentidos
        double desvio = Math.toRadians(c.numero("cauda_desvio_aviso"));
        assertTrue(em(cauda, 3 * Math.sin(desvio), 0.5, 3 * Math.cos(desvio)), "o alvo do aviso fica fora do arco");
        assertTrue(em(cauda, -3 * Math.sin(desvio), 0.5, 3 * Math.cos(desvio)), "o alvo do aviso fica fora do arco (outro lado)");
    }

    /** Parte em grupo (PLAN-0014): escalar mantém a fração de vida e o número de golpes até quebrar. */
    @Test
    void parteEscalaMantendoAFracao() {
        Parte p = new Parte("chifre", 40, 0, false, 2);
        p.receber(new Golpe(10, true, Golpe.Tipo.OUTRO, 0));
        p.escalar(2.5);
        assertEquals(100, p.vidaMaxima(), 1e-9);
        assertEquals(75, p.vida(), 1e-9);
        p.escalar(1);
        assertEquals(30, p.vida(), 1e-9);
    }

    @Test
    void contribuicaoMinima() {
        assertTrue(Regras.contribuiu(10, 200, 0.05));
        assertFalse(Regras.contribuiu(9.9, 200, 0.05));
        assertTrue(Regras.contribuiu(0, 200, 0));
    }

    @Test
    void linhaDaInvestida() {
        Forma linha = new Forma.Linha(8, 3, 3);
        assertTrue(em(linha, 1.5, 1, 8));
        assertFalse(em(linha, 1.6, 1, 4));
        assertFalse(em(linha, 0, 1, -0.1));
    }

    @Test
    void caixaGiraComOMonstro() {
        Forma caixa = new Forma.Caixa(2, 1, 0, 1, 1, 1);
        assertTrue(caixa.contem(ORIGEM, 0, new Vetor(0, 1, 2)));
        assertFalse(caixa.contem(ORIGEM, 0, new Vetor(2, 1, 0)));
        assertTrue(caixa.contem(ORIGEM, -90, new Vetor(2, 1, 0))); // yaw -90 olha para +X
    }

    @Test
    void cicloDeAtaqueEmTicksExatos() {
        var a = new RegistroAtaque("cauda", 16, 4, 20, 1, 3, new Forma.Linha(1, 1, 1), 5, false);
        var m = new MaquinaEstadosChefe();
        assertEquals("telegraph.cauda", m.iniciar(a));
        assertNull(m.iniciar(a), "não começa outro no meio");
        List<String> anims = new ArrayList<>();
        List<Integer> janela = new ArrayList<>();
        for (int t = 1; t <= 40; t++) {
            String s = m.tick();
            if (s != null) anims.add(t + ":" + s);
            if (m.janelaAtiva()) janela.add(t);
        }
        assertEquals(List.of("16:attack.cauda", "20:recover.cauda", "40:idle"), anims);
        assertEquals(List.of(17, 18), janela);
        assertEquals(MaquinaEstadosChefe.Estado.OCIOSO, m.estado());
    }

    @Test
    void tomboInterrompeQualquerEstado() {
        var a = new RegistroAtaque("investida", 20, 16, 24, 0, 16, new Forma.Linha(1, 1, 1), 8, true);
        var m = new MaquinaEstadosChefe();
        m.iniciar(a);
        m.tick();
        assertEquals("stagger", m.tombar(10));
        assertFalse(m.janelaAtiva());
        for (int t = 1; t < 10; t++) assertNull(m.tick());
        assertEquals("idle", m.tick());
    }

    @Test
    void janelaForaDoGolpeERecusada() {
        assertThrows(IllegalArgumentException.class, () -> new RegistroAtaque("x", 1, 4, 1, 2, 6, new Forma.Linha(1, 1, 1), 1, false));
    }

    @Test
    void parteSoQuebraComJogador() {
        Parte chifre = new Parte("chifre", 10, 0, false, 2);
        assertEquals(Parte.Resultado.IGNORADO, chifre.receber(new Golpe(50, false, Golpe.Tipo.OUTRO, 0)));
        assertEquals(10, chifre.vida());
        assertEquals(Parte.Resultado.DANO, chifre.receber(new Golpe(4, true, Golpe.Tipo.MARTELO, 0)));
        assertEquals(1, chifre.estagio());
        assertEquals(Parte.Resultado.QUEBROU, chifre.receber(new Golpe(6, true, Golpe.Tipo.MARTELO, 0)));
        assertEquals(3, chifre.estagio());
        assertEquals(Parte.Resultado.IGNORADO, chifre.receber(new Golpe(6, true, Golpe.Tipo.MARTELO, 0)));
    }

    @Test
    void martelonaoDecepaCauda() {
        Parte cauda = new Parte("cauda", 10, 0, true, 2);
        assertEquals(Parte.Resultado.IGNORADO, cauda.receber(new Golpe(20, true, Golpe.Tipo.MARTELO, 5)));
        assertEquals(Parte.Resultado.QUEBROU, cauda.receber(new Golpe(20, true, Golpe.Tipo.LAMINA, 5)));
    }

    @Test
    void armaFracaRicocheteiaEmParteDura() {
        Parte placa = new Parte("placa", 10, 1, false, 2);
        assertEquals(Parte.Resultado.RICOCHETE, placa.receber(new Golpe(5, true, Golpe.Tipo.LAMINA, 0)));
        assertEquals(10, placa.vida());
        assertEquals(Parte.Resultado.DANO, placa.receber(new Golpe(5, true, Golpe.Tipo.LAMINA, 1)));
        assertEquals(1.0, Regras.ricochete(10, 0.1), 1e-9);
    }

    @Test
    void tetoEEscalaDeVida() {
        assertEquals(16, Regras.comTeto(100, 200, 0.08), 1e-9);
        assertEquals(5, Regras.comTeto(5, 200, 0.08), 1e-9);
        assertEquals(200, Regras.vidaParaJogadores(200, 1, 0.5), 1e-9);
        assertEquals(400, Regras.vidaParaJogadores(200, 3, 0.5), 1e-9);
    }

    @Test
    void escolhaRespeitaDistanciaENaoRepeteTresVezes() {
        var opcoes = List.of(new Regras.Opcao("cauda", 0, 4, 1), new Regras.Opcao("investida", 0, 30, 1),
                new Regras.Opcao("jato", 4, 12, 1));
        Random r = new Random(1);
        for (int i = 0; i < 200; i++) {
            String perto = Regras.escolher(opcoes, 2, List.of(), r);
            assertNotEquals("jato", perto);
            String longe = Regras.escolher(opcoes, 20, List.of(), r);
            assertEquals("investida", longe);
            assertNotEquals("cauda", Regras.escolher(opcoes, 2, List.of("cauda", "cauda"), r));
        }
        assertNull(Regras.escolher(opcoes, 50, List.of(), r));
    }
}
