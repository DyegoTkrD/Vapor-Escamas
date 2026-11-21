package io.github.dyegotkrd.vaporescama.covil;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import java.util.function.IntBinaryOperator;

/**
 * Colmeia mecânica da Vespa-rainha (PLAN-0035), covil de superfície a céu aberto, numa peça só: uma clareira plana de
 * raio {@code raio_arena} na altura do chão do centro (fundação de terra embaixo, {@link #LIVRE} blocos de ar em cima,
 * o que tira as árvores), a torre de cobre e favo de {@code altura_arena} blocos no centro, com o núcleo no alto (a rainha
 * nasce pousada na colmeia), e {@code respiradouros} pilares-favo de {@code altura_parapeito} blocos a
 * {@code distancia_respiradouros} do centro: a cobertura contra a rajada. Os nomes dos campos são os do JSON do covil.
 *
 * <p>O piso é de caminho, cascalho e favo: nada que segure muda de árvore nem capim, e a decoração vegetal (que vem
 * depois das estruturas de superfície) não volta a fechar a clareira.
 */
public class PecaColmeia extends StructurePiece {
    private static final BlockState PISO = Blocks.DIRT_PATH.defaultBlockState();
    private static final BlockState CASCALHO = Blocks.GRAVEL.defaultBlockState();
    private static final BlockState FAVO = Blocks.HONEYCOMB_BLOCK.defaultBlockState();
    private static final BlockState LATAO = Blocks.WAXED_CUT_COPPER.defaultBlockState();
    private static final BlockState FUNDACAO = Blocks.DIRT.defaultBlockState();
    /** Céu livre acima da clareira, fundação abaixo e meia-largura da torre: geometria do covil, não balanceamento. */
    static final int LIVRE = 16, FUNDO = 6, TORRE = 1;

    private final BlockPos centro;
    private final int raio, altura, pilares, distancia, alturaPilar;
    private final String chefe;

    /** A peça com os números do JSON ({@link EstruturaCovil#FABRICAS}); o piso fica na superfície do centro. */
    static PecaColmeia de(EstruturaCovil e, BlockPos centro, int superficie, IntBinaryOperator chao) {
        return new PecaColmeia(new BlockPos(centro.getX(), superficie, centro.getZ()), e.raio, e.altura, e.respiradouros, e.distancia, e.parapeito, e.chefe);
    }

    /** {@code piso}: o centro da clareira, na altura do piso. */
    public PecaColmeia(BlockPos piso, int raio, int altura, int pilares, int distancia, int alturaPilar, String chefe) {
        super(EstruturaCovil.PECA_COLMEIA.get(), 0, new BoundingBox(piso.getX() - raio - 1, piso.getY() - FUNDO, piso.getZ() - raio - 1,
                piso.getX() + raio + 1, piso.getY() + Math.max(LIVRE, altura + 1), piso.getZ() + raio + 1));
        this.centro = piso;
        this.raio = raio;
        this.altura = altura;
        this.pilares = pilares;
        this.distancia = distancia;
        this.alturaPilar = alturaPilar;
        this.chefe = chefe;
    }

    public PecaColmeia(CompoundTag tag) {
        super(EstruturaCovil.PECA_COLMEIA.get(), tag);
        centro = BlockPos.of(tag.getLong("centro"));
        raio = tag.getInt("raio");
        altura = tag.getInt("altura");
        pilares = tag.getInt("pilares");
        distancia = tag.getInt("distancia");
        alturaPilar = tag.getInt("altura_pilar");
        chefe = tag.getString("chefe");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putLong("centro", centro.asLong());
        tag.putInt("raio", raio);
        tag.putInt("altura", altura);
        tag.putInt("pilares", pilares);
        tag.putInt("distancia", distancia);
        tag.putInt("altura_pilar", alturaPilar);
        tag.putString("chefe", chefe);
    }

    /** O núcleo: no alto da torre. O covil fica logo acima dele (onde a rainha nasce e para onde volta). */
    public BlockPos nucleo() {
        return centro.above(altura);
    }

    private static int sorte(int x, int z) {
        return (int) (Mth.getSeed(x, 0, z) >>> 33);
    }

    private static void por(WorldGenLevel nivel, BoundingBox caixa, BlockPos.MutableBlockPos p, int x, int y, int z, BlockState estado) {
        p.set(x, y, z);
        if (caixa.isInside(p)) {
            nivel.setBlock(p, estado, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void postProcess(WorldGenLevel nivel, StructureManager estruturas, ChunkGenerator gerador, RandomSource acaso,
                            BoundingBox caixa, ChunkPos chunk, BlockPos pivo) {
        int cx = centro.getX(), cy = centro.getY(), cz = centro.getZ();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        // Pilares-favo: 2×2, em ângulos iguais a partir de 45°.
        java.util.List<int[]> cantos = new java.util.ArrayList<>();
        for (int i = 0; i < pilares; i++) {
            double ang = 2 * Math.PI * (i + 0.5) / pilares;
            cantos.add(new int[]{cx + (int) Math.round(distancia * Math.cos(ang)), cz + (int) Math.round(distancia * Math.sin(ang))});
        }
        for (int x = Math.max(caixa.minX(), cx - raio); x <= Math.min(caixa.maxX(), cx + raio); x++) {
            for (int z = Math.max(caixa.minZ(), cz - raio); z <= Math.min(caixa.maxZ(), cz + raio); z++) {
                int dx = x - cx, dz = z - cz;
                if (dx * dx + dz * dz > raio * raio) {
                    continue;
                }
                for (int y = cy - FUNDO; y < cy; y++) {
                    por(nivel, caixa, p, x, y, z, FUNDACAO);
                }
                int s = Math.floorMod(sorte(x, z), 7);
                por(nivel, caixa, p, x, cy, z, s == 0 ? FAVO : s == 1 ? CASCALHO : PISO);
                boolean torre = Math.abs(dx) <= TORRE && Math.abs(dz) <= TORRE;
                int fx = x, fz = z;
                boolean pilar = cantos.stream().anyMatch(c -> fx >= c[0] && fx <= c[0] + 1 && fz >= c[1] && fz <= c[1] + 1);
                for (int y = cy + 1; y <= cy + LIVRE; y++) {
                    int h = y - cy;
                    BlockState estado;
                    if (torre && h <= altura) {
                        estado = h % 3 == 0 ? FAVO : LATAO; // faixas de favo na torre de latão
                    } else if (pilar && h <= alturaPilar) {
                        estado = FAVO;
                    } else {
                        estado = Blocks.AIR.defaultBlockState();
                    }
                    por(nivel, caixa, p, x, y, z, estado);
                }
            }
        }
        PecaCovil.nucleo(nivel, caixa, nucleo(), chefe);
    }
}
