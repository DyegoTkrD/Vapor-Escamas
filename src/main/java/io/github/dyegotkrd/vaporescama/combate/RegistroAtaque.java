package io.github.dyegotkrd.vaporescama.combate;

/**
 * Um ataque em dados (GDD, seção 4): aviso, golpe e recuperação em ticks; a janela de dano dentro do golpe; forma e dano.
 * As durações têm de bater com as animações {@code telegraph.<nome>}, {@code attack.<nome>} e {@code recover.<nome>}.
 */
public record RegistroAtaque(String nome, int aviso, int golpe, int recuperacao, int janelaInicio, int janelaFim,
                             Forma forma, double dano, boolean pesado) {
    public RegistroAtaque {
        if (aviso < 0 || golpe <= 0 || recuperacao < 0 || janelaInicio < 0 || janelaFim < janelaInicio || janelaFim > golpe) {
            throw new IllegalArgumentException(nome + ": tempos inválidos (a janela tem de caber no golpe)");
        }
    }
}
