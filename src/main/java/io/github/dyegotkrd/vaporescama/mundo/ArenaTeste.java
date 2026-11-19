package io.github.dyegotkrd.vaporescama.mundo;

import io.github.dyegotkrd.vaporescama.entidade.Caldrax;
import io.github.dyegotkrd.vaporescama.entidade.Chefe;
import io.github.dyegotkrd.vaporescama.entidade.Chefes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;

/**
 * Arena de teste do M1 (PLAN-0003, Fase 6): piso, mureta e céu aberto, com o Caldrax no centro.
 * Gerada em código, não por NBT: o tamanho muda com um número e não há arquivo binário a manter.
 * Até o covil gerado no mundo (TASK-0010), é ela que dá ao Caldrax o centro para onde ele volta.
 */
public final class ArenaTeste {
    private ArenaTeste() {}

    /** Raio de 15 blocos: cabe a investida (até ~12 blocos) com sobra, e "longe" fica fora da mureta. */
    public static final int RAIO = 15;
    private static final int ALTURA_LIVRE = 12;
    private static final int MURETA = 2;

    /** Constrói em volta de {@code centro} (o bloco do piso) e devolve o Caldrax gerado. */
    public static Caldrax construir(ServerLevel nivel, BlockPos centro, int raio) {
        return (Caldrax) construir(nivel, centro, raio, Caldrax.ID);
    }

    /** Constrói em volta de {@code centro} com o chefão {@code chefe} (id de {@link Chefes}) no centro (PLAN-0024). */
    public static Chefe construir(ServerLevel nivel, BlockPos centro, int raio, String chefe) {
        var piso = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        var muro = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        var ar = Blocks.AIR.defaultBlockState();
        for (int dx = -raio; dx <= raio; dx++) {
            for (int dz = -raio; dz <= raio; dz++) {
                boolean borda = Math.abs(dx) == raio || Math.abs(dz) == raio;
                nivel.setBlockAndUpdate(centro.offset(dx, 0, dz), piso);
                for (int dy = 1; dy <= ALTURA_LIVRE; dy++) {
                    nivel.setBlockAndUpdate(centro.offset(dx, dy, dz), borda && dy <= MURETA ? muro : ar);
                }
            }
        }
        Chefe c = Chefes.nascer(nivel, chefe, centro.above(), MobSpawnType.COMMAND);
        if (c == null) {
            throw new IllegalStateException("o chefão '" + chefe + "' não nasceu na arena");
        }
        // A arena é um covil (PLAN-0007): o chefão volta a ela, a isca funciona e o retorno sozinho também.
        var registro = io.github.dyegotkrd.vaporescama.covil.RegistroCovis.de(nivel);
        registro.registrar(centro.above(), chefe);
        registro.nasceu(centro.above(), c.getUUID());
        c.definirCovil(centro.above());
        return c;
    }
}
