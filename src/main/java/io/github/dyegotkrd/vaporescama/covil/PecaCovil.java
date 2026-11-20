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
 * come minério). Um poço com escada sobe de um canto do teto até a superfície e acaba num parapeito acima do chão;
 * os respiradouros ficam em volta da boca do poço (o vapor marca a entrada), no chão de cada coluna. Cada chunk põe só o que cai dentro dele ({@code caixa}).
 */
public class PecaCovil extends StructurePiece {
    private static final BlockState CASCA = Blocks.DEEPSLATE_TILES.defaultBlockState();
    private static final BlockState PISO = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
    private static final BlockState MAGMA = Blocks.MAGMA_BLOCK.defaultBlockState();
    private static final BlockState POCO = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
    /** Ferro estelar no lugar do ferro (PLAN-0008): o metal do reforço térmico, fora das montanhas, só no covil. */
    private static final java.util.List<java.util.function.Supplier<BlockState>> VEIOS = java.util.List.of(
            () -> io.github.dyegotkrd.vaporescama.mundo.Minerios.FERRO_ESTELAR.ardosia().get().defaultBlockState(),
            Blocks.DEEPSLATE_COPPER_ORE::defaultBlockState, Blocks.DEEPSLATE_GOLD_ORE::defaultBlockState,
            Blocks.DEEPSLATE_COAL_ORE::defaultBlockState);

    private final BlockPos centro;
    private final int raio, altura, respiradouros, distancia, parapeito;
    /** O chefão que o núcleo faz nascer (PLAN-0025); peça salva antes dele: o Caldrax. */
    private final String chefe;

    public PecaCovil(BlockPos centro, int raio, int altura, int superficie, int respiradouros, int distancia, int parapeito) {
        this(centro, raio, altura, superficie, respiradouros, distancia, parapeito, io.github.dyegotkrd.vaporescama.entidade.Caldrax.ID);
    }

    /** A caixa cobre a arena e o anel de respiradouros em volta da boca do poço (que fica a raio−1 do centro, no leste). */
    public PecaCovil(BlockPos centro, int raio, int altura, int superficie, int respiradouros, int distancia, int parapeito, String chefe) {
        super(EstruturaCovil.PECA.get(), 0, new BoundingBox(centro.getX() - raio - distancia, centro.getY() - 1, centro.getZ() - raio - distancia,
                centro.getX() + raio + distancia, Math.max(superficie, centro.getY() + altura + 1) + 32, centro.getZ() + raio + distancia));
        this.centro = centro;
        this.raio = raio;
        this.altura = altura;
        this.respiradouros = respiradouros;
        this.distancia = distancia;
        this.parapeito = parapeito;
        this.chefe = chefe;
    }

    public PecaCovil(CompoundTag tag) {
        super(EstruturaCovil.PECA.get(), tag);
        centro = BlockPos.of(tag.getLong("centro"));
        raio = tag.getInt("raio");
        altura = tag.getInt("altura");
        respiradouros = tag.getInt("respiradouros");
        distancia = tag.getInt("distancia");
        parapeito = tag.getInt("parapeito"); // covil salvo antes do parapeito: 0
        chefe = tag.contains("chefe") ? tag.getString("chefe") : io.github.dyegotkrd.vaporescama.entidade.Caldrax.ID;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putLong("centro", centro.asLong());
        tag.putInt("raio", raio);
        tag.putInt("altura", altura);
        tag.putInt("respiradouros", respiradouros);
        tag.putInt("distancia", distancia);
        tag.putInt("parapeito", parapeito);
        tag.putString("chefe", chefe);
    }

    /** Põe o núcleo e grava nele o chefão do covil (PLAN-0025). */
    static void nucleo(WorldGenLevel nivel, BoundingBox caixa, BlockPos pos, String chefe) {
        if (caixa.isInside(pos)) {
            nivel.setBlock(pos, EstruturaCovil.NUCLEO.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            if (nivel.getBlockEntity(pos) instanceof NucleoCovilBE be) {
                be.definirChefe(chefe);
            }
        }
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
                        estado = parede && Math.floorMod(s, 100) < 9 ? VEIOS.get(Math.floorMod(s >> 8, VEIOS.size())).get() : CASCA;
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
        nucleo(nivel, caixa, centro, chefe);
        poco(nivel, caixa, px, cz, teto);
        for (int i = 0; i < respiradouros; i++) {
            double ang = 2 * Math.PI * i / respiradouros;
            // em volta da boca do poço (entre as colunas px e px+1), não do centro da arena; arredondado igual dos dois lados
            double dx = distancia * Math.cos(ang);
            int x = dx >= 0 ? px + 1 + (int) Math.floor(dx) : px - (int) Math.floor(-dx);
            int z = cz + (int) Math.signum(Math.sin(ang)) * (int) Math.round(Math.abs(distancia * Math.sin(ang)));
            if (caixa.isInside(x, caixa.minY(), z)) {
                por(nivel, caixa, new BlockPos(x, nivel.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1, z),
                        EstruturaCovil.RESPIRADOURO.get().defaultBlockState());
            }
        }
    }

    /**
     * Do teto da arena até {@code parapeito} blocos acima do chão mais alto das colunas do poço (um topo só: em encosta,
     * a escada não passa do tijolo que a segura e não cai), ar e escada por dentro, casca de tijolo em volta. A casca
     * acima do chão é o parapeito que se vê de longe. Só se lê o mapa de altura de coluna deste chunk; com o centro no
     * meio do chunk e o raio do JSON (12), o poço cabe num chunk só.
     */
    private void poco(WorldGenLevel nivel, BoundingBox caixa, int px, int cz, int teto) {
        int topo = Integer.MIN_VALUE;
        for (int x = px - 1; x <= px + 2; x++) {
            for (int z = cz - 1; z <= cz + 1; z++) {
                if (caixa.isInside(x, caixa.minY(), z)) {
                    topo = Math.max(topo, nivel.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z));
                }
            }
        }
        for (int x = px - 1; x <= px + 2; x++) {
            for (int z = cz - 1; z <= cz + 1; z++) {
                if (!caixa.isInside(x, caixa.minY(), z)) {
                    continue;
                }
                boolean dentro = z == cz && (x == px || x == px + 1);
                BlockState estado = !dentro ? POCO : x == px
                        ? Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST) : CAVE_AIR;
                for (int y = teto + 1; y < topo + parapeito; y++) {
                    por(nivel, caixa, new BlockPos(x, y, z), estado);
                }
            }
        }
    }
}
