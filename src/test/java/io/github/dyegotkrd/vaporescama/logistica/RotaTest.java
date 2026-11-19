package io.github.dyegotkrd.vaporescama.logistica;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Rota dos tubos de item (PLAN-0027), numa grade de mentira: E = extrator, O = origem, tubos, filtros e baús. */
class RotaTest {
    /** Grade 2D: o que há em cada célula; vizinhos são as 4 células ao lado. */
    private static final class Grade {
        final Map<Long, Rota.Tipo> celulas = new HashMap<>();
        int consultas;

        static long p(int x, int y) {
            return (x + 500L) * 1000 + (y + 500);
        }

        Grade com(Rota.Tipo tipo, int x, int y) {
            celulas.put(p(x, y), tipo);
            return this;
        }

        Grade tubos(int y, int de, int ate) {
            for (int x = de; x <= ate; x++) {
                com(Rota.Tipo.TUBO, x, y);
            }
            return this;
        }

        List<Rota.Vizinho> vizinhos(long pos) {
            if (++consultas > 10_000) {
                throw new AssertionError("a busca não terminou: tubo visitado de novo");
            }
            List<Rota.Vizinho> r = new ArrayList<>();
            for (long d : new long[]{1000, -1000, 1, -1}) {
                Rota.Tipo t = celulas.get(pos + d);
                if (t != null) {
                    r.add(new Rota.Vizinho(pos + d, t));
                }
            }
            return r;
        }

        /** O extrator em (0,0) e a origem em (-1,0). */
        List<Rota.Destino> rota(int alcance) {
            com(Rota.Tipo.INVENTARIO, -1, 0);
            return Rota.calcular(p(0, 0), p(-1, 0), this::vizinhos, alcance);
        }
    }

    @Test
    void linhaReta() {
        var r = new Grade().tubos(0, 1, 3).com(Rota.Tipo.INVENTARIO, 4, 0).rota(64);
        assertEquals(1, r.size());
        assertEquals(Grade.p(4, 0), r.get(0).pos());
        assertEquals(Grade.p(3, 0), r.get(0).via());
        assertEquals(3, r.get(0).distancia());
        assertTrue(r.get(0).filtros().isEmpty());
    }

    @Test
    void maisPertoPrimeiro() {
        var r = new Grade().tubos(0, 1, 5).com(Rota.Tipo.INVENTARIO, 6, 0).com(Rota.Tipo.INVENTARIO, 2, 1).rota(64);
        assertEquals(List.of(Grade.p(2, 1), Grade.p(6, 0)), r.stream().map(Rota.Destino::pos).toList());
        assertEquals(List.of(2, 5), r.stream().map(Rota.Destino::distancia).toList());
    }

    @Test
    void filtradoNaFrente() {
        var r = new Grade().tubos(0, 1, 4).com(Rota.Tipo.FILTRO, 5, 0).com(Rota.Tipo.INVENTARIO, 6, 0)
                .com(Rota.Tipo.INVENTARIO, 2, 1).rota(64);
        assertEquals(List.of(Grade.p(6, 0), Grade.p(2, 1)), r.stream().map(Rota.Destino::pos).toList());
        assertEquals(List.of(Grade.p(5, 0)), r.get(0).filtros());
        assertTrue(r.get(1).filtros().isEmpty());
    }

    /**
     * Anel de tubos em volta de um baú que encosta em quatro deles: termina, e o baú vem uma vez por face (o primeiro
     * pelo caminho mais curto). Um baú além do anel, ligado por dois caminhos ao mesmo tubo, vem uma vez.
     */
    @Test
    void cicloTerminaECadaDestinoUmaVezPorFace() {
        var g = new Grade().tubos(0, 1, 3).tubos(2, 1, 3).com(Rota.Tipo.TUBO, 1, 1).com(Rota.Tipo.TUBO, 3, 1)
                .com(Rota.Tipo.INVENTARIO, 2, 1).com(Rota.Tipo.INVENTARIO, 4, 2);
        var r = g.rota(64);
        var centro = r.stream().filter(d -> d.pos() == Grade.p(2, 1)).toList();
        assertEquals(4, centro.size(), "uma vez por face: " + r);
        assertEquals(4, centro.stream().map(Rota.Destino::via).distinct().count());
        assertEquals(2, centro.get(0).distancia(), "pelo caminho mais curto");
        assertEquals(1, r.stream().filter(d -> d.pos() == Grade.p(4, 2)).count(), "o baú de fora repetiu");
    }

    @Test
    void alcance() {
        assertTrue(new Grade().tubos(0, 1, 65).com(Rota.Tipo.INVENTARIO, 66, 0).rota(64).isEmpty(), "baú a 65 tubos com alcance 64");
        assertEquals(1, new Grade().tubos(0, 1, 64).com(Rota.Tipo.INVENTARIO, 65, 0).rota(64).size(), "baú a 64 tubos com alcance 64");
    }

    @Test
    void origemNaoEDestino() {
        var r = new Grade().com(Rota.Tipo.TUBO, 1, 0).com(Rota.Tipo.TUBO, 1, 1).com(Rota.Tipo.TUBO, 0, 1).com(Rota.Tipo.TUBO, -1, 1)
                .rota(64);
        assertTrue(r.isEmpty(), "o tubo que volta a encostar na origem a fez destino: " + r);
    }

    @Test
    void doisFiltrosEmSerie() {
        var r = new Grade().com(Rota.Tipo.TUBO, 1, 0).com(Rota.Tipo.FILTRO, 2, 0).com(Rota.Tipo.TUBO, 3, 0).com(Rota.Tipo.FILTRO, 4, 0)
                .com(Rota.Tipo.INVENTARIO, 5, 0).rota(64);
        assertEquals(1, r.size());
        assertEquals(List.of(Grade.p(2, 0), Grade.p(4, 0)), r.get(0).filtros());
        assertEquals(4, r.get(0).distancia());
    }
}
