package io.github.dyegotkrd.vaporescama.covil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import java.util.function.IntBinaryOperator;

/**
 * Lagoa da Leviatã de rio (PLAN-0034), na superfície, numa peça só como a {@link PecaCovil}: água redonda de raio
 * {@code raio_arena} e {@code altura_arena} de fundo, com lama no fundo e o núcleo no centro dele; em volta, a praia de
 * areia e lama até {@code distancia_respiradouros} do centro, aplainada na altura da superfície, com juncos (cana) na
 * beira e {@code respiradouros} tocos de madeira como cobertura baixa. Por cima, ar até 8 blocos (tira árvore e mato).
 *
 * <p>Os campos do JSON são os do tipo de covil ({@link EstruturaCovil}), relidos para a lagoa: raio da água, fundo, raio
 * da praia e número de tocos. {@code y_arena} e {@code cobertura_minima} não valem aqui: a lagoa fica na superfície do
 * centro. Com o centro no meio de um chunk e a praia de 14, a peça cobre o chunk do centro e um anel de chunks em volta;
 * cada chunk põe só o que cai na sua caixa, sem ler o mapa de altura.
 */
public class PecaLagoa extends StructurePiece {
    private static final BlockState AGUA = Blocks.WATER.defaultBlockState();
    private static final BlockState LAMA = Blocks.MUD.defaultBlockState();
    private static final BlockState AREIA = Blocks.SAND.defaultBlockState();
    private static final BlockState TERRA = Blocks.DIRT.defaultBlockState();
    private static final BlockState TOCO = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
    /** Ar acima da praia e largura do anel de areia na beira: aparência, não balanceamento. */
    private static final int CEU = 8, AREIA_BEIRA = 3;

    /** Centro na superfície (o bloco do topo da água); o núcleo fica {@code fundo} abaixo. */
    private final BlockPos centro;
    private final int raio, fundo, praia, tocos;
    private final String chefe;

    /** A peça da lagoa com os números do JSON ({@link EstruturaCovil#FABRICAS}). */
    static PecaLagoa de(EstruturaCovil e, BlockPos centro, int superficie, IntBinaryOperator chao) {
        return new PecaLagoa(new BlockPos(centro.getX(), superficie, centro.getZ()), e.raio, e.altura, e.distancia, e.respiradouros, e.chefe);
    }

    public PecaLagoa(BlockPos centro, int raio, int fundo, int praia, int tocos, String chefe) {
        super(EstruturaCovil.PECA_LAGOA.get(), 0, new BoundingBox(centro.getX() - praia, centro.getY() - fundo - 1, centro.getZ() - praia,
                centro.getX() + praia, centro.getY() + CEU, centro.getZ() + praia));
        this.centro = centro;
        this.raio = raio;
        this.fundo = fundo;
        this.praia = praia;
        this.tocos = tocos;
        this.chefe = chefe;
    }

    public PecaLagoa(CompoundTag tag) {
        super(EstruturaCovil.PECA_LAGOA.get(), tag);
        centro = BlockPos.of(tag.getLong("centro"));
        raio = tag.getInt("raio");
        fundo = tag.getInt("fundo");
        praia = tag.getInt("praia");
        tocos = tag.getInt("tocos");
        chefe = tag.getString("chefe");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putLong("centro", centro.asLong());
        tag.putInt("raio", raio);
        tag.putInt("fundo", fundo);
        tag.putInt("praia", praia);
        tag.putInt("tocos", tocos);
        tag.putString("chefe", chefe);
    }

    /** Onde o núcleo fica: no meio do fundo da lagoa (o covil e o chefão nascem ali). */
    public BlockPos nucleo() {
        return centro.below(fundo);
    }

    @Override
    public void postProcess(WorldGenLevel nivel, StructureManager estruturas, ChunkGenerator gerador, RandomSource acaso,
                            BoundingBox caixa, ChunkPos chunk, BlockPos pivo) {
        int cx = centro.getX(), cy = centro.getY(), cz = centro.getZ();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = cx - praia; x <= cx + praia; x++) {
            for (int z = cz - praia; z <= cz + praia; z++) {
                double r = Math.hypot(x - cx, z - cz);
                if (r > praia + 0.5 || !caixa.isInside(x, cy, z)) {
                    continue;
                }
                boolean agua = r <= raio + 0.5;
                for (int y = cy - fundo - 1; y <= cy + CEU; y++) {
                    p.set(x, y, z);
                    BlockState estado;
                    if (y > cy) {
                        estado = Blocks.AIR.defaultBlockState();
                    } else if (agua) {
                        estado = y > cy - fundo ? AGUA : LAMA; // o fundo e a camada de baixo seguram a água
                    } else if (y == cy) {
                        estado = r <= raio + AREIA_BEIRA || Math.floorMod(sorte(x, z), 3) == 0 ? AREIA : LAMA;
                    } else if (nivel.getBlockState(p).isSolid()) {
                        continue; // debaixo da praia, o terreno que já segura fica
                    } else {
                        estado = TERRA; // buraco, caverna ou água debaixo da praia: a lagoa não vaza
                    }
                    nivel.setBlock(p, estado, Block.UPDATE_CLIENTS);
                }
                // Juncos na beira, sobre a areia encostada na água (a cana do jogo pede água ao lado).
                if (!agua && r <= raio + 1.5 && Math.floorMod(sorte(x, z), 3) == 0) {
                    for (int y = 1; y <= 2 + Math.floorMod(sorte(z, x), 2); y++) {
                        nivel.setBlock(p.set(x, cy + y, z), Blocks.SUGAR_CANE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
        PecaCovil.nucleo(nivel, caixa, nucleo(), chefe);
        // Tocos no meio da praia, espalhados em volta: cobertura baixa para quem se esconde (o jato e a nuvem passam por ela).
        double meio = (raio + praia) / 2.0;
        for (int i = 0; i < tocos; i++) {
            double ang = 2 * Math.PI * i / tocos + 0.4;
            int x = cx + (int) Math.round(meio * Math.cos(ang)), z = cz + (int) Math.round(meio * Math.sin(ang));
            for (int y = 1; y <= 1 + Math.floorMod(sorte(x, z), 2); y++) {
                if (caixa.isInside(x, cy + y, z)) {
                    nivel.setBlock(p.set(x, cy + y, z), TOCO, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** Sorteio fixo pela posição (o mesmo em todo chunk que passar por ela). */
    private static int sorte(int x, int z) {
        return (int) (Mth.getSeed(x, 0, z) >>> 33);
    }
}
