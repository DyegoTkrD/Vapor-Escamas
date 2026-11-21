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

    private static final java.util.UUID A = new java.util.UUID(0, 1), B = new java.util.UUID(0, 2), C = new java.util.UUID(0, 3),
            D = new java.util.UUID(0, 4);

    /** XP de parte em grupo (PLAN-0017): chifre de 40, mínimo 5% (2), parte 30, fator 0,5, piso 0,25. */
    private static java.util.Map<java.util.UUID, Integer> repartir(java.util.Map<java.util.UUID, Double> dano, java.util.UUID quebrou) {
        return Regras.repartirParte(dano, 40, 0.05, quebrou, 30, 0.5, 0.25);
    }

    @Test
    void repartirParte() {
        assertEquals(java.util.Map.of(A, 30), repartir(java.util.Map.of(A, 40.0), A), "solo");
        assertEquals(java.util.Map.of(A, 23, C, 23), repartir(java.util.Map.of(A, 20.0, C, 20.0), C), "dois iguais");
        assertEquals(java.util.Map.of(A, 20, B, 20, C, 20), repartir(java.util.Map.of(A, 10.0, B, 10.0, C, 10.0), C), "três iguais");
        assertEquals(java.util.Map.of(A, 19, B, 19, C, 19, D, 19), repartir(java.util.Map.of(A, 10.0, B, 10.0, C, 10.0, D, 10.0), D), "quatro iguais");
        assertEquals(java.util.Map.of(A, 32, C, 14), repartir(java.util.Map.of(A, 28.0, C, 12.0), C), "70/30");
        // 6% num grupo de quatro: 75 × 0,06 = 4,5, abaixo do piso de 7,5
        assertEquals(8, repartir(java.util.Map.of(A, 12.4, B, 12.4, C, 12.8, D, 2.4), A).get(D), "piso");
        assertEquals(java.util.Map.of(A, 30), repartir(java.util.Map.of(A, 39.0, B, 1.0), A), "abaixo do mínimo não entra nem conta no n");
        assertEquals(java.util.Set.of(A, B), repartir(java.util.Map.of(A, 38.0, B, 2.0), A).keySet(), "no limite exato (2 = 5% de 40) entra");
        assertEquals(java.util.Set.of(A), repartir(java.util.Map.of(A, 38.01, B, 1.99), A).keySet(), "logo abaixo do limite não entra");
        // A passa de 30 aqui: o teto de 30 por chave é do pagamento (ProgressoJogador.ganhar); o piso de C sai do total
        assertEquals(java.util.Map.of(A, 38, C, 8), repartir(java.util.Map.of(A, 39.5, C, 0.5), C), "quem quebrou com dano mínimo entra (no piso)");
        assertEquals(java.util.Map.of(C, 30), repartir(java.util.Map.of(), C), "quem quebrou sem dano registrado (save de antes)");
        var semFator = Regras.repartirParte(java.util.Map.of(A, 20.0, C, 20.0), 40, 0.05, C, 30, 0, 0.25);
        assertEquals(java.util.Map.of(A, 15, C, 15), semFator, "fator 0: os 30 repartidos");
        assertEquals(java.util.Set.of(A, B), Regras.repartirParte(java.util.Map.of(A, 39.9, B, 0.1), 40, 0, A, 30, 0.5, 0.25).keySet(),
                "opção 0: todo mundo que tirou vida entra");
    }

    /**
     * Rodada 1 da revisão: com o piso do JSON (0,5), o apoio de um grupo de quatro com dano 70/10/10/10 recebe 15 e fecha
     * a descoberta em duas quebras; o piso sai do total, que não é ultrapassado. Frações, como o Monstro passa.
     */
    @Test
    void repartirParteDesigualComPisoDoJson() {
        var r = Regras.repartirParte(java.util.Map.of(A, 0.7, B, 0.1, C, 0.1, D, 0.1), 1, 0.05, A, 30, 0.5, 0.5);
        assertEquals(java.util.Set.of(A, B, C, D), r.keySet());
        for (var apoio : java.util.List.of(B, C, D)) {
            assertTrue(r.get(apoio) >= 15, "apoio recebeu " + r.get(apoio));
        }
        assertTrue(r.values().stream().mapToInt(Integer::intValue).sum() <= 75, "a soma passou do total de 75: " + r);
        assertEquals(30, r.get(A), "quem bateu 70%");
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

    /**
     * PLAN-0024: o bote sai do chão de pedra (atrito 0,6 × 0,91) e cai a menos de meio bloco do ponto em N ticks, a 6, 10 e
     * 14 blocos, no plano e com desnível; o pico fica em até 4 blocos. A simulação é a de {@code LivingEntity.travel}.
     */
    @Test
    void saltoCaiNoPontoEmNTicks() {
        double g = 0.08, chao = 0.6 * Salto.ATRITO_AR;
        int ticks = 11;
        for (double dist : new double[] {6, 10, 14}) {
            for (double dy : new double[] {0, 2, -2}) {
                double[] v = Salto.velocidade(dist, dy, ticks, g, chao);
                double[] fim = Salto.posicao(v, ticks, g, chao);
                assertEquals(dist, fim[0], 0.5, "plano a " + dist + " com desnível " + dy);
                assertEquals(dy, fim[1], 0.5, "altura a " + dist + " com desnível " + dy);
                assertTrue(Salto.pico(v, ticks, g, chao) <= 4, "pico " + Salto.pico(v, ticks, g, chao) + " a " + dist);
            }
        }
        // Do ar o primeiro tick não tem o atrito do chão: a mesma distância pede menos velocidade.
        assertTrue(Salto.velocidade(10, 0, ticks, g, Salto.ATRITO_AR)[0] < Salto.velocidade(10, 0, ticks, g, chao)[0]);
    }

    /**
     * PLAN-0032: a bala soma a fração ao acúmulo e não derruba nem acima do limiar; o golpe seguinte de lâmina derruba,
     * mesmo pequeno. A flecha é bala também. Sem bala, a regra de antes: derruba quem chega ao limiar.
     */
    @Test
    void balaPreparaOTomboELaminaDerruba() {
        var t = Regras.tombo(0, 16, Golpe.Tipo.BALA, 0.5, 40);
        assertEquals(8, t.acumulo(), 1e-9);
        assertFalse(t.derruba());
        double acumulo = 0;
        for (int i = 0; i < 20; i++) { // 20 tiros: 160, quatro vezes o limiar
            t = Regras.tombo(acumulo, 16, Golpe.Tipo.BALA, 0.5, 40);
            assertFalse(t.derruba(), "a bala derrubou no tiro " + (i + 1) + " com acúmulo " + t.acumulo());
            acumulo = t.acumulo();
        }
        assertTrue(Regras.tombo(acumulo, 1, Golpe.Tipo.LAMINA, 1, 40).derruba(), "a lâmina depois das balas não derrubou");
        assertTrue(Regras.tombo(39, 1, Golpe.Tipo.MARTELO, 1, 40).derruba(), "golpe que chega ao limiar não derrubou");
        assertFalse(Regras.tombo(38, 1, Golpe.Tipo.LAMINA, 1, 40).derruba(), "derrubou abaixo do limiar");
    }
}
