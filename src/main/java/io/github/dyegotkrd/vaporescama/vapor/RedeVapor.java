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
    /**
     * Medição da rede para o {@code ver_rede} (PLAN-0038): o que entrou ({@link #adicionar}) e o que as máquinas tiraram
     * ({@link #retirar}; o alívio da válvula e o vazamento do teto não contam) nos ticks da janela em curso, e o total da
     * última janela fechada. Não é gravado: rede refeita ou mundo reaberto mede do zero.
     */
    private double entrouJanela, saiuJanela, entrou, saiu;
    private int ticksJanela;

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
        entrouJanela += Math.max(0, quantidade);
    }

    /** Retira até {@code quantidade}; devolve o que de fato saiu. É o consumo das máquinas, que o {@code ver_rede} mede. */
    public double retirar(double quantidade) {
        double tirado = tirar(quantidade);
        saiuJanela += tirado;
        return tirado;
    }

    private double tirar(double quantidade) {
        double tirado = Math.min(Math.max(0, quantidade), vapor);
        vapor -= tirado;
        return tirado;
    }

    /** Retira o necessário para a pressão não passar de {@code limite}; devolve o que saiu. */
    public double aliviarAcima(double limite) {
        double excesso = vapor - limite * volume;
        return excesso > 0 ? tirar(excesso) : 0;
    }

    /**
     * Fecha um tick da medição: a cada {@code ticks} ticks, o que entrou e saiu na janela vira a leitura
     * ({@link #entrou()}, {@link #saiu()}) e a janela recomeça.
     */
    public void fecharTick(int ticks) {
        if (++ticksJanela >= ticks) {
            entrou = entrouJanela;
            saiu = saiuJanela;
            entrouJanela = saiuJanela = 0;
            ticksJanela = 0;
        }
    }

    /** Vapor que entrou na última janela fechada. */
    public double entrou() {
        return entrou;
    }

    /** Vapor que as máquinas tiraram na última janela fechada. */
    public double saiu() {
        return saiu;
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
        // Piso de vazamento × uma unidade de pressão: só a fração do excesso tende a zero sem chegar, e a rede que passou
        // do teto estouraria tubo após tubo mesmo sem fonte (revisão do PLAN-0022).
        double excesso = vapor - teto * volume;
        tirar(Math.min(excesso, vazamento * Math.max(excesso, volume)));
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

    /** A mesma rede com outro volume (/reload): o vapor e a conta do teto ficam. */
    RedeVapor comVolume(double volume) {
        RedeVapor nova = new RedeVapor(volume, vapor);
        nova.ticksAcima = ticksAcima;
        return nova;
    }

    /** Reparte esta rede em pedaços com os volumes dados; o vapor vai na proporção do volume. */
    public List<RedeVapor> dividir(List<Double> volumes) {
        double total = volumes.stream().mapToDouble(Double::doubleValue).sum();
        List<RedeVapor> partes = new ArrayList<>();
        for (double v : volumes) {
            RedeVapor parte = new RedeVapor(v, total > 0 ? vapor * v / total : 0);
            parte.ticksAcima = ticksAcima; // tirar um bloco não recomeça o prazo do teto (revisão do PLAN-0022)
            partes.add(parte);
        }
        return partes;
    }
}
