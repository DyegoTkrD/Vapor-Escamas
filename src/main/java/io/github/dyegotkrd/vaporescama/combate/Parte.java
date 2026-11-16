package io.github.dyegotkrd.vaporescama.combate;

/**
 * Parte quebrável (chifre, cauda): vida própria, racha em estágios, quebra só com golpe de jogador (Arquitetura,
 * invariante 5). Arma com corte abaixo da dureza ricocheteia. Parte que exige lâmina só perde vida com lâmina.
 */
public final class Parte {
    public enum Resultado { IGNORADO, RICOCHETE, DANO, QUEBROU }

    private final String nome;
    private final double vidaBase;
    private double vidaMaxima;
    private final int dureza;
    private final boolean exigeLamina;
    private final int estagios;
    private double vida;

    public Parte(String nome, double vidaMaxima, int dureza, boolean exigeLamina, int estagios) {
        this.nome = nome;
        this.vidaBase = vidaMaxima;
        this.vidaMaxima = vidaMaxima;
        this.dureza = dureza;
        this.exigeLamina = exigeLamina;
        this.estagios = estagios;
        this.vida = vidaMaxima;
    }

    public String nome() {
        return nome;
    }

    public boolean quebrada() {
        return vida <= 0;
    }

    public double vida() {
        return vida;
    }

    public Resultado receber(Golpe g) {
        if (quebrada() || !g.deJogador()) {
            return Resultado.IGNORADO;
        }
        if (g.corte() < dureza) {
            return Resultado.RICOCHETE;
        }
        if (exigeLamina && g.tipo() != Golpe.Tipo.LAMINA) {
            return Resultado.IGNORADO;
        }
        vida = Math.max(0, vida - g.dano());
        return quebrada() ? Resultado.QUEBROU : Resultado.DANO;
    }

    /** Estágio de rachadura: 0 intacta, 1..estagios conforme a vida cai, estagios+1 quebrada. */
    public int estagio() {
        if (quebrada()) {
            return estagios + 1;
        }
        double perdido = 1 - vida / vidaMaxima;
        return (int) Math.floor(perdido * (estagios + 1));
    }

    public double vidaMaxima() {
        return vidaMaxima;
    }

    /** Vida máxima = a do JSON × {@code fator} (o mesmo da vida do chefão em grupo), mantendo a fração de vida. */
    public void escalar(double fator) {
        double fracao = vida / vidaMaxima;
        vidaMaxima = vidaBase * fator;
        vida = vidaMaxima * fracao;
    }

    public void restaurar(double vidaAtual) {
        vida = Math.max(0, Math.min(vidaMaxima, vidaAtual));
    }
}
