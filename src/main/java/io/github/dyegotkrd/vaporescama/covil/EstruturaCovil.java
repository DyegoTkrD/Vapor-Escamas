package io.github.dyegotkrd.vaporescama.covil;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Map;
import java.util.Optional;
import java.util.function.IntBinaryOperator;

/**
 * Covil do Caldrax gerado no mundo (PLAN-0007, Fase 6), como estrutura em Java (o plano previa a troca se o jigsaw
 * não servisse: as peças em NBT precisariam ser montadas no jogo). Uma peça só ({@link PecaCovil}): respiradouros na
 * superfície, poço com escada e a arena funda, perto dos bolsões de magma, com o núcleo no centro. Medidas no JSON
 * da estrutura ({@code data/vaporescama/worldgen/structure/covil_caldrax.json}); espaçamento no structure_set.
 *
 * <p>PLAN-0025: o mesmo tipo serve a todo chefão. {@code chefe} (o id que o núcleo grava e o covil registra) e
 * {@code peca} (o desenho, um por chefão, registrado em {@link #FABRICAS}) são opcionais e valem {@code caldrax} e
 * {@code covil}: o JSON do Caldrax carrega sem edição. Os três campos da galeria só a mina lê.
 */
public class EstruturaCovil extends Structure {
    public static final DeferredRegister<StructureType<?>> TIPOS = DeferredRegister.create(Registries.STRUCTURE_TYPE, VaporEscama.MODID);
    public static final DeferredRegister<StructurePieceType> PECAS = DeferredRegister.create(Registries.STRUCTURE_PIECE, VaporEscama.MODID);

    /** Desenho do covil a partir dos números do JSON: centro da arena, superfície no centro e a altura do chão em (x, z). */
    @FunctionalInterface
    public interface Fabrica {
        net.minecraft.world.level.levelgen.structure.StructurePiece criar(EstruturaCovil e, BlockPos centro, int superficie, IntBinaryOperator chao);
    }

    /** As peças por nome ({@code peca} no JSON); chefão novo acrescenta a sua aqui. */
    public static final Map<String, Fabrica> FABRICAS = Map.of(
            "covil", (e, c, sup, chao) -> new PecaCovil(c, e.raio, e.altura, sup, e.respiradouros, e.distancia, e.parapeito, e.chefe),
            "mina", PecaMina::de,
            "fabrica", PecaFabrica::de, // PLAN-0033
            "lagoa", PecaLagoa::de, // PLAN-0034: a lagoa da Leviatã, na superfície
            "colmeia", PecaColmeia::de); // PLAN-0035: a céu aberto

    /** Peça desconhecida é erro de carga, com o campo (PLAN-0025). */
    static final Codec<String> PECA_CODEC = Codec.STRING.validate(p -> FABRICAS.containsKey(p) ? DataResult.success(p)
            : DataResult.error(() -> "campo 'peca' desconhecida: '" + p + "' (aceitas: " + String.join(", ", new java.util.TreeSet<>(FABRICAS.keySet())) + ")"));

    public static final MapCodec<EstruturaCovil> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Codec.INT.fieldOf("y_arena").forGetter(e -> e.yArena),
            Codec.intRange(3, 32).fieldOf("raio_arena").forGetter(e -> e.raio),
            Codec.intRange(4, 32).fieldOf("altura_arena").forGetter(e -> e.altura),
            Codec.intRange(0, 16).fieldOf("respiradouros").forGetter(e -> e.respiradouros),
            Codec.intRange(3, 32).fieldOf("distancia_respiradouros").forGetter(e -> e.distancia),
            Codec.intRange(0, 64).fieldOf("cobertura_minima").forGetter(e -> e.cobertura),
            Codec.intRange(0, 8).optionalFieldOf("altura_parapeito", 0).forGetter(e -> e.parapeito),
            Codec.STRING.optionalFieldOf("chefe", io.github.dyegotkrd.vaporescama.entidade.Caldrax.ID).forGetter(e -> e.chefe),
            PECA_CODEC.optionalFieldOf("peca", "covil").forGetter(e -> e.peca),
            Codec.intRange(4, 15).optionalFieldOf("largura_galeria", 5).forGetter(e -> e.larguraGaleria),
            Codec.intRange(3, 8).optionalFieldOf("altura_galeria", 4).forGetter(e -> e.alturaGaleria),
            Codec.intRange(0, 64).optionalFieldOf("distancia_poco", 0).forGetter(e -> e.distanciaPoco)
    ).apply(i, EstruturaCovil::new));

    public static final DeferredHolder<StructureType<?>, StructureType<EstruturaCovil>> TIPO = TIPOS.register("covil", () -> () -> CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PECA = PECAS.register("covil",
            () -> (StructurePieceType.ContextlessType) PecaCovil::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PECA_MINA = PECAS.register("covil_mina",
            () -> (StructurePieceType.ContextlessType) PecaMina::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PECA_FABRICA = PECAS.register("covil_fabrica",
            () -> (StructurePieceType.ContextlessType) PecaFabrica::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PECA_LAGOA = PECAS.register("covil_lagoa",
            () -> (StructurePieceType.ContextlessType) PecaLagoa::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PECA_COLMEIA = PECAS.register("covil_colmeia",
            () -> (StructurePieceType.ContextlessType) PecaColmeia::new);

    public static final DeferredBlock<RespiradouroBlock> RESPIRADOURO = Maquinas.BLOCOS.register("respiradouro", () -> new RespiradouroBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).strength(3f, 6f).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE)));
    public static final DeferredBlock<NucleoCovilBlock> NUCLEO = Maquinas.BLOCOS.register("nucleo_covil", () -> new NucleoCovilBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.FIRE).strength(-1f, 3600000f).noLootTable().lightLevel(e -> 7)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NucleoCovilBE>> NUCLEO_BE = Maquinas.BES.register("nucleo_covil",
            () -> BlockEntityType.Builder.of(NucleoCovilBE::new, NUCLEO.get()).build(null));

    static {
        Maquinas.ITENS.register("respiradouro", () -> new BlockItem(RESPIRADOURO.get(), new Item.Properties()));
    }

    /** Antes de {@code Maquinas.registrar}: os blocos acima entram nos registros de Maquinas. */
    public static void registrar(IEventBus modBus) {
        TIPOS.register(modBus);
        PECAS.register(modBus);
    }

    public final int yArena, raio, altura, respiradouros, distancia, cobertura, parapeito, larguraGaleria, alturaGaleria, distanciaPoco;
    public final String chefe, peca;

    public EstruturaCovil(StructureSettings settings, int yArena, int raio, int altura, int respiradouros, int distancia, int cobertura, int parapeito,
                          String chefe, String peca, int larguraGaleria, int alturaGaleria, int distanciaPoco) {
        super(settings);
        this.chefe = chefe;
        this.peca = peca;
        this.larguraGaleria = larguraGaleria;
        this.alturaGaleria = alturaGaleria;
        this.distanciaPoco = distanciaPoco;
        this.yArena = yArena;
        this.raio = raio;
        this.altura = altura;
        this.respiradouros = respiradouros;
        this.distancia = distancia;
        this.cobertura = cobertura;
        this.parapeito = parapeito;
    }

    /**
     * No meio do chunk: a superfície decide o bioma (o ponto da estrutura fica nela; lá embaixo seria bioma de caverna)
     * e a arena precisa de {@code cobertura_minima} blocos de rocha em cima, senão não há covil aqui.
     */
    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        int x = ctx.chunkPos().getMiddleBlockX(), z = ctx.chunkPos().getMiddleBlockZ();
        int superficie = ctx.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
        int y = Math.max(yArena, ctx.heightAccessor().getMinBuildHeight() + 2);
        if (superficie - (y + altura + 1) < cobertura) {
            return Optional.empty();
        }
        IntBinaryOperator chao = (cx, cz) -> ctx.chunkGenerator().getFirstOccupiedHeight(cx, cz, Heightmap.Types.WORLD_SURFACE_WG,
                ctx.heightAccessor(), ctx.randomState());
        return Optional.of(new GenerationStub(new BlockPos(x, superficie, z), construtor -> construtor.addPiece(
                peca(new BlockPos(x, y, z), superficie, chao))));
    }

    /** A peça deste covil com a arena em {@code centro} (público para os testes, que montam a peça fora da geração). */
    public net.minecraft.world.level.levelgen.structure.StructurePiece peca(BlockPos centro, int superficie, IntBinaryOperator chao) {
        return FABRICAS.get(peca).criar(this, centro, superficie, chao);
    }

    @Override
    public StructureType<?> type() {
        return TIPO.get();
    }
}
