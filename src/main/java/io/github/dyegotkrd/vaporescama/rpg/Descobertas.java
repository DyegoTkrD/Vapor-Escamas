package io.github.dyegotkrd.vaporescama.rpg;

import java.util.Map;
import java.util.Set;

/**
 * XP só pela primeira vez de cada coisa (GDD v0.3, seção 5): a chave {@code tipo:resto} vale o XP do tipo uma vez por
 * jogador. Os tipos são mecânica (cada um tem o seu ponto no código); o XP de cada um, dado ({@code progressao.json}).
 */
public final class Descobertas {
    private Descobertas() {}

    public static final Set<String> TIPOS = Set.of("maquina", "parte", "chefe", "covil", "processado", "reforco");

    public static String tipo(String chave) {
        int i = chave.indexOf(':');
        String tipo = i > 0 ? chave.substring(0, i) : "";
        if (!TIPOS.contains(tipo) || i == chave.length() - 1) {
            throw new IllegalArgumentException("chave de descoberta inválida: '" + chave + "'");
        }
        return tipo;
    }

    /** Guarda a chave em {@code chaves} e devolve o XP na primeira vez; 0 nas seguintes. */
    public static int registrar(Set<String> chaves, String chave, Map<String, Integer> xpPorTipo) {
        String tipo = tipo(chave);
        return chaves.add(chave) ? xpPorTipo.getOrDefault(tipo, 0) : 0;
    }
}
