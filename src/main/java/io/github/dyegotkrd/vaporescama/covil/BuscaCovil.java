package io.github.dyegotkrd.vaporescama.covil;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Seleção do covil da bússola de vapor (PLAN-0014), Java puro: das posições candidatas (chunk de início de cada covil
 * possível), as não visitadas dentro do raio, da mais perto para a mais longe. A busca no mundo (candidatas do
 * {@code random_spread}, confirmadas pelo StructureManager) fica em {@link BussolaItem}.
 */
public final class BuscaCovil {
    private BuscaCovil() {}

    /** Chunk de início de um covil possível. */
    public record Candidata(int chunkX, int chunkZ) {
        /** Mesma conta do {@code ChunkPos.asLong} do jogo: a chave do covil visitado. */
        public long chave() {
            return (long) chunkX & 0xFFFFFFFFL | ((long) chunkZ & 0xFFFFFFFFL) << 32;
        }

        /** Centro do chunk, em blocos (onde o covil põe o núcleo). */
        double distancia(double x, double z) {
            return Math.hypot(chunkX * 16 + 8 - x, chunkZ * 16 + 8 - z);
        }
    }

    /** Andou mais que isto desde a última busca: refaz (custo de servidor, não balanceamento). */
    public static final double ANDOU_REFAZ = 64;
    /** Busca sem covil vale por isto (60 s): o mundo em volta pode ter gerado chunk novo. */
    public static final long VAZIA_VALE = 1200;

    /**
     * Se a busca guardada do jogador deixa de valer (PLAN-0014, rodada 1): outra dimensão, andou mais de
     * {@link #ANDOU_REFAZ} blocos, o alvo foi visitado, ou não achou nada há {@link #VAZIA_VALE} ticks.
     */
    public static boolean refazer(long agora, long feitaEm, double andou, boolean mesmaDimensao, boolean temAlvo, boolean alvoVisitado) {
        if (!mesmaDimensao || andou > ANDOU_REFAZ) {
            return true;
        }
        return temAlvo ? alvoVisitado : agora - feitaEm >= VAZIA_VALE;
    }

    /** Candidatas não visitadas a até {@code raio} blocos de (x, z), da mais perto à mais longe (empate: a ordem dada). */
    public static List<Candidata> ordenadas(double x, double z, List<Candidata> candidatas, Set<Long> visitados, double raio) {
        return candidatas.stream()
                .filter(c -> !visitados.contains(c.chave()) && c.distancia(x, z) <= raio)
                .sorted(Comparator.comparingDouble(c -> c.distancia(x, z)))
                .toList();
    }
}
