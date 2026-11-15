package io.github.dyegotkrd.vaporescama.combate;

/** Um golpe recebido por uma parte. {@code corte} é o nível de corte da arma (GDD, "Triângulo de dano e dureza"). */
public record Golpe(double dano, boolean deJogador, Tipo tipo, int corte) {
    public enum Tipo { LAMINA, MARTELO, BALA, OUTRO }
}
