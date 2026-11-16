package io.github.dyegotkrd.vaporescama.combate;

import java.util.List;
import java.util.Random;

/** Regras numéricas da luta, puras. Os números vêm de dados ou da config, nunca daqui. */
public final class Regras {
    private Regras() {}

    /** Teto de dano por golpe: fração da vida máxima (contra arma forte de outro mod). */
    public static double comTeto(double dano, double vidaMaxima, double fracaoTeto) {
        return Math.min(dano, vidaMaxima * fracaoTeto);
    }

    /** Dano que passa num ricochete: fração do golpe, e nada na parte. */
    public static double ricochete(double dano, double fracao) {
        return dano * fracao;
    }

    /** Vida do chefão conforme os jogadores na arena: base × (1 + fator × (n − 1)). */
    public static double vidaParaJogadores(double base, int jogadores, double fator) {
        return base * (1 + fator * Math.max(0, jogadores - 1));
    }

    /** Contribuiu para o drop: dano total na luta de pelo menos {@code fracao} da vida máxima (0: quem bateu recebe). */
    public static boolean contribuiu(double total, double vidaMaxima, double fracao) {
        return total >= vidaMaxima * fracao;
    }

    /**
     * XP de uma parte quebrada em grupo (PLAN-0017). Entra quem quebrou, sempre, e quem tirou da parte pelo menos
     * {@code fracaoMinima} da vida máxima dela ({@link #contribuiu}). O total, {@code xp × (1 + fator × (n − 1))}, é
     * repartido pelo dano de cada um entre os que entraram, com piso de {@code piso × xp}, arredondado para cima.
     * @param dano vida que cada jogador tirou da parte
     * @return XP de cada um que entrou (quem ficou de fora não aparece)
     */
    public static java.util.Map<java.util.UUID, Integer> repartirParte(java.util.Map<java.util.UUID, Double> dano, double vidaMaxima,
            double fracaoMinima, java.util.UUID quemQuebrou, int xp, double fator, double piso) {
        java.util.Map<java.util.UUID, Double> entram = new java.util.HashMap<>();
        dano.forEach((id, d) -> {
            if (id.equals(quemQuebrou) || contribuiu(d, vidaMaxima, fracaoMinima)) {
                entram.put(id, d);
            }
        });
        entram.putIfAbsent(quemQuebrou, 0.0);
        double total = xp * (1 + fator * (entram.size() - 1));
        double soma = entram.values().stream().mapToDouble(Double::doubleValue).sum();
        java.util.Map<java.util.UUID, Integer> saida = new java.util.HashMap<>();
        entram.forEach((id, d) -> {
            double parte = soma > 0 ? total * d / soma : total / entram.size();
            saida.put(id, (int) Math.ceil(Math.max(parte, piso * xp) - 1e-9)); // 1e-9: 20,000000001 não vira 21
        });
        return saida;
    }

    /** Opção de ataque com peso por faixa de distância. */
    public record Opcao(String ataque, double distMin, double distMax, double peso) {}

    /**
     * Escolhe o próximo ataque pelos pesos das opções que valem para a distância, sem repetir o mesmo três vezes seguidas.
     * {@code ultimos} são os dois últimos ataques, o mais recente por último. Devolve null se nada vale.
     */
    public static String escolher(List<Opcao> opcoes, double distancia, List<String> ultimos, Random acaso) {
        boolean repetido = ultimos.size() >= 2 && ultimos.get(ultimos.size() - 1).equals(ultimos.get(ultimos.size() - 2));
        String proibido = repetido ? ultimos.get(ultimos.size() - 1) : null;
        List<Opcao> validas = opcoes.stream()
                .filter(o -> distancia >= o.distMin() && distancia < o.distMax() && o.peso() > 0 && !o.ataque().equals(proibido))
                .toList();
        double total = validas.stream().mapToDouble(Opcao::peso).sum();
        if (total <= 0) {
            return null;
        }
        double r = acaso.nextDouble() * total;
        for (Opcao o : validas) {
            r -= o.peso();
            if (r < 0) {
                return o.ataque();
            }
        }
        return validas.get(validas.size() - 1).ataque();
    }
}
