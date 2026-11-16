package io.github.dyegotkrd.vaporescama.cliente;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Gatilho e fade da música da luta (PLAN-0019); tocar de fato só se ouve em jogo (Fase 4). */
class MusicaLutaTest {
    @Test
    void tocaSoNaLuta() {
        for (boolean barra : new boolean[] {false, true}) {
            for (boolean vivo : new boolean[] {false, true}) {
                for (boolean fim : new boolean[] {false, true}) {
                    assertEquals(barra && vivo && !fim, MusicaLuta.deveTocar(barra, vivo, fim), "barra " + barra + ", vivo " + vivo + ", End " + fim);
                }
            }
        }
    }

    @Test
    void jogadorMortoNaoOuve() {
        assertFalse(MusicaLuta.deveTocar(true, false, false));
    }

    @Test
    void fadeDeEntrada() {
        float v = 0f;
        for (int t = 1; t <= MusicaLuta.ENTRADA; t++) {
            v = MusicaLuta.volume(v, true);
            assertTrue(v <= 1f, "passou de 1 no tick " + t);
            if (t < MusicaLuta.ENTRADA) {
                assertTrue(v < 1f - 1e-4, "chegou a 1 antes do tick " + MusicaLuta.ENTRADA + ": tick " + t);
            }
        }
        assertEquals(1f, v, 1e-5, "no tick " + MusicaLuta.ENTRADA);
        assertEquals(1f, MusicaLuta.volume(1f, true), "acima de 1 depois da entrada");
    }

    @Test
    void fadeDeSaida() {
        float v = 1f;
        for (int t = 1; t <= MusicaLuta.SAIDA; t++) {
            v = MusicaLuta.volume(v, false);
            assertTrue(v >= 0f, "negativo no tick " + t);
            if (t < MusicaLuta.SAIDA) {
                assertTrue(v > 1e-4, "chegou a 0 antes do tick " + MusicaLuta.SAIDA + ": tick " + t);
            }
        }
        assertEquals(0f, v, 1e-5, "no tick " + MusicaLuta.SAIDA);
        assertEquals(0f, MusicaLuta.volume(0f, false));
    }

    @Test
    void voltaNoMeioDaSaida() {
        assertEquals(0.5f + 1f / MusicaLuta.ENTRADA, MusicaLuta.volume(0.5f, true), 1e-6);
    }
}
