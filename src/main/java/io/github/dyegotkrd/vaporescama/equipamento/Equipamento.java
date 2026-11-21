package io.github.dyegotkrd.vaporescama.equipamento;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.datafixers.util.Pair;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

import java.util.List;
import java.util.Optional;

/**
 * Números de uma arma no data map {@code vaporescama:equipamento}, em {@code data/<ns>/data_maps/item/equipamento.json}
 * (PLAN-0007; Regras Invioláveis, regra 2): {@code corte} contra a dureza das partes, {@code dano} e
 * {@code velocidade_ataque} como a dica do item mostra (o total, não o modificador). Recarrega com /reload, aceita item
 * de outro mod e vai para o cliente (a dica do item usa). Item sem entrada: corte 0 e atributos do próprio item.
 * Durabilidade e encantabilidade ficam no {@code Tier} em Java: são fixadas no registro do item. PLAN-0009: {@code encaixes}
 * (quantos reforços a peça recebe), {@code armadura} e {@code resistencia} (peças de armadura) e {@code habilidades} ({@link Habilidades}); a arma montada soma as partes ({@link #de}).
 */
public record Equipamento(Optional<Integer> corte, Optional<Double> dano, Optional<Double> velocidadeAtaque,
                          Optional<Double> armadura, Optional<Double> resistencia, Optional<Integer> encaixes, Habilidades habilidades) {
    public static final Codec<Equipamento> CODEC = RecordCodecBuilder.create(i -> i.group(
            campo(Codec.intRange(0, Integer.MAX_VALUE), "corte").optionalFieldOf("corte").forGetter(Equipamento::corte),
            campo(Codec.doubleRange(0, Double.MAX_VALUE), "dano").optionalFieldOf("dano").forGetter(Equipamento::dano),
            campo(Codec.doubleRange(Double.MIN_VALUE, Double.MAX_VALUE), "velocidade_ataque").optionalFieldOf("velocidade_ataque")
                    .forGetter(Equipamento::velocidadeAtaque),
            campo(Codec.doubleRange(0, Double.MAX_VALUE), "armadura").optionalFieldOf("armadura").forGetter(Equipamento::armadura),
            campo(Codec.doubleRange(0, Double.MAX_VALUE), "resistencia").optionalFieldOf("resistencia").forGetter(Equipamento::resistencia),
            campo(Codec.intRange(0, 16), "encaixes").optionalFieldOf("encaixes").forGetter(Equipamento::encaixes),
            campo(Habilidades.CODEC, "habilidades").optionalFieldOf("habilidades", Habilidades.NENHUMA).forGetter(Equipamento::habilidades)
    ).apply(i, Equipamento::new));

    /** Tipo de golpe por tag (PLAN-0009): fora das duas, o golpe é {@code OUTRO}. */
    public static final TagKey<Item> LAMINAS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "laminas"));
    public static final TagKey<Item> MARTELOS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "martelos"));

    public static final DataMapType<Item, Equipamento> TIPO = DataMapType
            .builder(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "equipamento"), Registries.ITEM, CODEC)
            .synced(CODEC, false).build();

    /** O erro do codec do jogo não diz o campo; este diz ("campo 'corte': Not a number: dois"). */
    static <T> Codec<T> campo(Codec<T> codec, String nome) {
        return Codec.of(codec, new Decoder<>() {
            @Override
            public <O> DataResult<Pair<T, O>> decode(DynamicOps<O> ops, O entrada) {
                return codec.decode(ops, entrada).mapError(e -> "campo '" + nome + "': " + e);
            }
        });
    }

    public static void registrar(RegisterDataMapTypesEvent event) {
        event.register(TIPO);
        event.register(ParteArma.TIPO);
        event.register(ArmaMontadaTipo.TIPO);
        event.register(Reforco.TIPO);
        event.register(ArmaDeFogoTipo.TIPO);
        event.register(Chamariz.TIPO); // PLAN-0040
    }

    /**
     * Porta única dos números efetivos de uma pilha (PLAN-0009): arma montada (componente {@code partes}) soma as
     * partes ({@link ParteArma#daArma}; partes que não formam o tipo da arma valem como sem partes), com encaixes e habilidades do item; sem o componente, o data map do item. Nos
     * dois casos, mais o lado certo de cada reforço do componente {@code reforcos}. Calculado a cada leitura: /reload
     * muda as peças já feitas.
     */
    public static Optional<Equipamento> de(ItemStack item) {
        Equipamento base = item.getItemHolder().getData(TIPO);
        Equipamento e = base;
        Optional<ParteArma.Soma> soma = ParteArma.daArma(item);
        if (soma.isPresent()) {
            ParteArma.Soma s = soma.get();
            Optional<Integer> encaixes = encaixes(base == null ? Optional.empty() : base.encaixes(), s.encaixes());
            Habilidades h = base == null ? s.habilidades() : s.habilidades().mais(base.habilidades());
            e = new Equipamento(Optional.of(s.corte()), Optional.of(s.dano()), Optional.of(s.velocidadeAtaque()), Optional.empty(), Optional.empty(), encaixes, h);
        }
        if (e == null) {
            return Optional.empty();
        }
        for (Holder<Item> material : item.getOrDefault(Componentes.REFORCOS.get(), List.<Holder<Item>>of())) {
            Reforco r = material.getData(Reforco.TIPO);
            if (r != null) {
                Optional<Reforco.Lado> lado = r.lado(item);
                if (lado.isPresent()) {
                    e = e.mais(lado.get());
                }
            }
        }
        return Optional.of(e);
    }

    /** Encaixes da arma montada (PLAN-0031): os do item mais os das partes, com o teto do codec; sem nenhum, ausente. */
    static Optional<Integer> encaixes(Optional<Integer> doItem, int dasPartes) {
        return dasPartes == 0 ? doItem : Optional.of(Math.min(16, doItem.orElse(0) + dasPartes));
    }

    /**
     * Com um lado de reforço somado. Número que o item não tem no data map continua sem (o item usa o próprio).
     * shortcut: reforço que soma num número ausente não age; dar o número ao item quando um reforço precisar.
     */
    Equipamento mais(Reforco.Lado l) {
        return new Equipamento(corte, dano.map(d -> Math.max(0, d + l.dano())),
                velocidadeAtaque.map(v -> Math.max(ParteArma.VELOCIDADE_MINIMA, v + l.velocidadeAtaque())),
                armadura.map(a -> Math.max(0, a + l.armadura())), resistencia.map(r -> Math.max(0, r + l.resistencia())),
                encaixes, habilidades.mais(l.habilidades()));
    }

    /** Nível de corte da arma; sem entrada no data map (arma de outro mod, mão vazia), 0. */
    public static int corte(ItemStack item) {
        return de(item).flatMap(Equipamento::corte).orElse(0);
    }

    /**
     * Dano e velocidade do data map no lugar dos do item (o jogador tem base 1 de dano e 4 de velocidade); na armadura,
     * {@code armadura} e {@code resistencia} no lugar das do material, no slot da peça (PLAN-0009).
     */
    public static void aoCalcularAtributos(ItemAttributeModifierEvent event) {
        de(event.getItemStack()).ifPresent(e -> aplicar(e, event));
    }

    static void aplicar(Equipamento e, ItemAttributeModifierEvent event) {
        if (event.getItemStack().getItem() instanceof ArmorItem peca) {
            // O id é o que o ArmorItem usa: substitui o modificador do material em vez de somar outro.
            ResourceLocation id = ResourceLocation.withDefaultNamespace("armor." + peca.getType().getName());
            EquipmentSlotGroup slot = EquipmentSlotGroup.bySlot(peca.getEquipmentSlot());
            e.armadura().ifPresent(a -> event.replaceModifier(Attributes.ARMOR, new AttributeModifier(id, a, AttributeModifier.Operation.ADD_VALUE), slot));
            e.resistencia().ifPresent(r -> event.replaceModifier(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(id, r, AttributeModifier.Operation.ADD_VALUE), slot));
            return;
        }
        e.dano().ifPresent(d -> event.replaceModifier(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID,
                d - Attributes.ATTACK_DAMAGE.value().getDefaultValue(), AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND));
        e.velocidadeAtaque().ifPresent(v -> event.replaceModifier(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID,
                v - Attributes.ATTACK_SPEED.value().getDefaultValue(), AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND));
    }
}
