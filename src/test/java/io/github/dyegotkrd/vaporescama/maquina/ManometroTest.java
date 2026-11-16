package io.github.dyegotkrd.vaporescama.maquina;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Faixa do manômetro para quem não vê o número (PLAN-0011): os limites contam como "ok". */
class ManometroTest {
    @Test
    void faixaNosLimites() {
        assertEquals(ManometroBlock.Faixa.BAIXA, ManometroBlock.faixa(1.99, 2, 9));
        assertEquals(ManometroBlock.Faixa.OK, ManometroBlock.faixa(2, 2, 9));
        assertEquals(ManometroBlock.Faixa.OK, ManometroBlock.faixa(9, 2, 9));
        assertEquals(ManometroBlock.Faixa.ALTA, ManometroBlock.faixa(9.01, 2, 9));
        assertEquals(ManometroBlock.Faixa.BAIXA, ManometroBlock.faixa(0, 2, 9));
    }
}
