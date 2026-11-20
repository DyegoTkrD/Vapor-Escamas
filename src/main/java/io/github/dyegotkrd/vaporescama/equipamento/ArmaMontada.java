package io.github.dyegotkrd.vaporescama.equipamento;

import io.github.dyegotkrd.vaporescama.mundo.Minerios;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.SimpleTier;
import net.neoforged.neoforge.common.Tags;

import java.util.stream.Stream;

/**
 * Armas montadas por partes (PLAN-0009): a lâmina e o martelo. Os números vêm das partes ({@link Equipamento#de});
 * aqui fica o que o registro do item fixa e a durabilidade, que o jogo lê por {@link Item#getMaxDamage(ItemStack)}.
 * Reparo na grade bloqueado ({@code setNoRepair}): a receita de reparo do jogo base cria um item novo, sem as partes.
 * Na bigorna a pilha é a mesma e as partes ficam; o que repara é o {@code reparo} do chassi no data map (PLAN-0031).
 */
public final class ArmaMontada {
    private ArmaMontada() {}

    /**
     * Durabilidade só para a arma sem o componente {@code partes} (dado corrompido); com partes vale a soma delas.
     * Encantabilidade: fixada no registro (exceção da regra 2, como no PLAN-0007). O ingrediente de reparo daqui não
     * decide mais: {@link #reparaCom} lê o chassi (PLAN-0031).
     */
    public static final Tier TIER = new SimpleTier(BlockTags.INCORRECT_FOR_IRON_TOOL, 100, 6f, 0f, 14,
            () -> Ingredient.fromValues(Stream.of(new Ingredient.TagValue(Tags.Items.INGOTS_IRON),
                    new Ingredient.TagValue(Minerios.ORICALCO.tagItem("ingots")))));

    public static Item.Properties propriedades() {
        return new Item.Properties().setNoRepair();
    }

    /** Soma das partes; sem o componente ou com partes inválidas, a do registro. */
    static int durabilidade(ItemStack pilha, int doRegistro) {
        return ParteArma.daArma(pilha).map(ParteArma.Soma::durabilidade).orElse(doRegistro);
    }

    /**
     * Se {@code material} repara a arma na bigorna (PLAN-0031): o {@code reparo} de alguma parte (só o chassi o tem).
     * Sem partes válidas, nada repara.
     */
    static boolean reparaCom(ItemStack pilha, ItemStack material) {
        if (ParteArma.daArma(pilha).isEmpty()) {
            return false;
        }
        return pilha.getOrDefault(Componentes.PARTES.get(), java.util.List.<net.minecraft.core.Holder<Item>>of()).stream()
                .map(h -> h.getData(ParteArma.TIPO)).filter(java.util.Objects::nonNull)
                .anyMatch(p -> p.reparo().map(r -> r.test(material)).orElse(false));
    }

    /** Lâmina montada: espada (golpe em varredura, encantamentos de espada). */
    public static class Lamina extends SwordItem {
        public Lamina(Item.Properties propriedades) {
            super(TIER, propriedades);
        }

        @Override
        public int getMaxDamage(ItemStack pilha) {
            return durabilidade(pilha, super.getMaxDamage(pilha));
        }

        @Override
        public boolean isValidRepairItem(ItemStack pilha, ItemStack material) {
            return reparaCom(pilha, material);
        }
    }

    /** Martelo montado: item próprio, sem o golpe de queda da maça. Gasta durabilidade a cada golpe, como a espada. */
    public static class Martelo extends TieredItem {
        public Martelo(Item.Properties propriedades) {
            super(TIER, propriedades);
        }

        @Override
        public int getMaxDamage(ItemStack pilha) {
            return durabilidade(pilha, super.getMaxDamage(pilha));
        }

        @Override
        public boolean isValidRepairItem(ItemStack pilha, ItemStack material) {
            return reparaCom(pilha, material);
        }

        @Override
        public boolean hurtEnemy(ItemStack pilha, LivingEntity alvo, LivingEntity atacante) {
            return true;
        }

        @Override
        public void postHurtEnemy(ItemStack pilha, LivingEntity alvo, LivingEntity atacante) {
            pilha.hurtAndBreak(1, atacante, EquipmentSlot.MAINHAND);
        }
    }
}
