package io.github.dyegotkrd.vaporescama.covil;

import io.github.dyegotkrd.vaporescama.mundo.Minerios;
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
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import java.util.List;
import java.util.function.IntBinaryOperator;
import java.util.function.Supplier;

/**
 * Mina abandonada da Aranha-caldeira (PLAN-0025), numa peça só, como a {@link PecaCovil}: a arena (casca fechada contra
 * caverna e aquífero, piso de ardósia e cascalho com trilhos soltos, correntes pendendo do teto, núcleo no centro), uma
 * galeria da parede leste até o poço, com molduras de madeira e trilho, e o poço com escada até um castelete de madeira
 * na superfície, com lanterna, e respiradouros em volta da boca. Medidas no JSON da estrutura.
 *
 * <p>O poço fica a {@code distancia_poco} blocos a leste do centro, que está no meio de um chunk: com 32, cai no meio do
 * chunk dois chunks ao lado, e o poço, o castelete e os respiradouros (até 7 blocos da boca) leem o mapa de altura de um
 * chunk só (o comentário de {@code PecaCovil.poco} explica a restrição). Cada chunk põe só o que cai na sua caixa.
 */
public class PecaMina extends StructurePiece {
    private static final BlockState PISO = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
    private static final BlockState CASCALHO = Blocks.GRAVEL.defaultBlockState();
    private static final BlockState CASCA = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
    private static final BlockState MADEIRA = Blocks.SPRUCE_PLANKS.defaultBlockState();
    private static final BlockState POSTE = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
    private static final BlockState CORRENTE = Blocks.CHAIN.defaultBlockState();
    /** Cinábrio (o minério do tier 2, PLAN-0023) e os metais do jogo base nas paredes: a aranha mora numa mina. */
    private static final List<Supplier<BlockState>> VEIOS = List.of(
            () -> Minerios.CINABRIO.ardosia().get().defaultBlockState(), Blocks.DEEPSLATE_IRON_ORE::defaultBlockState,
            Blocks.DEEPSLATE_COPPER_ORE::defaultBlockState, Blocks.DEEPSLATE_COAL_ORE::defaultBlockState);
    /** Altura do castelete acima da boca do poço e espaço entre molduras da galeria: aparência, não balanceamento. */
    private static final int CASTELETE = 8, MOLDURA = 4;

    private final BlockPos centro;
    private final int raio, altura, respiradouros, distancia, parapeito, largura, alturaGaleria, distanciaPoco;
    private final String chefe;

    /** A peça da mina com os números do JSON ({@link EstruturaCovil#FABRICAS}). */
    static PecaMina de(EstruturaCovil e, BlockPos centro, int superficie, IntBinaryOperator chao) {
        int px = centro.getX() + e.distanciaPoco;
        return new PecaMina(centro, e.raio, e.altura, Math.max(superficie, chao.applyAsInt(px, centro.getZ())), e.respiradouros, e.distancia,
                e.parapeito, e.larguraGaleria, e.alturaGaleria, e.distanciaPoco, e.chefe);
    }

    /** {@code superficie}: a mais alta prevista (centro ou poço), só para a caixa. */
    public PecaMina(BlockPos centro, int raio, int altura, int superficie, int respiradouros, int distancia, int parapeito,
                    int largura, int alturaGaleria, int distanciaPoco, String chefe) {
        super(EstruturaCovil.PECA_MINA.get(), 0, caixa(centro, raio, altura, superficie, distancia, distanciaPoco));
        this.centro = centro;
        this.raio = raio;
        this.altura = altura;
        this.respiradouros = respiradouros;
        this.distancia = distancia;
        this.parapeito = parapeito;
        this.largura = largura;
        this.alturaGaleria = alturaGaleria;
        this.distanciaPoco = distanciaPoco;
        this.chefe = chefe;
    }

    private static BoundingBox caixa(BlockPos c, int raio, int altura, int superficie, int distancia, int distanciaPoco) {
        int lado = Math.max(raio + 1, distancia + 1);
        return new BoundingBox(c.getX() - raio - 1, c.getY() - 1, c.getZ() - lado,
                c.getX() + distanciaPoco + Math.max(2, distancia + 1), Math.max(superficie, c.getY() + altura + 1) + CASTELETE + 16, c.getZ() + lado);
    }

    public PecaMina(CompoundTag tag) {
        super(EstruturaCovil.PECA_MINA.get(), tag);
        centro = BlockPos.of(tag.getLong("centro"));
        raio = tag.getInt("raio");
        altura = tag.getInt("altura");
        respiradouros = tag.getInt("respiradouros");
        distancia = tag.getInt("distancia");
        parapeito = tag.getInt("parapeito");
        largura = tag.getInt("largura");
        alturaGaleria = tag.getInt("altura_galeria");
        distanciaPoco = tag.getInt("distancia_poco");
        chefe = tag.getString("chefe");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putLong("centro", centro.asLong());
        tag.putInt("raio", raio);
        tag.putInt("altura", altura);
        tag.putInt("respiradouros", respiradouros);
        tag.putInt("distancia", distancia);
        tag.putInt("parapeito", parapeito);
        tag.putInt("largura", largura);
        tag.putInt("altura_galeria", alturaGaleria);
        tag.putInt("distancia_poco", distanciaPoco);
        tag.putString("chefe", chefe);
    }

    /** Sorteio fixo pela posição (o mesmo em todo chunk que passar por ela). */
    private static int sorte(int x, int y, int z) {
        return (int) (Mth.getSeed(x, y, z) >>> 33);
    }

    /** Casca com veios em blocos de 2×2×2 (lê como veio, não como ruído); a mesma conta na arena e na galeria. */
    private static BlockState casca(int x, int y, int z) {
        int s = sorte(x >> 1, y >> 1, z >> 1);
        return Math.floorMod(s, 100) < 7 ? VEIOS.get(Math.floorMod(s >> 8, VEIOS.size())).get() : CASCA;
    }

    private static BlockState escada(Direction frente) {
        return Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, frente);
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
        int cx = centro.getX(), cy = centro.getY(), cz = centro.getZ(), teto = cy + altura + 1;
        int px = cx + distanciaPoco, z0 = cz - (largura - 1) / 2, z1 = z0 + largura - 1, gy = cy + alturaGaleria;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        // Arena; a parede leste fica aberta na seção da galeria.
        for (int x = Math.max(caixa.minX(), cx - raio - 1); x <= Math.min(caixa.maxX(), cx + raio + 1); x++) {
            for (int z = Math.max(caixa.minZ(), cz - raio - 1); z <= Math.min(caixa.maxZ(), cz + raio + 1); z++) {
                int dx = x - cx, dz = z - cz;
                boolean parede = Math.abs(dx) == raio + 1 || Math.abs(dz) == raio + 1;
                boolean portal = dx == raio + 1 && z >= z0 && z <= z1;
                int corrente = Math.abs(dx) > 2 && Math.abs(dz) > 2 && Math.floorMod(sorte(x, 0, z), 37) == 0
                        ? 1 + Math.floorMod(sorte(x, 1, z), 3) : 0; // os cabos: 1 a 3 blocos pendendo do teto
                for (int y = cy - 1; y <= teto; y++) {
                    BlockState estado;
                    if (y == cy - 1 || y == teto || parede && !(portal && y > cy && y <= gy)) {
                        estado = casca(x, y, z);
                    } else if (y == cy) {
                        estado = Math.floorMod(sorte(x, y, z), 5) == 0 ? CASCALHO : PISO;
                    } else if (y == cy + 1 && !parede && Math.abs(dx) > 2 && Math.floorMod(sorte(x, y, z), 23) == 0) {
                        estado = Blocks.RAIL.defaultBlockState(); // trilho solto
                    } else if (y >= teto - corrente) {
                        estado = CORRENTE;
                    } else {
                        estado = CAVE_AIR;
                    }
                    por(nivel, caixa, p, x, y, z, estado);
                }
            }
        }
        PecaCovil.nucleo(nivel, caixa, centro, chefe);
        // Galeria, da parede leste da arena até o poço; molduras de madeira a cada MOLDURA blocos, trilho no meio.
        int inicio = cx + raio + 1;
        for (int x = Math.max(caixa.minX(), inicio); x <= Math.min(caixa.maxX(), px + 1); x++) {
            boolean moldura = (x - inicio) % MOLDURA == MOLDURA / 2 && x <= px;
            for (int z = Math.max(caixa.minZ(), z0 - 1); z <= Math.min(caixa.maxZ(), z1 + 1); z++) {
                boolean lado = z == z0 - 1 || z == z1 + 1;
                for (int y = cy; y <= gy + 1; y++) {
                    BlockState estado;
                    if (y == cy) {
                        estado = lado || x == px + 1 ? casca(x, y, z) : PISO;
                    } else if (x == inicio && (lado || y == gy + 1)) {
                        continue; // parede da arena, já posta
                    } else if (y == gy + 1) {
                        estado = moldura ? MADEIRA : casca(x, y, z);
                    } else if (lado || x == px + 1) {
                        estado = moldura && lado ? POSTE : casca(x, y, z);
                    } else if (x == px && z == cz) {
                        estado = escada(Direction.WEST);
                    } else if (y == cy + 1 && z == cz && x > inicio && x < px) {
                        estado = Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST);
                    } else {
                        estado = CAVE_AIR;
                    }
                    por(nivel, caixa, p, x, y, z, estado);
                }
            }
        }
        poco(nivel, caixa, p, px, cz, gy + 1);
    }

    /**
     * Do teto da galeria até {@code parapeito} blocos acima do chão mais alto das colunas do poço, escada (presa na
     * parede leste) e madeira em volta; em cima, o castelete: quatro postes do chão até {@link #CASTELETE} acima da
     * boca, a armação no alto e a lanterna pendurada; os respiradouros no chão em volta. Só lê o mapa de altura de
     * coluna da caixa (o poço e o que o cerca ficam num chunk só).
     */
    private void poco(WorldGenLevel nivel, BoundingBox caixa, BlockPos.MutableBlockPos p, int px, int cz, int tetoGaleria) {
        if (!caixa.isInside(px, caixa.minY(), cz)) {
            return;
        }
        int topo = Integer.MIN_VALUE;
        for (int x = px - 1; x <= px + 1; x++) {
            for (int z = cz - 1; z <= cz + 1; z++) {
                topo = Math.max(topo, nivel.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z));
            }
        }
        for (int x = px - 1; x <= px + 1; x++) {
            for (int z = cz - 1; z <= cz + 1; z++) {
                BlockState estado = x == px && z == cz ? escada(Direction.WEST) : MADEIRA;
                for (int y = tetoGaleria; y < topo + parapeito; y++) {
                    por(nivel, caixa, p, x, y, z, estado);
                }
            }
        }
        int alto = topo + CASTELETE;
        for (int x = px - 2; x <= px + 2; x++) {
            for (int z = cz - 2; z <= cz + 2; z++) {
                boolean canto = Math.abs(x - px) == 2 && Math.abs(z - cz) == 2;
                if (canto) {
                    for (int y = nivel.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z); y < alto; y++) {
                        por(nivel, caixa, p, x, y, z, POSTE);
                    }
                }
                if (Math.abs(x - px) == 2 || Math.abs(z - cz) == 2 || z == cz) { // armação: o aro e a viga da roldana
                    por(nivel, caixa, p, x, alto, z, MADEIRA);
                }
            }
        }
        por(nivel, caixa, p, px, alto - 1, cz, CORRENTE);
        por(nivel, caixa, p, px, alto - 2, cz, CORRENTE);
        por(nivel, caixa, p, px, alto - 3, cz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        for (int i = 0; i < respiradouros; i++) {
            double ang = 2 * Math.PI * (i + 0.5) / respiradouros;
            int x = px + (int) Math.round(distancia * Math.cos(ang)), z = cz + (int) Math.round(distancia * Math.sin(ang));
            if (caixa.isInside(x, caixa.minY(), z)) {
                por(nivel, caixa, p, x, nivel.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1, z,
                        EstruturaCovil.RESPIRADOURO.get().defaultBlockState());
            }
        }
    }
}
