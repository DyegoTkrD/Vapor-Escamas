package io.github.dyegotkrd.vaporescama.combate;

/**
 * Cone em três dimensões (PLAN-0035, a rajada da vespa): sai de {@code origem} na direção {@code eixo}, até
 * {@code alcance}, com {@code abertura} total em graus. Diferente de {@link Forma.Cone}, que gira só no plano: este
 * aponta para baixo, para o alvo travado. Java puro (Arquitetura, invariante 4).
 */
public final class Feixe {
    private Feixe() {}

    public static boolean contem(Vetor origem, Vetor eixo, Vetor ponto, double alcance, double abertura) {
        Vetor v = ponto.menos(origem);
        double dist = Math.sqrt(v.x() * v.x() + v.y() * v.y() + v.z() * v.z());
        double norma = Math.sqrt(eixo.x() * eixo.x() + eixo.y() * eixo.y() + eixo.z() * eixo.z());
        if (dist > alcance || norma < 1e-9) {
            return false;
        }
        if (dist < 1e-9) {
            return true;
        }
        double cos = (v.x() * eixo.x() + v.y() * eixo.y() + v.z() * eixo.z()) / (dist * norma);
        return cos >= Math.cos(Math.toRadians(abertura / 2));
    }
}
