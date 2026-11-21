package io.github.dyegotkrd.vaporescama.equipamento;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

import static io.github.dyegotkrd.vaporescama.equipamento.Equipamento.campo;

/**
 * Números do drone-chamariz no data map {@code vaporescama:chamariz} (PLAN-0040; regra 2), em
 * {@code data/<ns>/data_maps/item/chamariz.json}: o monstro a até {@code raio} do drone fica distraído {@code distracao}
 * ticks ({@code distracaoChefe} no chefão) e imune {@code imunidade} ticks depois; o drone vai até
 * {@code alcanceLancamento} blocos, paira {@code duracao} ticks e o item fica {@code recarga} ticks em recarga.
 * Na carga: {@code recarga ≥ duracao} (um drone no ar por jogador, sem contador) e {@code distracaoChefe ≤ distracao}.
 */
public record Chamariz(int distracao, int distracaoChefe, int imunidade, double raio, double alcanceLancamento, int duracao, int recarga) {
    private static final Codec<Integer> TICKS = Codec.intRange(0, Integer.MAX_VALUE);
    private static final Codec<Double> BLOCOS = Codec.doubleRange(Double.MIN_VALUE, 64);

    public static final Codec<Chamariz> CODEC = RecordCodecBuilder.<Chamariz>create(i -> i.group(
            campo(TICKS, "distracao").fieldOf("distracao").forGetter(Chamariz::distracao),
            campo(TICKS, "distracao_chefe").fieldOf("distracao_chefe").forGetter(Chamariz::distracaoChefe),
            campo(TICKS, "imunidade").fieldOf("imunidade").forGetter(Chamariz::imunidade),
            campo(BLOCOS, "raio").fieldOf("raio").forGetter(Chamariz::raio),
            campo(BLOCOS, "alcance_lancamento").fieldOf("alcance_lancamento").forGetter(Chamariz::alcanceLancamento),
            campo(Codec.intRange(1, Integer.MAX_VALUE), "duracao").fieldOf("duracao").forGetter(Chamariz::duracao),
            campo(TICKS, "recarga").fieldOf("recarga").forGetter(Chamariz::recarga)
    ).apply(i, Chamariz::new)).validate(Chamariz::validar);

    public static final DataMapType<Item, Chamariz> TIPO = DataMapType
            .builder(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "chamariz"), Registries.ITEM, CODEC).build();

    private static DataResult<Chamariz> validar(Chamariz c) {
        if (c.recarga < c.duracao) {
            return DataResult.error(() -> "campo 'recarga' precisa ser ≥ duracao (" + c.duracao + "): " + c.recarga);
        }
        if (c.distracaoChefe > c.distracao) {
            return DataResult.error(() -> "campo 'distracao_chefe' precisa ser ≤ distracao (" + c.distracao + "): " + c.distracaoChefe);
        }
        return DataResult.success(c);
    }
}
