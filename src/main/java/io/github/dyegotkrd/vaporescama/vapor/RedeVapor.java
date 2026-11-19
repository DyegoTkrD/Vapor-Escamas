package io.github.dyegotkrd.vaporescama.vapor;

import java.util.ArrayList;
import java.util.List;

/**
 * Uma rede de tubos e máquinas ligados. Pressão única: vapor dividido pelo volume (GDD, "Como o vapor funciona").
 * Java puro, sem classe do Minecraft (Arquitetura, invariante 4).
 */
public final class RedeVapor {
    private double volume;
    private double vapor;
    /** Pressão acima da qual o tubo mais fraco da rede vaza (PLAN-0022); sem tubo, nunca. Vem do dado, não é gravado. */
    private double teto = Double.POSITIVE_INFINITY;
    /** Ticks seguidos acima do teto. Não é gravado: reabrir o mundo dá o prazo inteiro de novo (PLAN-0022). */
    private int ticksAcima;

    /** O que o tick do teto fez com a rede. */
    public enum Teto { NADA, VAZOU, ESTOUROU }

    public RedeVapor(double volume, double vapor) {
        if (volume < 0 || vapor < 0) {
            throw new IllegalArgumentException("volume e vapor não podem ser negativos");
        }
        this.volume = volume;
        this.vapor = vapor;
    }

    /** Retrato somente leitura, para quem só olha (manômetro, tela): mexer no vapor exige a rede. */
    public record Leitura(double pressao, double vapor, double volume) {}

    public Leitura leitura() {
        return new Leitura(pressao(), vapor, volume);
    }

    public double volume() {
        return volume;
    }

    public double vapor() {
        return vapor;
    }

    public double pressao() {
        return volume > 0 ? vapor / volume : 0;
    }

    public void adicionar(double quantidade) {
        vapor += Math.max(0, quantidade);
    }

    /** Retira até {@code quantidade}; devolve o que de fato saiu. */
    public double retirar(double quantidade) {
        double saiu = Math.min(Math.max(0, quantidade), vapor);
        vapor -= saiu;
        return saiu;
    }

    /** Retira o necessário para a pressão não passar de {@code limite}; devolve o que saiu. */
    public double aliviarAcima(double limite) {
        double excesso = vapor - limite * volume;
        return excesso > 0 ? retirar(excesso) : 0;
    }

    public double teto() {
        return teto;
    }

    public void definirTeto(double teto) {
        this.teto = teto;
    }

    /**
     * Um tick do teto (PLAN-0022): acima dele, vaza {@code vazamento} do excesso e conta o tick; no
     * {@code ticksEstouro}-ésimo seguido devolve ESTOUROU e zera a conta (quem estoura é o tubo, e a rede que sobra
     * recomeça o prazo). No teto ou abaixo, zera a conta.
     */
    public Teto tickTeto(double vazamento, int ticksEstouro) {
        if (pressao() <= teto) {
            ticksAcima = 0;
            return Teto.NADA;
        }
        retirar(vazamento * (vapor - teto * volume));
        if (++ticksAcima >= ticksEstouro) {
            ticksAcima = 0;
            return Teto.ESTOUROU;
        }
        return Teto.VAZOU;
    }

    /** Junta as redes: volume e vapor somam; o teto é o menor (o tubo mais fraco manda) e a conta, a maior. */
    public static RedeVapor fundir(List<RedeVapor> redes) {
        double volume = 0;
        double vapor = 0;
        double teto = Double.POSITIVE_INFINITY;
        int ticks = 0;
        for (RedeVapor r : redes) {
            volume += r.volume;
            vapor += r.vapor;
            teto = Math.min(teto, r.teto);
            ticks = Math.max(ticks, r.ticksAcima);
        }
        RedeVapor nova = new RedeVapor(volume, vapor);
        nova.teto = teto;
        nova.ticksAcima = ticks;
        return nova;
    }

    /** Reparte esta rede em pedaços com os volumes dados; o vapor vai na proporção do volume. */
    public List<RedeVapor> dividir(List<Double> volumes) {
        double total = volumes.stream().mapToDouble(Double::doubleValue).sum();
        List<RedeVapor> partes = new ArrayList<>();
        for (double v : volumes) {
            partes.add(new RedeVapor(v, total > 0 ? vapor * v / total : 0));
        }
        return partes;
    }
}
