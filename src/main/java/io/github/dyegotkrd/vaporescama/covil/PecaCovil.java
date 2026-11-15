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
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * O covil inteiro numa peça (PLAN-0007, Fase 6). A arena é uma caixa de ar com casca de ardósia, para cavernas e
 * aquíferos não vazarem nela; o piso tem magma e o núcleo no centro; as paredes têm veios de minério (lore: o Caldrax
 * come minério). Um poço com escada sobe de um canto do teto até a superfície, e os respiradouros ficam em volta,
 * no chão de cada coluna. Cada chunk põe só o que cai dentro dele ({@code caixa}).
 */
public class PecaCovil extends StructurePiece {
    private static final BlockState CASCA = Blocks.DEEPSLATE_TILES.defaultBlockState();
    private static final BlockState PISO = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
    private static final BlockState MAGMA = Blocks.MAGMA_BLOCK.defaultBlockState();
    private static final BlockState POCO = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
    private static final BlockState[] VEIOS = {Blocks.DEEPSLATE_IRON_ORE.defaultBlockState(), Blocks.DEEPSLATE_COPPER_ORE.defaultBlockState(),
            Blocks.DEEPSLATE_GOLD_ORE.defaultBlockState(), Blocks.DEEPSLATE_COAL_ORE.defaultBlockState()};

    private final BlockPos centro;
    private final int raio, altura, respiradouros, distancia;

    public PecaCovil(BlockPos centro, int raio, int altura, int superficie, int respiradouros, int distancia) {
        super(EstruturaCovil.PECA.get(), 0, new BoundingBox(centro.getX() - raio - 1, centro.getY() - 1, centro.getZ() - raio - 1,
                centro.getX() + raio + 1, Math.max(superficie, centro.getY() + altura + 1) + 32, centro.getZ() + raio + 1));
        this.centro = centro;
        this.raio = raio;
        this.altura = altura;
        this.respiradouros = respiradouros;
        this.distancia = distancia;
    }

    public PecaCovil(CompoundTag tag) {
        super(EstruturaCovil.PECA.get(), tag);
        centro = BlockPos.of(tag.getLong("centro"));
        raio = tag.getInt("raio");
        altura = tag.getInt("altura");
        respiradouros = tag.getInt("respiradouros");
        distancia = tag.getInt("distancia");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putLong("centro", centro.asLong());
        tag.putInt("raio", raio);
        tag.putInt("altura", altura);
        tag.putInt("respiradouros", respiradouros);
        tag.putInt("distancia", distancia);
    }

    private static void por(WorldGenLevel nivel, BoundingBox caixa, BlockPos pos, BlockState estado) {
        if (caixa.isInside(pos)) {
            nivel.setBlock(pos, estado, Block.UPDATE_CLIENTS);
        }
    }

    /** Sorteio fixo pela posição (a mesma em todo chunk que passar por ela). */
    private static int sorte(int x, int y, int z) {
        return (int) (Mth.getSeed(x, y, z) >>> 33);
    }

    @Override
    public void postProcess(WorldGenLevel nivel, StructureManager estruturas, ChunkGenerator gerador, RandomSource acaso,
                            BoundingBox caixa, ChunkPos chunk, BlockPos pivo) {
        int cx = centro.getX(), cy = centro.getY(), cz = centro.getZ(), teto = cy + altura + 1;
        int px = cx + raio - 2; // poço: duas colunas, px e px+1, perto da parede leste; escada em px, presa em px-1
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = cx - raio - 1; x <= cx + raio + 1; x++) {
            for (int z = cz - raio - 1; z <= cz + raio + 1; z++) {
                for (int y = cy - 1; y <= teto; y++) {
                    p.set(x, y, z);
                    if (!caixa.isInside(p)) {
                        continue;
                    }
                    boolean parede = Math.abs(x - cx) == raio + 1 || Math.abs(z - cz) == raio + 1;
                    BlockState estado;
                    if (y == teto && z == cz && (x == px || x == px + 1)) { // boca do poço no teto
                        estado = x == px ? Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST) : CAVE_AIR;
                    } else if (y == cy - 1 || y == teto || parede) {
                        // veios em blocos de 2×2×2: lê como veio, não como ruído
                        int s = sorte(x >> 1, y >> 1, z >> 1);
                        estado = parede && Math.floorMod(s, 100) < 9 ? VEIOS[Math.floorMod(s >> 8, VEIOS.length)] : CASCA;
                    } else if (y == cy) {
                        estado = x == cx && z == cz ? EstruturaCovil.NUCLEO.get().defaultBlockState()
                                : Math.floorMod(sorte(x, y, z), 11) == 0 && (Math.abs(x - cx) > 2 || Math.abs(z - cz) > 2) ? MAGMA : PISO;
                    } else if (x == px - 1 && z == cz) {
                        estado = POCO; // coluna que segura a escada dentro da arena
                    } else if (x == px && z == cz) {
                        estado = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST);
                    } else {
                        estado = CAVE_AIR;
                    }
                    nivel.setBlock(p, estado, Block.UPDATE_CLIENTS);
                }
            }
        }
        poco(nivel, caixa, px, cz, teto);
        for (int i = 0; i < respiradouros; i++) {
            double ang = 2 * Math.PI * i / respiradouros;
            int x = cx + (int) Math.round(distancia * Math.cos(ang)), z = cz + (int) Math.round(distancia * Math.sin(ang));
            if (caixa.isInside(x, caixa.minY(), z)) {
                por(nivel, caixa, new BlockPos(x, nivel.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1, z),
                        EstruturaCovil.RESPIRADOURO.get().defaultBlockState());
            }
        }
    }

    /**
     * Do teto da arena até a superfície, coluna por coluna (cada uma até o chão dela; só se lê o mapa de altura de
     * coluna deste chunk): ar e escada por dentro, casca de tijolo em volta.
     */
    private void poco(WorldGenLevel nivel, BoundingBox caixa, int px, int cz, int teto) {
        for (int x = px - 1; x <= px + 2; x++) {
            for (int z = cz - 1; z <= cz + 1; z++) {
                if (!caixa.isInside(x, caixa.minY(), z)) {
                    continue;
                }
                boolean dentro = z == cz && (x == px || x == px + 1);
                BlockState estado = !dentro ? POCO : x == px
                        ? Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST) : CAVE_AIR;
                int topo = nivel.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
                for (int y = teto + 1; y < topo; y++) {
                    por(nivel, caixa, new BlockPos(x, y, z), estado);
                }
            }
        }
    }
}
