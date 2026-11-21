package io.github.dyegotkrd.vaporescama.entidade;

import java.util.function.BooleanSupplier;

/**
 * As regras de spawn da ave e do lagarto, puras (PLAN-0010, revisão rodada 1): no GameTest nenhuma posição vê o céu,
 * então o caso positivo da ave só se prova aqui. {@link Mobs} lê o mundo e chama estas contas.
 */
public final class RegraSpawn {
    private RegraSpawn() {}

    /** Ave: fora do pacífico, vendo o céu, no escuro (de noite) e em chão onde mob nasce. */
    public static boolean ave(boolean pacifico, boolean veCeu, boolean escuro, boolean chaoDeMob) {
        return !pacifico && veCeu && escuro && chaoDeMob;
    }

    /**
     * Lagarto: de dia ou de noite, fora do pacífico, em chão de mob, num ponto com luz de bloco até {@code luzMax} (a
     * lava ilumina: ele nasce na penumbra em volta dela) e com lava perto. A lava é a conta cara: só por último.
     */
    public static boolean lagarto(boolean pacifico, boolean chaoDeMob, int luzDeBloco, int luzMax, BooleanSupplier lavaPerto) {
        return !pacifico && chaoDeMob && luzDeBloco <= luzMax && lavaPerto.getAsBoolean();
    }

    /** Zangão de latão (PLAN-0028): fora do pacífico, vendo o céu, de dia ({@code escuro} é a noite do relógio, {@link Mobs#deDia}), em chão de mob. */
    public static boolean zangao(boolean pacifico, boolean veCeu, boolean escuro, boolean chaoDeMob) {
        return !pacifico && veCeu && !escuro && chaoDeMob;
    }

    /** Verme-broca (PLAN-0028): abaixo de {@code yMax}, sobre chão que cava, no escuro de monstro (que sorteia: por último). */
    public static boolean verme(int y, int yMax, boolean chaoCavavel, BooleanSupplier escuro) {
        return y <= yMax && chaoCavavel && escuro.getAsBoolean();
    }

    /** Sapo-alambique (PLAN-0028): de dia ou de noite, fora do pacífico, em chão de mob e com água perto (a conta cara, por último). */
    public static boolean sapo(boolean pacifico, boolean chaoDeMob, BooleanSupplier aguaPerto) {
        return !pacifico && chaoDeMob && aguaPerto.getAsBoolean();
    }

    /**
     * Tecelão de cabos (PLAN-0028): caverna, abaixo de {@code yMax} e sem céu, no escuro de monstro ({@code escuro}: luz,
     * pacífico e chão, a conta do soldado). O escuro sorteia: só por último.
     */
    public static boolean tecelao(int y, int yMax, boolean veCeu, BooleanSupplier escuro) {
        return y <= yMax && !veCeu && escuro.getAsBoolean();
    }

    /** Mobs da água (PLAN-0029): fora do pacífico, numa coluna de água com pelo menos {@code minimo} blocos. */
    public static boolean agua(boolean pacifico, int profundidade, int minimo) {
        return !pacifico && profundidade >= minimo;
    }

    /**
     * Faixa {@code [de, até]} da varredura num eixo: {@code raio} em volta de {@code centro}; na geração de mundo, cortada
     * ao chunk do centro (a região da geração não deve ler os vizinhos).
     */
    public static int[] faixa(int centro, int raio, boolean soNoChunk) {
        int de = centro - raio, ate = centro + raio;
        if (soNoChunk) {
            int min = (centro >> 4) << 4;
            de = Math.max(de, min);
            ate = Math.min(ate, min + 15);
        }
        return new int[] {de, ate};
    }
}
