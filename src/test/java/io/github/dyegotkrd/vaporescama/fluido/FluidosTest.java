package io.github.dyegotkrd.vaporescama.fluido;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** A repartição da bomba (PLAN-0026): Java puro (invariante 4). */
class FluidosTest {
    @Test
    void partesIguaisESobraNoPrimeiro() {
        assertArrayEquals(new int[]{50, 50}, Fluidos.repartir(100, new int[]{1000, 1000}));
        assertArrayEquals(new int[]{34, 33, 33}, Fluidos.repartir(100, new int[]{1000, 1000, 1000}));
        assertArrayEquals(new int[]{1, 0, 0}, Fluidos.repartir(1, new int[]{5, 5, 5}));
    }

    @Test
    void destinoCheioNaoRecebeEOQueNaoCabeVaiAosOutros() {
        assertArrayEquals(new int[]{0, 100}, Fluidos.repartir(100, new int[]{0, 1000}));
        assertArrayEquals(new int[]{10, 90}, Fluidos.repartir(100, new int[]{10, 1000}));
        assertArrayEquals(new int[]{10, 20}, Fluidos.repartir(100, new int[]{10, 20}), "mais fluido que espaço: enche os dois");
        assertArrayEquals(new int[0], Fluidos.repartir(100, new int[0]));
        assertArrayEquals(new int[]{0, 0}, Fluidos.repartir(0, new int[]{5, 5}));
    }

    /** Invariantes em casos sorteados: soma = min(total, espaço livre), nenhuma parte passa do espaço, cheio não recebe. */
    @Test
    void somaConservadaENuncaPassaDoEspaco() {
        Random r = new Random(26);
        for (int caso = 0; caso < 2000; caso++) {
            int[] espacos = r.ints(r.nextInt(6), 0, 300).map(e -> r.nextInt(4) == 0 ? 0 : e).toArray();
            int total = r.nextInt(1000);
            int[] partes = Fluidos.repartir(total, espacos);
            int livre = Arrays.stream(espacos).sum();
            assertEquals(Math.min(total, livre), Arrays.stream(partes).sum(), "soma: total " + total + ", espaços " + Arrays.toString(espacos));
            for (int i = 0; i < espacos.length; i++) {
                assertTrue(partes[i] >= 0 && partes[i] <= espacos[i], "parte " + i + " = " + partes[i] + " com espaço " + espacos[i]);
            }
        }
    }
}
