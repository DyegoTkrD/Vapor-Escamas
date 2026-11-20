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
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import java.util.function.IntBinaryOperator;

/**
 * Fábrica em ruínas do Colosso de fornalha (PLAN-0033), na superfície, numa peça só como a {@link PecaCovil}. O piso fica na
 * altura do chão no centro (a {@code y_arena} do JSON não vale aqui): galpão sem teto de {@code raio_arena}, piso de tijolo
 * com fundação até o chão, paredes de tijolo quebradas (altura variável, uma abertura de 5 ao sul), quatro esteiras de
 * trilho no meio de cada parede, a {@code distancia_respiradouros} blocos do centro (a fábrica não tem respiradouro; de
 * lá saem os soldados da linha de montagem, e o {@code reforco_distancia} do Colosso é o mesmo número), duas chaminés caídas de cobertura e um toco de chaminé de pé
 * num canto, que se vê de longe. Ar livre até {@code altura_arena} acima do piso (o Colosso tem 7). Núcleo no centro.
 */
public class PecaFabrica extends StructurePiece {
    private static final BlockState PISO = Blocks.BRICKS.defaultBlockState();
    private static final BlockState PISO_GASTO = Blocks.COBBLESTONE.defaultBlockState();
    private static final BlockState PAREDE = Blocks.BRICKS.defaultBlockState();
    private static final BlockState PAREDE_GASTA = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
    private static final BlockState FUNDACAO = Blocks.STONE_BRICKS.defaultBlockState();
    private static final BlockState ESTEIRA = Blocks.BLACKSTONE.defaultBlockState();
    private static final BlockState BOCAL = Blocks.BLAST_FURNACE.defaultBlockState();
    /** Fundação até 8 abaixo do piso, toco de chaminé de 12, chaminé caída de 7 × 2: aparência, não balanceamento. */
    private static final int FUNDO = 8, TOCO = 12, CAIDA = 7;

    private final BlockPos centro;
    private final int raio, altura, esteira;
    private final String chefe;

    /** A fábrica com os números do JSON ({@link EstruturaCovil#FABRICAS}): o piso na superfície do centro. */
    static PecaFabrica de(EstruturaCovil e, BlockPos centro, int superficie, IntBinaryOperator chao) {
        return new PecaFabrica(new BlockPos(centro.getX(), superficie, centro.getZ()), e.raio, e.altura, e.distancia, e.chefe);
    }

    /** {@code centro}: o bloco do piso no meio, onde fica o núcleo; {@code esteira}: distância das esteiras ao centro. */
    public PecaFabrica(BlockPos centro, int raio, int altura, int esteira, String chefe) {
        super(EstruturaCovil.PECA_FABRICA.get(), 0, new BoundingBox(centro.getX() - raio - 1, centro.getY() - FUNDO, centro.getZ() - raio - 1,
                centro.getX() + raio + 1, centro.getY() + Math.max(altura, TOCO) + 1, centro.getZ() + raio + 1));
        this.centro = centro;
        this.raio = raio;
        this.altura = altura;
        this.esteira = esteira;
        this.chefe = chefe;
    }

    public PecaFabrica(CompoundTag tag) {
        super(EstruturaCovil.PECA_FABRICA.get(), tag);
        centro = BlockPos.of(tag.getLong("centro"));
        raio = tag.getInt("raio");
        altura = tag.getInt("altura");
        esteira = tag.getInt("esteira");
        chefe = tag.getString("chefe");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putLong("centro", centro.asLong());
        tag.putInt("raio", raio);
        tag.putInt("altura", altura);
        tag.putInt("esteira", esteira);
        tag.putString("chefe", chefe);
    }

    /** Sorteio fixo pela posição (o mesmo em todo chunk que passar por ela). */
    private static int sorte(int x, int y, int z) {
        return (int) (Mth.getSeed(x, y, z) >>> 33);
    }

    private static void por(WorldGenLevel nivel, BoundingBox caixa, BlockPos pos, BlockState estado) {
        if (caixa.isInside(pos)) {
            nivel.setBlock(pos, estado, Block.UPDATE_CLIENTS);
        }
    }

    /** Altura da parede quebrada na coluna (x, z), de 1 a 6; 0 na abertura do sul. */
    private int alturaParede(int x, int z) {
        int dx = x - centro.getX(), dz = z - centro.getZ();
        if (dz == raio + 1 && Math.abs(dx) <= 2) {
            return 0; // a entrada
        }
        return 1 + Math.floorMod(sorte(x >> 1, 0, z >> 1), 6);
    }

    @Override
    public void postProcess(WorldGenLevel nivel, StructureManager estruturas, ChunkGenerator gerador, RandomSource acaso,
                            BoundingBox caixa, ChunkPos chunk, BlockPos pivo) {
        int cx = centro.getX(), cy = centro.getY(), cz = centro.getZ();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = cx - raio - 1; x <= cx + raio + 1; x++) {
            for (int z = cz - raio - 1; z <= cz + raio + 1; z++) {
                if (!caixa.isInside(x, caixa.minY(), z)) {
                    continue;
                }
                boolean parede = Math.abs(x - cx) == raio + 1 || Math.abs(z - cz) == raio + 1;
                // fundação: do piso para baixo, até o primeiro bloco que segura
                for (int y = cy - 1; y >= cy - FUNDO; y--) {
                    p.set(x, y, z);
                    BlockState s = nivel.getBlockState(p);
                    if (!s.isAir() && !s.canBeReplaced()) {
                        break;
                    }
                    nivel.setBlock(p, FUNDACAO, Block.UPDATE_CLIENTS);
                }
                p.set(x, cy, z);
                nivel.setBlock(p, Math.floorMod(sorte(x, cy, z), 9) == 0 ? PISO_GASTO : PISO, Block.UPDATE_CLIENTS);
                int h = parede ? alturaParede(x, z) : 0;
                for (int y = cy + 1; y <= cy + Math.max(altura, TOCO); y++) {
                    p.set(x, y, z);
                    BlockState estado = y - cy <= h ? (Math.floorMod(sorte(x, y, z), 5) == 0 ? PAREDE_GASTA : PAREDE) : Blocks.AIR.defaultBlockState();
                    nivel.setBlock(p, estado, Block.UPDATE_CLIENTS);
                }
            }
        }
        esteiras(nivel, caixa);
        // chaminés caídas: cobertura contra o sopro, uma de cada lado do centro
        for (int i = 0; i < CAIDA; i++) {
            for (int y = 1; y <= 2; y++) {
                por(nivel, caixa, new BlockPos(cx - 7, cy + y, cz + 4 + i), PAREDE);
                por(nivel, caixa, new BlockPos(cx + 4 + i, cy + y, cz - 7), PAREDE);
            }
        }
        // toco de chaminé de pé no canto noroeste (2 × 2)
        for (int y = 1; y <= TOCO; y++) {
            for (int dx = 0; dx < 2; dx++) {
                for (int dz = 0; dz < 2; dz++) {
                    por(nivel, caixa, new BlockPos(cx - raio + dx, cy + y, cz - raio + dz), PAREDE);
                }
            }
        }
        PecaCovil.nucleo(nivel, caixa, centro, chefe);
    }

    /** Uma esteira (trilho sobre pedra-negra, 5 de comprimento) no meio de cada parede, e o bocal de alto-forno atrás dela. */
    private void esteiras(WorldGenLevel nivel, BoundingBox caixa) {
        int cx = centro.getX(), cy = centro.getY(), cz = centro.getZ();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            Direction ao = d.getClockWise();
            RailShape forma = ao.getAxis() == Direction.Axis.X ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH;
            BlockPos meio = new BlockPos(cx + d.getStepX() * esteira, cy, cz + d.getStepZ() * esteira);
            for (int i = -2; i <= 2; i++) {
                BlockPos b = meio.relative(ao, i);
                por(nivel, caixa, b, ESTEIRA);
                por(nivel, caixa, b.above(), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, forma));
            }
            por(nivel, caixa, meio.relative(d).above(), BOCAL.setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.FACING, d.getOpposite()));
        }
    }
}
