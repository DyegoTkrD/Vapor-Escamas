package io.github.dyegotkrd.vaporescama.vapor;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VaporTest {
    private static final double E = 1e-9;

    @Test
    void pressaoEVaporDivididoPeloVolume() {
        assertEquals(2.5, new RedeVapor(4, 10).pressao(), E);
        assertEquals(0, new RedeVapor(0, 10).pressao(), E);
    }

    @Test
    void fundirConservaVaporEVolume() {
        RedeVapor r = RedeVapor.fundir(List.of(new RedeVapor(2, 10), new RedeVapor(6, 2)));
        assertEquals(8, r.volume(), E);
        assertEquals(12, r.vapor(), E);
        assertEquals(1.5, r.pressao(), E);
    }

    @Test
    void dividirRepartePeloVolumeEMantemAPressao() {
        List<RedeVapor> partes = new RedeVapor(8, 16).dividir(List.of(2.0, 6.0));
        assertEquals(4, partes.get(0).vapor(), E);
        assertEquals(12, partes.get(1).vapor(), E);
        assertEquals(2, partes.get(0).pressao(), E);
        assertEquals(2, partes.get(1).pressao(), E);
    }

    @Test
    void retirarNaoPassaDoQueExiste() {
        RedeVapor r = new RedeVapor(1, 3);
        assertEquals(3, r.retirar(5), E);
        assertEquals(0, r.vapor(), E);
    }

    @Test
    void valvulaSeguraAPressaoNoLimite() {
        RedeVapor r = new RedeVapor(4, 40);
        assertEquals(20, r.aliviarAcima(5), E);
        assertEquals(5, r.pressao(), E);
        assertEquals(0, r.aliviarAcima(5), E);
    }

    @Test
    void faixaNasBordas() {
        FaixaTrabalho f = new FaixaTrabalho(1, 4, 6);
        assertEquals(FaixaTrabalho.Estado.PARADA, f.estado(0.99));
        assertEquals(FaixaTrabalho.Estado.FUNCIONANDO, f.estado(1));
        assertEquals(FaixaTrabalho.Estado.FUNCIONANDO, f.estado(4));
        assertEquals(FaixaTrabalho.Estado.VAZANDO, f.estado(4.01));
        assertEquals(FaixaTrabalho.Estado.ESTOURO, f.estado(6));
        assertThrows(IllegalArgumentException.class, () -> new FaixaTrabalho(5, 4, 6));
    }

    @Test
    void caldeiraSemCombustivelEsfria() {
        SimCaldeira c = new SimCaldeira(2, 1, 10, 4);
        c.abastecer(5);
        for (int i = 0; i < 5; i++) {
            c.tick();
        }
        assertEquals(10, c.calor(), E);
        assertEquals(3.6, c.tick(), E); // sem combustível: calor 9 de 10, produção 4 * 0.9
        assertEquals(9, c.calor(), E);
    }

    @Test
    void caldeiraComValvulaNaoPassaDoLimite() {
        SimCaldeira c = new SimCaldeira(5, 1, 100, 10);
        c.abastecer(10_000);
        RedeVapor rede = new RedeVapor(10, 0);
        for (int i = 0; i < 1_000; i++) {
            rede.adicionar(c.tick());
            rede.aliviarAcima(3);
            assertTrue(rede.pressao() <= 3 + E);
        }
        assertEquals(3, rede.pressao(), E);
    }

    /** PLAN-0009: fator da pressão nas estações; na mínima 1, na máxima o fator máximo, reto entre as duas. */
    @Test
    void fatorDaPressaoNaFaixa() {
        FaixaTrabalho f = new FaixaTrabalho(2, 10, 12);
        assertEquals(1, f.fatorPressao(2, 2), E);
        assertEquals(2, f.fatorPressao(10, 2), E);
        assertEquals(1.5, f.fatorPressao(6, 2), E);
        assertEquals(2, f.fatorPressao(11, 2), E, "vazando fica no máximo");
        assertEquals(1, f.fatorPressao(1, 2), E);
        assertEquals(3.5, f.fatorPressao(6, 6), E);
        assertEquals(3, new FaixaTrabalho(4, 4, 8).fatorPressao(4, 3), E, "faixa de um ponto");
    }

    /** PLAN-0011: o pressao_extra soma na máxima e no estouro; a mínima fica. */
    @Test
    void faixaComExtra() {
        var f = new FaixaTrabalho(2, 9, 12).comExtra(3);
        assertEquals(new FaixaTrabalho(2, 12, 15), f);
        assertEquals(FaixaTrabalho.Estado.FUNCIONANDO, f.estado(11));
        assertEquals(FaixaTrabalho.Estado.VAZANDO, f.estado(13));
        assertEquals(FaixaTrabalho.Estado.ESTOURO, f.estado(15));
    }

    /** PLAN-0022: rede volume 10, teto 15, vapor 170 (pressão 17): vaza 5% do excesso de 20. */
    @Test
    void vazaAcimaDoTeto() {
        RedeVapor r = new RedeVapor(10, 170);
        r.definirTeto(15);
        assertEquals(RedeVapor.Teto.VAZOU, r.tickTeto(0.05, 100));
        assertEquals(169, r.vapor(), E);
    }

    @Test
    void estouraNoCentesimoTickSeguido() {
        RedeVapor r = new RedeVapor(10, 1_000);
        r.definirTeto(15);
        for (int i = 1; i < 100; i++) {
            assertEquals(RedeVapor.Teto.VAZOU, r.tickTeto(0, 100), "tick " + i);
        }
        assertEquals(RedeVapor.Teto.ESTOUROU, r.tickTeto(0, 100));
        assertEquals(RedeVapor.Teto.VAZOU, r.tickTeto(0, 100), "depois do estouro o prazo recomeça");
    }

    /**
     * Revisão do PLAN-0022: sem fonte, o vazamento devolve a rede ao teto antes do prazo (16 com teto 15, volume 10:
     * 0,5 por tick, 20 ticks) e nada estoura. Só a fração do excesso nunca chegava, e a rede estourava no centésimo.
     */
    @Test
    void semFonteOVazamentoVoltaAoTetoENaoEstoura() {
        RedeVapor r = new RedeVapor(10, 160);
        r.definirTeto(15);
        int ticks = 0;
        RedeVapor.Teto t;
        while ((t = r.tickTeto(0.05, 100)) == RedeVapor.Teto.VAZOU) {
            ticks++;
        }
        assertEquals(RedeVapor.Teto.NADA, t, "depois de " + ticks + " ticks");
        assertEquals(20, ticks);
        assertEquals(150, r.vapor(), E);
    }

    @Test
    void contadorZeraAbaixoDoTeto() {
        RedeVapor r = new RedeVapor(10, 1_000);
        r.definirTeto(15);
        for (int i = 0; i < 99; i++) {
            r.tickTeto(0, 100);
        }
        r.retirar(1_000 - 100); // pressão 10
        assertEquals(RedeVapor.Teto.NADA, r.tickTeto(0, 100));
        r.adicionar(900);
        assertEquals(RedeVapor.Teto.VAZOU, r.tickTeto(0, 100));
    }

    @Test
    void noTetoExatoNadaAcontece() {
        RedeVapor r = new RedeVapor(10, 150);
        r.definirTeto(15);
        assertEquals(RedeVapor.Teto.NADA, r.tickTeto(0.05, 1));
        assertEquals(150, r.vapor(), E);
    }

    @Test
    void redeSemTetoNuncaVaza() {
        RedeVapor r = new RedeVapor(1, 1e9);
        assertEquals(RedeVapor.Teto.NADA, r.tickTeto(1, 1));
    }

    @Test
    void fundirFicaComOMenorTeto() {
        RedeVapor forte = new RedeVapor(9, 0), fraca = new RedeVapor(1, 0);
        forte.definirTeto(33);
        fraca.definirTeto(15);
        assertEquals(15, RedeVapor.fundir(List.of(forte, fraca)).teto(), E);
        assertEquals(15, RedeVapor.fundir(List.of(fraca, forte)).teto(), E);
    }

    /** PLAN-0022, redutor: forte a 20, fraca vazia; a fraca chega à saída 8 e não passa, por mais passagens que haja. */
    @Test
    void redutorEncheAteASaidaENaoPassa() {
        RedeVapor forte = new RedeVapor(10, 200), fraca = new RedeVapor(2, 0);
        assertEquals(4, Redutor.passar(forte, fraca, 8, 4), E);
        for (int i = 0; i < 10; i++) {
            Redutor.passar(forte, fraca, 8, 4);
        }
        assertEquals(8, fraca.pressao(), E);
        assertEquals(200 - 16, forte.vapor(), E, "o vapor só muda de rede");
    }

    @Test
    void redutorNaoVolta() {
        RedeVapor forte = new RedeVapor(2, 10), fraca = new RedeVapor(2, 16); // forte a 5, fraca a 8
        assertEquals(0, Redutor.passar(forte, fraca, 8, 100), E);
        assertEquals(10, forte.vapor(), E);
        assertEquals(16, fraca.vapor(), E);
    }

    @Test
    void redutorNaoSecaAForte() {
        RedeVapor forte = new RedeVapor(4, 36), fraca = new RedeVapor(4, 0); // forte a 9, volumes iguais
        Redutor.passar(forte, fraca, 8, 100);
        assertEquals(8, forte.pressao(), E);
        assertEquals(4, fraca.vapor(), E);
    }

    @Test
    void redutorNaMesmaRedeNaoMove() {
        RedeVapor r = new RedeVapor(4, 80);
        assertEquals(0, Redutor.passar(r, r, 8, 100), E);
        assertEquals(80, r.vapor(), E);
    }
}
