package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.entidade.Monstro;
import io.github.dyegotkrd.vaporescama.jogador.Esquiva;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Mobs aquáticos do tier 2 (PLAN-0029). Lote próprio ({@link #LOTE}): o tanque de vidro com água é montado por código
 * em cima do piso (o GameTest não limpa acima do piso, e estrutura nova é NBT binário) e o {@code @AfterBatch} o desmonta
 * mesmo com o teste falho, junto com os mobs e os jogadores.
 *
 * <p>Tanque ({@link #tanque}): paredes de vidro na borda do molde (x e z 0 e 8), y 2 a 6; água por dentro (x e z 1 a 7,
 * y 2 a 6, cinco de fundo). A borda seca é o alto da parede: o jogador de pé em 8,5 / 7 / z.
 */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesMobsAgua {
    private TestesMobsAgua() {}

    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
    static final String LOTE = "vaporescama_monstro_agua";
    /** Cantos absolutos dos tanques montados no lote, para o {@code @AfterBatch} desmontar. */
    private static final List<BlockPos> TANQUES = new CopyOnWriteArrayList<>();
    static final int FUNDO = 2, TOPO = 6;

    @BeforeBatch(batch = LOTE)
    public static void antes(ServerLevel n) {
        Jogadores.nenhum(n); // só os jogadores de cada teste: o mob escolhe o mais perto
    }

    @AfterBatch(batch = LOTE)
    public static void depois(ServerLevel n) {
        for (BlockPos canto : TANQUES) {
            esvaziar(n, canto, true);
            n.getEntitiesOfClass(Monstro.class, new AABB(canto).inflate(16)).forEach(Monstro::discard);
        }
        TANQUES.clear();
        Jogadores.nenhum(n);
    }

    /** Monta o tanque no molde 9×9 e devolve o canto absoluto (o 0 / 0 / 0 do molde). */
    static BlockPos tanque(GameTestHelper a) {
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(0, FUNDO, 0), new BlockPos(8, TOPO + 2, 8))) {
            boolean parede = p.getX() == 0 || p.getX() == 8 || p.getZ() == 0 || p.getZ() == 8;
            a.setBlock(p, p.getY() > TOPO ? Blocks.AIR : parede ? Blocks.GLASS : Blocks.WATER);
        }
        BlockPos canto = a.absolutePos(BlockPos.ZERO);
        TANQUES.add(canto);
        return canto;
    }

    /** Tira a água do tanque (o "lago drenado"); com {@code paredes}, também o vidro. */
    static void esvaziar(ServerLevel n, BlockPos canto, boolean paredes) {
        for (BlockPos p : BlockPos.betweenClosed(canto.offset(0, FUNDO, 0), canto.offset(8, TOPO + 2, 8))) {
            if (paredes || !n.getBlockState(p).is(Blocks.GLASS)) {
                n.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    /** O jogador simulado em {@code onde} (no molde), com a água vista: o servidor não o avança, então um tick à mão. */
    static ServerPlayer jogador(GameTestHelper a, Vec3 onde) {
        ServerPlayer p = TestesMonstros.jogador(a, onde.x, onde.y, onde.z);
        p.doTick(); // atualiza isInWater; o tick aplica a gravidade, então volta ao lugar
        Vec3 abs = a.absoluteVec(onde);
        p.moveTo(abs.x, abs.y, abs.z, 0, 0);
        p.setDeltaMovement(Vec3.ZERO);
        return p;
    }

    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void tanqueTemAgua(GameTestHelper a) {
        tanque(a);
        a.assertBlockPresent(Blocks.WATER, new BlockPos(4, 4, 4));
        a.assertBlockPresent(Blocks.GLASS, new BlockPos(8, TOPO, 4));
        a.assertTrue(jogador(a, new Vec3(4.5, 3, 4.5)).isInWater(), "o jogador no tanque não está na água");
        a.assertFalse(jogador(a, new Vec3(8.5, TOPO + 1, 4.5)).isInWater(), "o jogador na borda está na água");
        a.succeed();
    }

    // ------------------------------------------------------------ esquiva submersa (medição do passo 2)

    /** Quantos blocos na horizontal a esquiva leva o jogador em 30 ticks, de {@code onde} para +X. */
    private static double esquiva(GameTestHelper a, Vec3 onde) {
        ServerPlayer p = jogador(a, onde);
        a.assertTrue(Esquiva.tentar(p, 1, 0), "esquiva recusada");
        Vec3 antes = p.position();
        for (int i = 0; i < 30; i++) {
            p.doTick();
        }
        return Math.hypot(p.getX() - antes.x, p.getZ() - antes.z);
    }

    /**
     * Mede a esquiva em terra (em cima do piso, fora do tanque) e submersa (no fundo do tanque), com o mesmo impulso;
     * a razão vai ao log do plano. Passa sempre que as duas andam: é medição, não regra.
     */
    @GameTest(template = "piso_9x9", batch = LOTE, timeoutTicks = 100)
    public static void medirEsquivaNaAgua(GameTestHelper a) {
        TestesMobsT2.limpar(a, new BlockPos(0, FUNDO, 0), new BlockPos(8, FUNDO, 8));
        double terra = esquiva(a, new Vec3(0.5, FUNDO, 4.5));
        tanque(a);
        double agua = esquiva(a, new Vec3(1.5, FUNDO, 4.5));
        LOG.info("PLAN-0029 esquiva: terra {} blocos, submersa {} blocos, razão {}", terra, agua, agua / terra);
        a.assertTrue(terra > 0 && agua > 0, "a esquiva não andou: terra " + terra + ", água " + agua);
        a.succeed();
    }
}
