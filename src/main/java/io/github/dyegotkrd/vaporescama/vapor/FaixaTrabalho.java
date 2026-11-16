package io.github.dyegotkrd.vaporescama.vapor;

/** Faixa de pressão de uma máquina: abaixo de {@code minima} para; acima de {@code maxima} vaza; em {@code estouro}, estoura. */
public record FaixaTrabalho(double minima, double maxima, double estouro) {
    public enum Estado { PARADA, FUNCIONANDO, VAZANDO, ESTOURO }

    public FaixaTrabalho {
        if (!(0 <= minima && minima <= maxima && maxima <= estouro)) {
            throw new IllegalArgumentException("faixa inválida: precisa de 0 <= mínima <= máxima <= estouro");
        }
    }

    /** A faixa com {@code extra} somado na máxima e no estouro (o perk {@code pressao_extra} do Engenheiro, PLAN-0011). */
    public FaixaTrabalho comExtra(double extra) {
        return extra == 0 ? this : new FaixaTrabalho(minima, maxima + extra, estouro + extra);
    }

    public Estado estado(double pressao) {
        if (pressao >= estouro) {
            return Estado.ESTOURO;
        }
        if (pressao > maxima) {
            return Estado.VAZANDO;
        }
        return pressao >= minima ? Estado.FUNCIONANDO : Estado.PARADA;
    }

    /**
     * Quanto a pressão acelera uma estação (PLAN-0009): 1 na mínima, {@code fatorMaximo} na máxima, reto entre as duas;
     * abaixo da mínima 1, acima da máxima (vazando) fica em {@code fatorMaximo}.
     */
    public double fatorPressao(double pressao, double fatorMaximo) {
        if (maxima <= minima) {
            return pressao >= maxima ? fatorMaximo : 1;
        }
        double t = Math.clamp((pressao - minima) / (maxima - minima), 0, 1);
        return 1 + t * (fatorMaximo - 1);
    }
}
