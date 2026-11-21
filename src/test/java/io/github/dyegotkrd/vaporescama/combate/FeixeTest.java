package io.github.dyegotkrd.vaporescama.combate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** PLAN-0035: o feixe da rajada da vespa, em três dimensões, mirado para baixo até o alvo. */
class FeixeTest {
    private static final Vetor ORIGEM = new Vetor(0, 6, 0);
    private static final Vetor PARA_BAIXO = new Vetor(4, -6, 0); // da vespa a 6 de altura até o alvo a 4 de lado

    @Test
    void pegaNoEixoENaBordaENaoFora() {
        assertTrue(Feixe.contem(ORIGEM, PARA_BAIXO, new Vetor(4, 0, 0), 12, 30), "no eixo");
        // 14° fora do eixo, dentro da meia-abertura de 15°
        double r = Math.toRadians(14), eixo = Math.atan2(-6, 4);
        double d = Math.hypot(4, 6);
        assertTrue(Feixe.contem(ORIGEM, PARA_BAIXO, new Vetor(d * Math.cos(eixo + r), 6 + d * Math.sin(eixo + r), 0), 12, 30), "na borda");
        assertFalse(Feixe.contem(ORIGEM, PARA_BAIXO, new Vetor(d * Math.cos(eixo + Math.toRadians(16)), 6 + d * Math.sin(eixo + Math.toRadians(16)), 0), 12, 30), "fora da abertura");
        assertFalse(Feixe.contem(ORIGEM, PARA_BAIXO, new Vetor(-4, 0, 0), 12, 30), "do outro lado");
        assertFalse(Feixe.contem(ORIGEM, PARA_BAIXO, new Vetor(0, 12, 0), 12, 30), "acima dela");
    }

    @Test
    void naoPassaDoAlcance() {
        assertTrue(Feixe.contem(ORIGEM, PARA_BAIXO, new Vetor(4 * 1.6, 6 - 6 * 1.6, 0), 12, 30), "a 11,5");
        assertFalse(Feixe.contem(ORIGEM, PARA_BAIXO, new Vetor(4 * 1.7, 6 - 6 * 1.7, 0), 12, 30), "a 12,3");
    }
}
