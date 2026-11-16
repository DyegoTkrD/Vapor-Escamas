package io.github.dyegotkrd.vaporescama.equipamento;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static io.github.dyegotkrd.vaporescama.equipamento.Equipamento.campo;

/**
 * Reforço, no data map {@code vaporescama:reforco}, por item de material (PLAN-0009): o que o material soma ao
 * equipamento quando a bancada de ajuste o põe num encaixe. {@code nome} é a chave de idioma do reforço; os lados
 * {@code arma} e {@code armadura} (pelo menos um) somam aos números do item. Armadura é {@link ArmorItem}; o resto, arma.
 * Campo desconhecido é erro (um erro de digitação somaria zero em silêncio).
 */
public record Reforco(String nome, Optional<Lado> arma, Optional<Lado> armadura) {
    public record Lado(double dano, double velocidadeAtaque, double armadura, double resistencia, Habilidades habilidades) {
        public static final Codec<Lado> CODEC = estrito(RecordCodecBuilder.create(i -> i.group(
                campo(Codec.DOUBLE, "dano").optionalFieldOf("dano", 0.0).forGetter(Lado::dano),
                campo(Codec.DOUBLE, "velocidade_ataque").optionalFieldOf("velocidade_ataque", 0.0).forGetter(Lado::velocidadeAtaque),
                campo(Codec.DOUBLE, "armadura").optionalFieldOf("armadura", 0.0).forGetter(Lado::armadura),
                campo(Codec.DOUBLE, "resistencia").optionalFieldOf("resistencia", 0.0).forGetter(Lado::resistencia),
                campo(Habilidades.CODEC, "habilidades").optionalFieldOf("habilidades", Habilidades.NENHUMA).forGetter(Lado::habilidades)
        ).apply(i, Lado::new)), Set.of("dano", "velocidade_ataque", "armadura", "resistencia", "habilidades"));
    }

    public static final Codec<Reforco> CODEC = estrito(RecordCodecBuilder.<Reforco>create(i -> i.group(
            campo(Codec.STRING, "nome").fieldOf("nome").forGetter(Reforco::nome),
            campo(Lado.CODEC, "arma").optionalFieldOf("arma").forGetter(Reforco::arma),
            campo(Lado.CODEC, "armadura").optionalFieldOf("armadura").forGetter(Reforco::armadura)
    ).apply(i, Reforco::new)), Set.of("nome", "arma", "armadura")).validate(r -> r.arma.isEmpty() && r.armadura.isEmpty()
            ? DataResult.error(() -> "precisa de pelo menos um lado: campo 'arma' ou 'armadura'") : DataResult.success(r));

    public static final DataMapType<Item, Reforco> TIPO = DataMapType
            .builder(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "reforco"), Registries.ITEM, CODEC)
            .synced(CODEC, false).build();

    /** Recusa chave fora de {@code campos}, dizendo qual. */
    static <T> Codec<T> estrito(Codec<T> codec, Set<String> campos) {
        return Codec.of(codec, new Decoder<>() {
            @Override
            public <O> DataResult<Pair<T, O>> decode(DynamicOps<O> ops, O entrada) {
                var mapa = ops.getMap(entrada).result();
                if (mapa.isPresent()) {
                    for (var chave : mapa.get().entries().map(Pair::getFirst).toList()) {
                        String nome = ops.getStringValue(chave).result().orElse("?");
                        if (!campos.contains(nome)) {
                            return DataResult.error(() -> "campo '" + nome + "' desconhecido (conhecidos: " + new java.util.TreeSet<>(campos) + ")");
                        }
                    }
                }
                return codec.decode(ops, entrada);
            }
        });
    }

    public static Optional<Reforco> de(ItemStack material) {
        return Optional.ofNullable(material.getItemHolder().getData(TIPO));
    }

    /** O lado que vale para o item: armadura para {@link ArmorItem}, arma para o resto. */
    public Optional<Lado> lado(ItemStack item) {
        return item.getItem() instanceof ArmorItem ? armadura : arma;
    }

    /**
     * Regra de encaixe da bancada de ajuste (PLAN-0009), fora a saída vazia: há encaixe livre, o material tem o lado
     * do item e o mesmo reforço ainda não está nele.
     */
    public static boolean podeAjustar(int encaixes, List<Holder<Item>> atuais, Holder<Item> material, Optional<Lado> lado) {
        return atuais.size() < encaixes && lado.isPresent() && !atuais.contains(material);
    }
}
