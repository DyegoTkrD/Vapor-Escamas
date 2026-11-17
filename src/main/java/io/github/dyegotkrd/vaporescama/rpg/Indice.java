package io.github.dyegotkrd.vaporescama.rpg;

/**
 * A grade de ícones do índice do diário (PLAN-0021), paginada: Guia e Drops. Java puro, para o JUnit; a tela só
 * soma a origem da página. Ícone de 18 px com passo de 21: 5 colunas cabem nos 104 px da página e 5 linhas nos 138.
 */
public final class Indice {
    private Indice() {}

    public static final int ICONE = 18, PASSO = 21, COLUNAS = 5, LINHAS = 5, POR_PAGINA = COLUNAS * LINHAS;

    public record Posicao(int pagina, int x, int y) {}

    /** Quantas páginas de índice {@code n} ícones ocupam (0 sem ícone). */
    public static int paginas(int n) {
        return (n + POR_PAGINA - 1) / POR_PAGINA;
    }

    /** Página do índice e canto superior esquerdo do ícone {@code i}, relativo à página. */
    public static Posicao posicao(int i) {
        int resto = i % POR_PAGINA;
        return new Posicao(i / POR_PAGINA, (resto % COLUNAS) * PASSO, (resto / COLUNAS) * PASSO);
    }
}
