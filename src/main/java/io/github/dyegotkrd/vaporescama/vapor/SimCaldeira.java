package io.github.dyegotkrd.vaporescama.vapor;

/**
 * Calor e combustível de uma caldeira, por tick. Calor só existe na caldeira no M2 (PLAN-0004).
 * shortcut: água infinita; entra quando houver tanque e bomba (Fase 1).
 */
public final class SimCaldeira {
    private final double aquecimento;
    private final double resfriamento;
    private final double calorMaximo;
    private final double producao;
    private double calor;
    private int combustivel;

    /**
     * @param aquecimento calor ganho por tick queimando
     * @param resfriamento calor perdido por tick sem combustível
     * @param calorMaximo teto do calor
     * @param producao vapor por tick com o calor no máximo (proporcional ao calor)
     */
    public SimCaldeira(double aquecimento, double resfriamento, double calorMaximo, double producao) {
        this.aquecimento = aquecimento;
        this.resfriamento = resfriamento;
        this.calorMaximo = calorMaximo;
        this.producao = producao;
    }

    public void abastecer(int ticks) {
        combustivel += Math.max(0, ticks);
    }

    /** Avança um tick e devolve o vapor produzido. */
    public double tick() {
        if (combustivel > 0) {
            combustivel--;
            calor = Math.min(calorMaximo, calor + aquecimento);
        } else {
            calor = Math.max(0, calor - resfriamento);
        }
        return calorMaximo > 0 ? producao * calor / calorMaximo : 0;
    }

    public double calor() {
        return calor;
    }

    public int combustivel() {
        return combustivel;
    }

    public boolean acesa() {
        return combustivel > 0;
    }

    public void carregar(double calor, int combustivel) {
        this.calor = Math.max(0, Math.min(calorMaximo, calor));
        this.combustivel = Math.max(0, combustivel);
    }
}
