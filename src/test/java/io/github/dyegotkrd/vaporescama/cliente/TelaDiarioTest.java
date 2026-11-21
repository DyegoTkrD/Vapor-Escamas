package io.github.dyegotkrd.vaporescama.cliente;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Rolagem da aba Classe (revisão do PLAN-0038): a rolagem é da folha, cada bloco para onde o resto cabe. */
class TelaDiarioTest {
    private static final int[] DEZ = {10, 10, 10, 10, 10, 10, 10, 10, 10, 10};

    @Test
    void blocoQueCabeNaoRola() {
        // o vizinho longo levou a rolagem a 3; o bloco de 4 perks em 40 cabe inteiro e fica no primeiro
        assertEquals(0, TelaDiario.primeiroDoBloco(3, new int[] {10, 10, 10, 10}, 40), "bloco que cabe perdeu perk com a rolagem do vizinho");
    }

    @Test
    void blocoLongoParaNoUltimoQueCabe() {
        assertEquals(2, TelaDiario.primeiroDoBloco(2, DEZ, 60));
        assertEquals(4, TelaDiario.primeiroDoBloco(9, DEZ, 60), "rolou além de onde o resto cabe");
        assertEquals(0, TelaDiario.primeiroDoBloco(0, DEZ, 60));
    }

    @Test
    void perkMaiorQueOEspacoFicaSozinho() {
        assertEquals(1, TelaDiario.primeiroDoBloco(5, new int[] {10, 50}, 30));
        assertEquals(0, TelaDiario.primeiroDoBloco(5, new int[0], 30));
    }
}
