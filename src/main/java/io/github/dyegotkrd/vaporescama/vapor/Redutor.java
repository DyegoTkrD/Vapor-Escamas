package io.github.dyegotkrd.vaporescama.vapor;

/**
 * Conta do redutor de pressão (PLAN-0022): leva vapor da rede forte para a fraca até a pressão de saída, nunca no
 * sentido contrário. Java puro (Arquitetura, invariante 4); o bloco só acha as duas redes e chama aqui.
 */
public final class Redutor {
    private Redutor() {}

    /**
     * Move de {@code forte} para {@code fraca} o menor entre {@code limite}, o que falta para a fraca chegar a
     * {@code saida} e o que a forte tem acima de {@code saida} (ela não cai abaixo da saída). Nunca negativo. A mesma
     * rede dos dois lados não move nada sem teste próprio: a pressão é uma só, então falta e sobra não são as duas
     * positivas.
     * @return o vapor movido
     */
    public static double passar(RedeVapor forte, RedeVapor fraca, double saida, double limite) {
        double falta = (saida - fraca.pressao()) * fraca.volume();
        double sobra = (forte.pressao() - saida) * forte.volume();
        double mover = Math.min(limite, Math.min(falta, sobra));
        if (mover <= 0) {
            return 0;
        }
        fraca.adicionar(forte.retirar(mover));
        return mover;
    }
}
