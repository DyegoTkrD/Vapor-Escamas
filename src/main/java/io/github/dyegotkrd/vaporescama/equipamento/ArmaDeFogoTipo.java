package io.github.dyegotkrd.vaporescama.equipamento;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

import java.util.List;
import java.util.Optional;

import static io.github.dyegotkrd.vaporescama.equipamento.Equipamento.campo;

/**
 * Números de uma arma de fogo no data map {@code vaporescama:arma_de_fogo} (PLAN-0032; regra 2), por item de arma:
 * {@code corte} contra a dureza das partes, {@code alcance} do raio em blocos, {@code recarga} (ticks segurando o uso),
 * {@code intervalo} (ticks de espera depois do tiro, por tipo de arma) e {@code tombo} (fração do dano que a bala soma ao
 * tombo, sem nunca disparar). {@code municoes}: de 1 a 3 jeitos de carregar, na ordem de preferência, cada um com os
 * itens que gasta (1 a 3, um de cada) e o {@code dano} do tiro; a bala de rebite é a munição barata da pistola.
 * PLAN-0038: {@code cargas}, quantos tiros a arma guarda com o {@code segunda_carga} do Artilheiro (1 ou 2); {@code marca},
 * ticks que a bala com {@code bala_marcada} marca o chefão.
 */
public record ArmaDeFogoTipo(int corte, double alcance, int recarga, int intervalo, double tombo, List<Municao> municoes, int cargas, int marca) {
    /** Um jeito de carregar: o primeiro item é a bala, que a arma carregada guarda ({@link Componentes#CARREGADA}). */
    public record Municao(List<Holder<Item>> consome, double dano) {
        public static final Codec<Municao> CODEC = RecordCodecBuilder.<Municao>create(i -> i.group(
                campo(BuiltInRegistries.ITEM.holderByNameCodec().listOf(), "consome").fieldOf("consome").forGetter(Municao::consome),
                campo(Codec.doubleRange(Double.MIN_VALUE, Double.MAX_VALUE), "dano").fieldOf("dano").forGetter(Municao::dano)
        ).apply(i, Municao::new)).validate(m -> m.consome.isEmpty() || m.consome.size() > 3
                ? DataResult.error(() -> "campo 'consome' precisa de 1 a 3 itens (tem " + m.consome.size() + ")") : DataResult.success(m));

        public Item bala() {
            return consome.get(0).value();
        }
    }

    public static final Codec<ArmaDeFogoTipo> CODEC = RecordCodecBuilder.<ArmaDeFogoTipo>create(i -> i.group(
            campo(Codec.intRange(0, Integer.MAX_VALUE), "corte").fieldOf("corte").forGetter(ArmaDeFogoTipo::corte),
            campo(Codec.doubleRange(Double.MIN_VALUE, Double.MAX_VALUE), "alcance").fieldOf("alcance").forGetter(ArmaDeFogoTipo::alcance),
            campo(Codec.intRange(1, Integer.MAX_VALUE), "recarga").fieldOf("recarga").forGetter(ArmaDeFogoTipo::recarga),
            campo(Codec.intRange(0, Integer.MAX_VALUE), "intervalo").fieldOf("intervalo").forGetter(ArmaDeFogoTipo::intervalo),
            campo(Codec.DOUBLE, "tombo").fieldOf("tombo").forGetter(ArmaDeFogoTipo::tombo),
            campo(Municao.CODEC.listOf(), "municoes").fieldOf("municoes").forGetter(ArmaDeFogoTipo::municoes),
            campo(Codec.intRange(1, 2), "cargas").fieldOf("cargas").forGetter(ArmaDeFogoTipo::cargas),
            campo(Codec.intRange(0, Integer.MAX_VALUE), "marca").fieldOf("marca").forGetter(ArmaDeFogoTipo::marca)
    ).apply(i, ArmaDeFogoTipo::new)).validate(ArmaDeFogoTipo::validar);

    public static final DataMapType<Item, ArmaDeFogoTipo> TIPO = DataMapType
            .builder(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "arma_de_fogo"), Registries.ITEM, CODEC)
            .synced(CODEC, false).build();

    private static DataResult<ArmaDeFogoTipo> validar(ArmaDeFogoTipo t) {
        if (!(t.tombo >= 0 && t.tombo <= 1)) {
            return DataResult.error(() -> "campo 'tombo' fora de 0 a 1 (" + t.tombo + ")");
        }
        if (t.municoes.isEmpty() || t.municoes.size() > 3) {
            return DataResult.error(() -> "campo 'municoes' precisa de 1 a 3 jeitos de carregar (tem " + t.municoes.size() + ")");
        }
        return DataResult.success(t);
    }

    public static Optional<ArmaDeFogoTipo> de(ItemStack item) {
        return Optional.ofNullable(item.getItemHolder().getData(TIPO));
    }

    /** O jeito de carregar cuja bala é {@code bala}; se o /reload o tirou, o primeiro (a arma carregada não perde o tiro). */
    public Municao municao(Item bala) {
        return municoes.stream().filter(m -> m.bala() == bala).findFirst().orElse(municoes.get(0));
    }

    /** O maior dano entre as munições (a tabela das armas confere este contra a lâmina). */
    public double danoMaximo() {
        return municoes.stream().mapToDouble(Municao::dano).max().orElse(0);
    }
}
