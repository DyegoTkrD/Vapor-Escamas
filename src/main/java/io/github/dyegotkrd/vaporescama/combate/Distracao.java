package io.github.dyegotkrd.vaporescama.combate;

/**
 * Distração do monstro (PLAN-0040, drone-chamariz): distraído até um tempo de jogo e, depois disso, imune por mais
 * {@code imunidade} ticks. A imunidade é do monstro, não de quem distrai: dois Engenheiros em seguida não encadeiam.
 */
public final class Distracao {
    private long ate = Long.MIN_VALUE;
    private long imuneAte = Long.MIN_VALUE;

    /** Distrai por {@code ticks} a partir de {@code agora}, se não estiver distraído nem imune; diz se pegou. */
    public boolean tentar(long agora, int ticks, int imunidade) {
        if (agora < imuneAte) {
            return false;
        }
        ate = agora + ticks;
        imuneAte = ate + imunidade;
        return true;
    }

    public boolean ativa(long agora) {
        return agora < ate;
    }
}
