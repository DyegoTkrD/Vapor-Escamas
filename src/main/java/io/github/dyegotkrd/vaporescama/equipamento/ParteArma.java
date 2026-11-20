package io.github.dyegotkrd.vaporescama.equipamento;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static io.github.dyegotkrd.vaporescama.equipamento.Equipamento.campo;

/**
 * Uma parte de arma montada, no data map {@code vaporescama:parte_arma} (PLAN-0009): qual encaixe ela ocupa, e o que
 * soma à arma. Só a cabeça tem {@code golpe} e {@code corte} (e os dois são obrigatórios nela). Dano, velocidade e
 * durabilidade somam e podem ser negativos fora da cabeça. PLAN-0031: {@code encaixes} (somados aos do item, 0 se
 * ausente) e {@code reparo} (o que repara a arma na bigorna; só no chassi).
 */
public record ParteArma(Tipo parte, Optional<ArmaMontadaTipo.Golpe> golpe, Optional<Integer> corte, double dano,
                        double velocidadeAtaque, int durabilidade, Habilidades habilidades, int encaixes,
                        Optional<Ingredient> reparo) {
    /** Tipos de encaixe de parte; um tipo novo é um valor novo aqui (nome e ordem da dica e do JEI). */
    public enum Tipo implements StringRepresentable {
        CABECA, GUARDA, CHASSI, EMPUNHADURA, POMO;

        public static final Codec<Tipo> CODEC = StringRepresentable.fromEnum(Tipo::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Sem os campos do PLAN-0031 (encaixes 0, sem reparo). */
    public ParteArma(Tipo parte, Optional<ArmaMontadaTipo.Golpe> golpe, Optional<Integer> corte, double dano,
                     double velocidadeAtaque, int durabilidade, Habilidades habilidades) {
        this(parte, golpe, corte, dano, velocidadeAtaque, durabilidade, habilidades, 0, Optional.empty());
    }

    /** Pisos da soma (mecânica, não balanceamento): ataque com velocidade 0 nunca recarregaria. */
    static final double VELOCIDADE_MINIMA = 0.1;

    public static final Codec<ParteArma> CODEC = RecordCodecBuilder.<ParteArma>create(i -> i.group(
            campo(Tipo.CODEC, "parte").fieldOf("parte").forGetter(ParteArma::parte),
            campo(ArmaMontadaTipo.Golpe.CODEC, "golpe").optionalFieldOf("golpe").forGetter(ParteArma::golpe),
            campo(Codec.intRange(0, Integer.MAX_VALUE), "corte").optionalFieldOf("corte").forGetter(ParteArma::corte),
            campo(Codec.DOUBLE, "dano").optionalFieldOf("dano", 0.0).forGetter(ParteArma::dano),
            campo(Codec.DOUBLE, "velocidade_ataque").optionalFieldOf("velocidade_ataque", 0.0).forGetter(ParteArma::velocidadeAtaque),
            campo(Codec.INT, "durabilidade").optionalFieldOf("durabilidade", 0).forGetter(ParteArma::durabilidade),
            campo(Habilidades.CODEC, "habilidades").optionalFieldOf("habilidades", Habilidades.NENHUMA).forGetter(ParteArma::habilidades),
            campo(Codec.intRange(0, 16), "encaixes").optionalFieldOf("encaixes", 0).forGetter(ParteArma::encaixes),
            campo(Ingredient.CODEC_NONEMPTY, "reparo").optionalFieldOf("reparo").forGetter(ParteArma::reparo)
    ).apply(i, ParteArma::new)).validate(ParteArma::validar);

    public static final DataMapType<Item, ParteArma> TIPO = DataMapType
            .builder(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "parte_arma"), Registries.ITEM, CODEC)
            .synced(CODEC, false).build();

    private static DataResult<ParteArma> validar(ParteArma p) {
        if (p.reparo.isPresent() && p.parte != Tipo.CHASSI) {
            return DataResult.error(() -> "campo 'reparo' só vale no chassi (parte " + p.parte.getSerializedName() + ")");
        }
        if (p.parte == Tipo.CABECA) {
            if (p.golpe.isEmpty()) {
                return DataResult.error(() -> "campo 'golpe' faltando (obrigatório na cabeça)");
            }
            if (p.corte.isEmpty()) {
                return DataResult.error(() -> "campo 'corte' faltando (obrigatório na cabeça)");
            }
        } else {
            if (p.golpe.isPresent()) {
                return DataResult.error(() -> "campo 'golpe' só vale na cabeça (parte " + p.parte.getSerializedName() + ")");
            }
            if (p.corte.isPresent()) {
                return DataResult.error(() -> "campo 'corte' só vale na cabeça (parte " + p.parte.getSerializedName() + ")");
            }
        }
        return DataResult.success(p);
    }

    public static Optional<ParteArma> de(ItemStack item) {
        return Optional.ofNullable(item.getItemHolder().getData(TIPO));
    }

    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    /** Armas inválidas já avisadas no log (a soma roda a cada leitura: dica, atributos). */
    private static final java.util.Set<String> AVISADAS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /**
     * Soma das partes da arma montada (revisão do PLAN-0009, rodada 1): vazio sem o componente {@code partes}, com
     * parte sem entrada no data map ou com sequência que não forma o tipo da arma ({@code /give}, loot, item de outro
     * mod removido); nesses dois casos, aviso no log uma vez. Vazio: a arma vale como sem partes (corte 0, durabilidade
     * do registro).
     */
    public static Optional<Soma> daArma(ItemStack arma) {
        List<net.minecraft.core.Holder<Item>> itens = arma.get(Componentes.PARTES.get());
        if (itens == null) {
            return Optional.empty();
        }
        List<ParteArma> partes = new java.util.ArrayList<>();
        for (var h : itens) {
            ParteArma p = h.getData(TIPO);
            if (p == null) {
                avisar(arma, itens, "a parte " + h.getRegisteredName() + " não tem entrada no data map vaporescama:parte_arma");
                return Optional.empty();
            }
            partes.add(p);
        }
        ArmaMontadaTipo tipo = arma.getItemHolder().getData(ArmaMontadaTipo.TIPO);
        if (tipo == null || !tipo.aceita(partes)) {
            avisar(arma, itens, "as partes não formam o tipo da arma em vaporescama:arma_montada");
            return Optional.empty();
        }
        return Optional.of(somar(partes));
    }

    private static void avisar(ItemStack arma, List<net.minecraft.core.Holder<Item>> itens, String motivo) {
        String chave = arma.getItemHolder().getRegisteredName() + " " + itens.stream().map(net.minecraft.core.Holder::getRegisteredName).toList();
        if (AVISADAS.add(chave)) {
            LOGGER.warn("Vapor & Escama: arma montada {}: {}; vale como arma sem partes", chave, motivo);
        }
    }

    /** Números de uma arma montada. */
    public record Soma(int corte, double dano, double velocidadeAtaque, int durabilidade, Habilidades habilidades, int encaixes) {}

    /**
     * Corte da cabeça (sem cabeça, 0); dano, velocidade e durabilidade somados, com os pisos (dano ≥ 0, velocidade
     * &gt; 0, durabilidade ≥ 1); habilidades e encaixes juntos.
     */
    public static Soma somar(List<ParteArma> partes) {
        int corte = partes.stream().filter(p -> p.parte == Tipo.CABECA).findFirst().flatMap(ParteArma::corte).orElse(0);
        double dano = 0, velocidade = 0;
        int durabilidade = 0, encaixes = 0;
        Habilidades h = Habilidades.NENHUMA;
        for (ParteArma p : partes) {
            encaixes += p.encaixes;
            dano += p.dano;
            velocidade += p.velocidadeAtaque;
            durabilidade += p.durabilidade;
            h = h.mais(p.habilidades);
        }
        return new Soma(corte, Math.max(0, dano), Math.max(VELOCIDADE_MINIMA, velocidade), Math.max(1, durabilidade), h, encaixes);
    }
}
