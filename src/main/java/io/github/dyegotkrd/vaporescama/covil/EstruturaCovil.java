package io.github.dyegotkrd.vaporescama.covil;

import com.mojang.serialization.Codec;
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

import java.util.Optional;

/**
 * Covil do Caldrax gerado no mundo (PLAN-0007, Fase 6), como estrutura em Java (o plano previa a troca se o jigsaw
 * não servisse: as peças em NBT precisariam ser montadas no jogo). Uma peça só ({@link PecaCovil}): respiradouros na
 * superfície, poço com escada e a arena funda, perto dos bolsões de magma, com o núcleo no centro. Medidas no JSON
 * da estrutura ({@code data/vaporescama/worldgen/structure/covil_caldrax.json}); espaçamento no structure_set.
 */
public class EstruturaCovil extends Structure {
    public static final DeferredRegister<StructureType<?>> TIPOS = DeferredRegister.create(Registries.STRUCTURE_TYPE, VaporEscama.MODID);
    public static final DeferredRegister<StructurePieceType> PECAS = DeferredRegister.create(Registries.STRUCTURE_PIECE, VaporEscama.MODID);

    public static final MapCodec<EstruturaCovil> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Codec.INT.fieldOf("y_arena").forGetter(e -> e.yArena),
            Codec.intRange(3, 32).fieldOf("raio_arena").forGetter(e -> e.raio),
            Codec.intRange(4, 32).fieldOf("altura_arena").forGetter(e -> e.altura),
            Codec.intRange(0, 16).fieldOf("respiradouros").forGetter(e -> e.respiradouros),
            Codec.intRange(3, 32).fieldOf("distancia_respiradouros").forGetter(e -> e.distancia),
            Codec.intRange(0, 64).fieldOf("cobertura_minima").forGetter(e -> e.cobertura),
            Codec.intRange(0, 8).optionalFieldOf("altura_parapeito", 0).forGetter(e -> e.parapeito)
    ).apply(i, EstruturaCovil::new));

    public static final DeferredHolder<StructureType<?>, StructureType<EstruturaCovil>> TIPO = TIPOS.register("covil", () -> () -> CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PECA = PECAS.register("covil",
            () -> (StructurePieceType.ContextlessType) PecaCovil::new);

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

    final int yArena, raio, altura, respiradouros, distancia, cobertura, parapeito;

    public EstruturaCovil(StructureSettings settings, int yArena, int raio, int altura, int respiradouros, int distancia, int cobertura, int parapeito) {
        super(settings);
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
        return Optional.of(new GenerationStub(new BlockPos(x, superficie, z), construtor -> construtor.addPiece(
                new PecaCovil(new BlockPos(x, y, z), raio, altura, superficie, respiradouros, distancia, parapeito))));
    }

    @Override
    public StructureType<?> type() {
        return TIPO.get();
    }
}
