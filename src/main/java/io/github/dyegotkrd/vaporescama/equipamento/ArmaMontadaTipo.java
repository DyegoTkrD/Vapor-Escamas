package io.github.dyegotkrd.vaporescama.equipamento;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.DataMapsUpdatedEvent;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static io.github.dyegotkrd.vaporescama.equipamento.Equipamento.campo;

/**
 * Tipo de arma montada, no data map {@code vaporescama:arma_montada}, por item de arma (PLAN-0009): o golpe da cabeça
 * que ele aceita e a lista ordenada, de cima para baixo, dos encaixes de parte. Uma cabeça só, de 2 a 5 partes. Tipo
 * de arma novo é um item mais uma entrada aqui; a montadora não muda.
 */
public record ArmaMontadaTipo(Golpe golpe, List<ParteArma.Tipo> partes) {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final int MIN_PARTES = 2, MAX_PARTES = 5;

    public enum Golpe implements StringRepresentable {
        LAMINA, MARTELO;

        public static final Codec<Golpe> CODEC = StringRepresentable.fromEnum(Golpe::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final Codec<ArmaMontadaTipo> CODEC = RecordCodecBuilder.<ArmaMontadaTipo>create(i -> i.group(
            campo(Golpe.CODEC, "golpe").fieldOf("golpe").forGetter(ArmaMontadaTipo::golpe),
            campo(ParteArma.Tipo.CODEC.listOf(), "partes").fieldOf("partes").forGetter(ArmaMontadaTipo::partes)
    ).apply(i, ArmaMontadaTipo::new)).validate(ArmaMontadaTipo::validar);

    public static final DataMapType<Item, ArmaMontadaTipo> TIPO = DataMapType
            .builder(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "arma_montada"), Registries.ITEM, CODEC)
            .synced(CODEC, false).build();

    private static DataResult<ArmaMontadaTipo> validar(ArmaMontadaTipo t) {
        long cabecas = t.partes.stream().filter(p -> p == ParteArma.Tipo.CABECA).count();
        if (cabecas != 1) {
            return DataResult.error(() -> "campo 'partes' precisa de exatamente uma cabeca (tem " + cabecas + ")");
        }
        if (t.partes.size() < MIN_PARTES || t.partes.size() > MAX_PARTES) {
            return DataResult.error(() -> "campo 'partes' precisa de " + MIN_PARTES + " a " + MAX_PARTES + " partes (tem " + t.partes.size() + ")");
        }
        return DataResult.success(t);
    }

    /** O item de arma cujo tipo tem este golpe e esta sequência de partes; dois iguais (erro de carga) não montam nenhum. */
    public static Optional<Item> para(Golpe golpe, List<ParteArma.Tipo> sequencia) {
        List<ResourceKey<Item>> achados = BuiltInRegistries.ITEM.getDataMap(TIPO).entrySet().stream()
                .filter(e -> e.getValue().golpe == golpe && e.getValue().partes.equals(sequencia)).map(Map.Entry::getKey).toList();
        return achados.size() == 1 ? BuiltInRegistries.ITEM.getOptional(achados.get(0)) : Optional.empty();
    }

    /** Se {@code sequencia} começa este tipo: os tipos de parte na ordem, e a cabeça (se veio) com o golpe dele. */
    boolean comeca(List<ParteArma> sequencia) {
        if (sequencia.size() > partes.size()) {
            return false;
        }
        for (int i = 0; i < sequencia.size(); i++) {
            ParteArma p = sequencia.get(i);
            if (p.parte() != partes.get(i) || p.golpe().map(g -> g != golpe).orElse(false)) {
                return false;
            }
        }
        return true;
    }

    /** Se as partes formam este tipo inteiro (a arma montada que um /give ou loot trouxe pode não formar). */
    public boolean aceita(List<ParteArma> sequencia) {
        return sequencia.size() == partes.size() && comeca(sequencia);
    }

    /** Se a sequência é o começo de algum tipo de arma: o funil da montadora só põe a parte que a mantém assim. */
    public static boolean comecoValido(List<ParteArma> sequencia) {
        return BuiltInRegistries.ITEM.getDataMap(TIPO).values().stream().anyMatch(t -> t.comeca(sequencia));
    }

    /** Dois tipos com o mesmo golpe e a mesma sequência: erro no log (a montadora não monta nenhum dos dois). */
    public static void aoAtualizar(DataMapsUpdatedEvent event) {
        event.ifRegistry(Registries.ITEM, r -> repetidos(r.getDataMap(TIPO)).forEach((t, itens) ->
                LOGGER.error("Vapor & Escama: data map vaporescama:arma_montada: {} têm o mesmo golpe e as mesmas partes ({}); nenhum monta",
                        itens, t)));
    }

    static Map<ArmaMontadaTipo, List<ResourceKey<Item>>> repetidos(Map<ResourceKey<Item>, ArmaMontadaTipo> mapa) {
        Map<ArmaMontadaTipo, List<ResourceKey<Item>>> porTipo = new HashMap<>();
        mapa.forEach((item, t) -> porTipo.computeIfAbsent(t, k -> new java.util.ArrayList<>()).add(item));
        porTipo.values().removeIf(l -> l.size() < 2);
        return porTipo;
    }
}
