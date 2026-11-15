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

    public static RedeVapor fundir(List<RedeVapor> redes) {
        double volume = 0;
        double vapor = 0;
        for (RedeVapor r : redes) {
            volume += r.volume;
            vapor += r.vapor;
        }
        return new RedeVapor(volume, vapor);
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
