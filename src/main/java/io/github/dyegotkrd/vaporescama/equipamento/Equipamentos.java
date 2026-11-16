package io.github.dyegotkrd.vaporescama.equipamento;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.SimpleTier;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Equipamento do mod (PLAN-0007): o chassi, base de toda arma (GDD: chassi de máquina mais parte de monstro), e a
 * lâmina de chifre, a arma de prova do M3. Corte, dano e velocidade estão no data map ({@link Equipamento}).
 */
public final class Equipamentos {
    private Equipamentos() {}

    /**
     * Só durabilidade e encantabilidade (exceção à regra 2: são fixadas no registro do item). Velocidade de mineração
     * e bônus de dano não valem para a lâmina: o dano vem do data map.
     */
    public static final Tier CHIFRE = new SimpleTier(BlockTags.INCORRECT_FOR_IRON_TOOL, 500, 6f, 0f, 14,
            () -> Ingredient.of(VaporEscama.ESCAMA_TERMICA.get()));

    public static final DeferredItem<Item> CHASSI = VaporEscama.ITENS.registerSimpleItem("chassi");
    public static final DeferredItem<SwordItem> LAMINA_DE_CHIFRE = VaporEscama.ITENS.register("lamina_de_chifre",
            () -> new SwordItem(CHIFRE, new Item.Properties()));

    /** Armas montadas (PLAN-0009): números das partes; tipo de golpe por tag (lâmina em {@code laminas}). */
    public static final DeferredItem<ArmaMontada.Lamina> LAMINA = VaporEscama.ITENS.register("lamina",
            () -> new ArmaMontada.Lamina(ArmaMontada.propriedades()));

    public static final DeferredItem<ArmaMontada.Martelo> MARTELO = VaporEscama.ITENS.register("martelo",
            () -> new ArmaMontada.Martelo(ArmaMontada.propriedades()));

    /** Carrega a classe (os campos acima registram no DeferredRegister do mod). */
    public static void iniciar() {}
}
