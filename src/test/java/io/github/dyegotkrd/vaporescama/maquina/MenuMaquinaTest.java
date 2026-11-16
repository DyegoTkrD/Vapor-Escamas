package io.github.dyegotkrd.vaporescama.maquina;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    /**
     * PLAN-0009: compartimentos de toda tela dentro da área da máquina (acima do inventário, em y 84) e sem se
     * sobrepor; a bancada de ajuste tem equipamento, material e uma saída, por último.
     */
    @Test
    void compartimentosCabemNaTelaEAjusteTemTres() {
        for (MenuMaquina.Tipo t : MenuMaquina.Tipo.values()) {
            for (int i = 0; i < t.slots.length; i++) {
                var c = t.slots[i];
                assertTrue(c.x() >= 7 && c.x() + 16 <= 169 && c.y() >= 7 && c.y() + 16 <= 82, t + " compartimento " + i + " fora da área");
                for (int j = 0; j < i; j++) {
                    var o = t.slots[j];
                    assertTrue(Math.abs(c.x() - o.x()) >= 18 || Math.abs(c.y() - o.y()) >= 18, t + " compartimentos " + j + " e " + i + " sobrepostos");
                }
            }
        }
        var ajuste = MenuMaquina.Tipo.AJUSTE.slots;
        assertEquals(3, ajuste.length);
        assertFalse(ajuste[0].saida() || ajuste[1].saida());
        assertTrue(ajuste[2].saida());
    }
}
