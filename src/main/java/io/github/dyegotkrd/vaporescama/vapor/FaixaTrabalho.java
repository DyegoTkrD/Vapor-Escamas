package io.github.dyegotkrd.vaporescama.vapor;

/** Faixa de pressão de uma máquina: abaixo de {@code minima} para; acima de {@code maxima} vaza; em {@code estouro}, estoura. */
public record FaixaTrabalho(double minima, double maxima, double estouro) {
    public enum Estado { PARADA, FUNCIONANDO, VAZANDO, ESTOURO }

    public FaixaTrabalho {
        if (!(0 <= minima && minima <= maxima && maxima <= estouro)) {
            throw new IllegalArgumentException("faixa inválida: precisa de 0 <= mínima <= máxima <= estouro");
        }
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
}
