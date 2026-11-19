package io.github.dyegotkrd.vaporescama.combate;

/**
 * Conta do bote (PLAN-0024): a velocidade inicial que leva a criatura a um ponto em N ticks com a física do jogo, para o
 * servidor decidir o salto em vez de seguir caminho. Java puro (invariante 4). A física é a de
 * {@code LivingEntity.travel} no 1.21.1: a cada tick a posição anda a velocidade; depois, a horizontal é multiplicada
 * pelo atrito (o do bloco × 0,91 se estava no chão, 0,91 no ar) e a vertical perde a gravidade e é multiplicada por 0,98.
 * Constantes do jogo, não balanceamento.
 */
public final class Salto {
    private Salto() {}

    public static final double ARRASTO_VERTICAL = 0.98;
    public static final double ATRITO_AR = 0.91;

    /**
     * Velocidade inicial {horizontal, vertical} para andar {@code distancia} no plano e {@code dy} na vertical em
     * {@code ticks}. {@code atritoSaida}: o atrito horizontal do primeiro tick (no chão de pedra, 0,6 × 0,91).
     */
    public static double[] velocidade(double distancia, double dy, int ticks, double gravidade, double atritoSaida) {
        if (ticks <= 0) {
            throw new IllegalArgumentException("ticks precisa ser maior que 0: " + ticks);
        }
        // Tudo é linear na velocidade inicial: posição(n) = v0 × soma dos fatores (menos o termo da gravidade, na vertical).
        double somaH = 0, fatorH = 1, somaV = 0, fatorV = 1, queda = 0, somaQueda = 0;
        for (int k = 0; k < ticks; k++) {
            somaH += fatorH;
            fatorH *= k == 0 ? atritoSaida : ATRITO_AR;
            somaV += fatorV;
            somaQueda += queda;
            fatorV *= ARRASTO_VERTICAL;
            queda = (queda + 1) * ARRASTO_VERTICAL;
        }
        return new double[] {distancia / somaH, (dy + gravidade * somaQueda) / somaV};
    }

    /** Onde a criatura está depois de {@code ticks}, {plano, altura}, saindo com {@code v} = {horizontal, vertical}. */
    public static double[] posicao(double[] v, int ticks, double gravidade, double atritoSaida) {
        double x = 0, y = 0, vh = v[0], vy = v[1];
        for (int k = 0; k < ticks; k++) {
            x += vh;
            y += vy;
            vh *= k == 0 ? atritoSaida : ATRITO_AR;
            vy = (vy - gravidade) * ARRASTO_VERTICAL;
        }
        return new double[] {x, y};
    }

    /** A maior altura do salto em {@code ticks}. */
    public static double pico(double[] v, int ticks, double gravidade, double atritoSaida) {
        double max = 0;
        for (int k = 1; k <= ticks; k++) {
            max = Math.max(max, posicao(v, k, gravidade, atritoSaida)[1]);
        }
        return max;
    }
}
