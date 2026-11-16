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

    private static final MusicaLuta.Estado AUSENTE = MusicaLuta.Estado.AUSENTE, PARADA = MusicaLuta.Estado.PARADA, VIVA = MusicaLuta.Estado.VIVA;
    private static final long AGORA = 1000, LONGE = AGORA - MusicaLuta.ESPERA_TENTATIVA;

    /** Revisão, rodada 1: viva e ainda não (ou não mais) ativa no motor não é motivo para criar outra; era uma por tick. */
    @Test
    void naoCriaOutraComUmaViva() {
        for (boolean ativa : new boolean[] {false, true}) {
            assertFalse(MusicaLuta.criar(VIVA, ativa, true, 1, 1, AGORA, LONGE), "criou com uma viva, ativa no motor " + ativa);
        }
        assertTrue(MusicaLuta.criar(AUSENTE, false, true, 1, 1, AGORA, LONGE), "não criou sem nenhuma");
        assertTrue(MusicaLuta.criar(PARADA, false, true, 1, 1, AGORA, LONGE), "não criou depois da saída");
        assertFalse(MusicaLuta.criar(AUSENTE, false, false, 1, 1, AGORA, LONGE), "criou fora da luta");
    }

    @Test
    void naoCriaComVolumeZero() {
        assertFalse(MusicaLuta.criar(AUSENTE, false, true, 0, 1, AGORA, LONGE), "criou com Música em 0");
        assertFalse(MusicaLuta.criar(AUSENTE, false, true, 1, 0, AGORA, LONGE), "criou com o volume mestre em 0");
    }

    @Test
    void tentativasEspacadas() {
        assertFalse(MusicaLuta.criar(AUSENTE, false, true, 1, 1, AGORA, LONGE + 1), "tentou de novo antes de " + MusicaLuta.ESPERA_TENTATIVA + " ticks");
        assertTrue(MusicaLuta.criar(AUSENTE, false, true, 1, 1, AGORA, LONGE));
    }

    /** Revisão, rodada 1: depois de sair do mundo a instância fica não parada e sem canal; calar aí calava o jogo para sempre. */
    @Test
    void soCalaOJogoComANossaAtiva() {
        assertTrue(MusicaLuta.calar(VIVA, true));
        assertFalse(MusicaLuta.calar(VIVA, false), "calou com a nossa fora do motor");
        assertFalse(MusicaLuta.calar(PARADA, true), "calou com a nossa parada");
        assertFalse(MusicaLuta.calar(AUSENTE, false), "calou sem a nossa");
    }
}
