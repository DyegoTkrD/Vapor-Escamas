package io.github.dyegotkrd.vaporescama.entidade;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Regras de spawn da ave e do lagarto, com o caso positivo que o GameTest não alcança (revisão do PLAN-0010, rodada 1). */
class RegraSpawnTest {
    @Test
    void aveNasceAoArLivreDeNoite() {
        assertTrue(RegraSpawn.ave(false, true, true, true), "ao ar livre, no escuro, em chão de mob");
        assertFalse(RegraSpawn.ave(false, false, true, true), "sob teto");
        assertFalse(RegraSpawn.ave(false, true, false, true), "de dia (claro)");
        assertFalse(RegraSpawn.ave(true, true, true, true), "no pacífico");
        assertFalse(RegraSpawn.ave(false, true, true, false), "fora do chão de mob");
    }

    @Test
    void lagartoNaPenumbraPertoDeLava() {
        assertTrue(RegraSpawn.lagarto(false, true, 3, 7, () -> true), "ponto escuro com lava no raio");
        assertTrue(RegraSpawn.lagarto(false, true, 7, 7, () -> true), "no limite da luz");
        assertFalse(RegraSpawn.lagarto(false, true, 14, 7, () -> true), "ponto claro ao lado da lava");
        assertFalse(RegraSpawn.lagarto(false, true, 0, 7, () -> false), "sem lava");
        assertFalse(RegraSpawn.lagarto(true, true, 0, 7, () -> true), "no pacífico");
        assertFalse(RegraSpawn.lagarto(false, false, 0, 7, () -> true), "fora do chão de mob");
        assertFalse(RegraSpawn.lagarto(false, true, 14, 7, () -> { throw new AssertionError("varreu a lava num ponto claro"); }),
                "a varredura de lava é a última conta");
    }

    /** PLAN-0028: o tecelão só na caverna (abaixo do limite e sem céu); o escuro, que sorteia, por último. */
    @Test
    void tecelaoNaCavernaNoEscuro() {
        assertTrue(RegraSpawn.tecelao(40, 40, false, () -> true), "no limite, sem céu, no escuro");
        assertFalse(RegraSpawn.tecelao(41, 40, false, () -> true), "acima do limite");
        assertFalse(RegraSpawn.tecelao(10, 40, true, () -> true), "vendo o céu");
        assertFalse(RegraSpawn.tecelao(10, 40, false, () -> false), "na luz");
        assertFalse(RegraSpawn.tecelao(41, 40, false, () -> { throw new AssertionError("sorteou o escuro acima do limite"); }),
                "o escuro é a última conta");
    }

    /** PLAN-0028: o zangão é a ave com a luz invertida: ao ar livre e de dia. */
    @Test
    void zangaoNasceAoArLivreDeDia() {
        assertTrue(RegraSpawn.zangao(false, true, false, true), "ao ar livre, no claro, em chão de mob");
        assertFalse(RegraSpawn.zangao(false, true, true, true), "de noite (escuro)");
        assertFalse(RegraSpawn.zangao(false, false, false, true), "sob teto");
        assertFalse(RegraSpawn.zangao(true, true, false, true), "no pacífico");
        assertFalse(RegraSpawn.zangao(false, true, false, false), "fora do chão de mob");
    }

    /** PLAN-0028: o verme só abaixo do limite, sobre chão que cava e no escuro; o escuro, que sorteia, por último. */
    @Test
    void vermeNoFundoSobreChaoQueCava() {
        assertTrue(RegraSpawn.verme(0, 0, true, () -> true), "no limite, sobre pedra, no escuro");
        assertFalse(RegraSpawn.verme(1, 0, true, () -> true), "acima do limite");
        assertFalse(RegraSpawn.verme(-30, 0, false, () -> true), "sobre chão que não cava");
        assertFalse(RegraSpawn.verme(-30, 0, true, () -> false), "na luz");
        assertFalse(RegraSpawn.verme(-30, 0, false, () -> { throw new AssertionError("sorteou o escuro sobre tábua"); }), "o escuro é a última conta");
    }

    /** PLAN-0028: o sapo nasce em qualquer luz com água perto; a varredura da água, cara, por último. */
    @Test
    void sapoPertoDaAgua() {
        assertTrue(RegraSpawn.sapo(false, true, () -> true), "com água perto, em chão de mob");
        assertFalse(RegraSpawn.sapo(false, true, () -> false), "sem água perto");
        assertFalse(RegraSpawn.sapo(true, true, () -> true), "no pacífico");
        assertFalse(RegraSpawn.sapo(false, false, () -> { throw new AssertionError("varreu a água fora do chão de mob"); }), "a água é a última conta");
    }

    /** PLAN-0029: coluna de água rasa demais nega (a piranha pede 2); no pacífico, nunca. */
    @Test
    void aguaPelaProfundidade() {
        assertFalse(RegraSpawn.agua(false, 1, 2), "um bloco de água, mínimo 2");
        assertTrue(RegraSpawn.agua(false, 2, 2), "dois blocos, mínimo 2");
        assertFalse(RegraSpawn.agua(true, 5, 2), "no pacífico");
    }

    @Test
    void varreduraSoNoChunkNaGeracao() {
        assertArrayEquals(new int[] {8, 32}, RegraSpawn.faixa(20, 12, false), "spawn natural: raio inteiro");
        assertArrayEquals(new int[] {16, 31}, RegraSpawn.faixa(20, 12, true), "geração: só o chunk 16–31");
        assertArrayEquals(new int[] {-16, -1}, RegraSpawn.faixa(-3, 20, true), "geração, coordenada negativa: chunk −16 a −1");
    }
}
