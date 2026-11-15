package io.github.dyegotkrd.vaporescama.maquina;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class MenuMaquinaTest {
    /** Como o jogo manda cada valor do ContainerData: como short, estendido com sinal ao chegar. */
    private static int peloFio(int valor, int parte) {
        return (short) MenuMaquina.metade(valor, parte);
    }

    @Test
    void numeroAcimaDe16BitsVaiEVoltaIgual() {
        for (int v : new int[]{1_000_000, 40_000, 100_000, 32_767, 65_535, 0, -1, -40_000}) {
            assertEquals(v, MenuMaquina.juntar(peloFio(v, 0), peloFio(v, 1)), "valor " + v);
        }
        assertNotEquals(40_000, (int) (short) 40_000, "num espaço só, 40.000 chegaria negativo");
    }
}
