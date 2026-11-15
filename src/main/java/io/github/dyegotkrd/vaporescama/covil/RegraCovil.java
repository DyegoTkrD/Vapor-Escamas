package io.github.dyegotkrd.vaporescama.covil;

/**
 * Regras do covil em Java puro (PLAN-0007, Fase 4a): quando o chefão volta, quando ele está fora há tempo demais e o
 * que a isca faz. Sem classe do jogo, para o JUnit; os números vêm do JSON do chefão.
 */
public final class RegraCovil {
    private RegraCovil() {}

    /** Ticks num dia de jogo. */
    public static final long TICKS_POR_DIA = 24000;

    public enum Estado { VIVO, MORTO, CHAMADO }

    public enum Retorno { NASCE, ESPERA, NADA }

    public enum Isca { CHAMA, FORA_DE_COVIL, CHEFAO_VIVO, JA_CHAMADO }

    /**
     * Retorno sozinho: vivo (ou já chamado pela isca), nada; morto há menos de {@code diasRetorno} dias, espera;
     * prazo vencido, nasce se há jogador no covil, senão espera alguém chegar (o chunk só está carregado com ele).
     */
    public static Retorno retorno(Estado estado, long tickMorte, long agora, double diasRetorno, boolean jogadorPerto) {
        if (estado != Estado.MORTO) {
            return Retorno.NADA;
        }
        if (agora - tickMorte < diasRetorno * TICKS_POR_DIA) {
            return Retorno.ESPERA;
        }
        return jogadorPerto ? Retorno.NASCE : Retorno.ESPERA;
    }

    /** Chefão vivo fora do raio do covil: passou de {@code foraTicks} seguidos, volta ao centro e se cura. */
    public static boolean foraDemais(int ticksFora, double foraTicks) {
        return ticksFora >= foraTicks;
    }

    /** Isca usada: só um covil com o chefão morto a consome. {@code estado} nulo: o jogador não está em covil nenhum. */
    public static Isca isca(Estado estado) {
        if (estado == null) {
            return Isca.FORA_DE_COVIL;
        }
        return switch (estado) {
            case MORTO -> Isca.CHAMA;
            case VIVO -> Isca.CHEFAO_VIVO;
            case CHAMADO -> Isca.JA_CHAMADO;
        };
    }
}
