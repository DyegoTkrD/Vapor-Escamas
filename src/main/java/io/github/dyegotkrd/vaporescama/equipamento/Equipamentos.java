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

    /** Partes de oricalco (PLAN-0009): mais durabilidade e velocidade que as de ferro e madeira. */
    public static final DeferredItem<Item> CHASSI_DE_ORICALCO = VaporEscama.ITENS.registerSimpleItem("chassi_de_oricalco");
    public static final DeferredItem<Item> EMPUNHADURA_DE_ORICALCO = VaporEscama.ITENS.registerSimpleItem("empunhadura_de_oricalco");

    /** Partes com drop de mob (PLAN-0010, que fecha a Fase 8 do PLAN-0009): engrenagem do soldado, mola do cão. */
    public static final DeferredItem<Item> CHASSI_ENGRENADO = VaporEscama.ITENS.registerSimpleItem("chassi_engrenado");
    public static final DeferredItem<Item> EMPUNHADURA_DE_MOLA = VaporEscama.ITENS.registerSimpleItem("empunhadura_de_mola");

    /** Ferramentas de oricalco (PLAN-0009): receita fixa da mesa, sobre {@link TiersFerramenta#ORICALCO}. */
    public static final DeferredItem<net.minecraft.world.item.PickaxeItem> PICARETA_DE_ORICALCO = VaporEscama.ITENS.register("orichalcum_pickaxe",
            () -> new net.minecraft.world.item.PickaxeItem(TiersFerramenta.ORICALCO, new Item.Properties()));
    public static final DeferredItem<net.minecraft.world.item.AxeItem> MACHADO_DE_ORICALCO = VaporEscama.ITENS.register("orichalcum_axe",
            () -> new net.minecraft.world.item.AxeItem(TiersFerramenta.ORICALCO, new Item.Properties()));
    public static final DeferredItem<net.minecraft.world.item.ShovelItem> PA_DE_ORICALCO = VaporEscama.ITENS.register("orichalcum_shovel",
            () -> new net.minecraft.world.item.ShovelItem(TiersFerramenta.ORICALCO, new Item.Properties()));
    public static final DeferredItem<net.minecraft.world.item.HoeItem> ENXADA_DE_ORICALCO = VaporEscama.ITENS.register("orichalcum_hoe",
            () -> new net.minecraft.world.item.HoeItem(TiersFerramenta.ORICALCO, new Item.Properties()));

    /** Armadura de adamantino (PLAN-0009): durabilidade pelo fator do registro (o do ferro é 15, o do diamante 33). */
    private static final int FATOR_DURABILIDADE_ADAMANTINO = 28;
    public static final DeferredItem<net.minecraft.world.item.ArmorItem> CAPACETE_DE_ADAMANTINO = armadura("adamantine_helmet", net.minecraft.world.item.ArmorItem.Type.HELMET);
    public static final DeferredItem<net.minecraft.world.item.ArmorItem> PEITORAL_DE_ADAMANTINO = armadura("adamantine_chestplate", net.minecraft.world.item.ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<net.minecraft.world.item.ArmorItem> CALCAS_DE_ADAMANTINO = armadura("adamantine_leggings", net.minecraft.world.item.ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<net.minecraft.world.item.ArmorItem> BOTAS_DE_ADAMANTINO = armadura("adamantine_boots", net.minecraft.world.item.ArmorItem.Type.BOOTS);
    public static final java.util.List<DeferredItem<net.minecraft.world.item.ArmorItem>> ARMADURA_DE_ADAMANTINO =
            java.util.List.of(CAPACETE_DE_ADAMANTINO, PEITORAL_DE_ADAMANTINO, CALCAS_DE_ADAMANTINO, BOTAS_DE_ADAMANTINO);

    private static DeferredItem<net.minecraft.world.item.ArmorItem> armadura(String nome, net.minecraft.world.item.ArmorItem.Type tipo) {
        return armadura(nome, tipo, MateriaisArmadura.ADAMANTINO, FATOR_DURABILIDADE_ADAMANTINO);
    }

    /**
     * Armas de fogo e munição (PLAN-0032): números no data map {@code vaporescama:arma_de_fogo}. A bala de rebite é a
     * munição barata da pistola; a receita dela (rebite no triturador) entra com o rebite do PLAN-0028.
     */
    public static final DeferredItem<ArmaDeFogo> PISTOLA_DE_PEDERNEIRA = VaporEscama.ITENS.register("pistola_de_pederneira",
            () -> new ArmaDeFogo(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<ArmaDeFogo> MOSQUETE_A_VAPOR = VaporEscama.ITENS.register("mosquete_a_vapor",
            () -> new ArmaDeFogo(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> BALA_DE_PRATA_LUNAR = VaporEscama.ITENS.registerSimpleItem("bala_de_prata_lunar");
    public static final DeferredItem<Item> CARTUCHO_DE_VAPOR = VaporEscama.ITENS.registerSimpleItem("cartucho_de_vapor");
    public static final DeferredItem<Item> BALA_DE_REBITE = VaporEscama.ITENS.registerSimpleItem("bala_de_rebite");
    public static final java.util.List<DeferredItem<? extends Item>> ARMAS_DE_FOGO_E_MUNICAO =
            java.util.List.of(PISTOLA_DE_PEDERNEIRA, MOSQUETE_A_VAPOR, BALA_DE_PRATA_LUNAR, BALA_DE_REBITE, CARTUCHO_DE_VAPOR);

    private static DeferredItem<net.minecraft.world.item.ArmorItem> armadura(String nome, net.minecraft.world.item.ArmorItem.Type tipo,
            net.minecraft.core.Holder<net.minecraft.world.item.ArmorMaterial> material, int fator) {
        return VaporEscama.ITENS.register(nome, () -> new net.minecraft.world.item.ArmorItem(material, tipo,
                new Item.Properties().durability(tipo.getDurability(fator))));
    }

    // Tier 2 (PLAN-0031): arma de 5 e de 4 partes, partes, ferramentas e armadura de prata lunar.
    /** Montante: a lâmina de 5 partes (cabeça, guarda, chassi, empunhadura, pomo); golpe de lâmina pela tag. */
    public static final DeferredItem<ArmaMontada.Lamina> MONTANTE = VaporEscama.ITENS.register("montante",
            () -> new ArmaMontada.Lamina(ArmaMontada.propriedades()));
    /** Marreta: o martelo de 4 partes (cabeça, chassi, empunhadura, pomo). */
    public static final DeferredItem<ArmaMontada.Martelo> MARRETA = VaporEscama.ITENS.register("marreta",
            () -> new ArmaMontada.Martelo(ArmaMontada.propriedades()));
    public static final DeferredItem<Item> CHASSI_DE_PRATA_LUNAR = VaporEscama.ITENS.registerSimpleItem("chassi_de_prata_lunar");
    public static final DeferredItem<Item> EMPUNHADURA_DE_PRATA_LUNAR = VaporEscama.ITENS.registerSimpleItem("empunhadura_de_prata_lunar");
    public static final DeferredItem<Item> GUARDA_DE_PRATA_LUNAR = VaporEscama.ITENS.registerSimpleItem("guarda_de_prata_lunar");
    public static final DeferredItem<Item> POMO_DE_PRATA_LUNAR = VaporEscama.ITENS.registerSimpleItem("pomo_de_prata_lunar");
    public static final DeferredItem<net.minecraft.world.item.PickaxeItem> PICARETA_DE_PRATA_LUNAR = VaporEscama.ITENS.register("moon_silver_pickaxe",
            () -> new net.minecraft.world.item.PickaxeItem(TiersFerramenta.PRATA_LUNAR, new Item.Properties()));
    public static final DeferredItem<net.minecraft.world.item.AxeItem> MACHADO_DE_PRATA_LUNAR = VaporEscama.ITENS.register("moon_silver_axe",
            () -> new net.minecraft.world.item.AxeItem(TiersFerramenta.PRATA_LUNAR, new Item.Properties()));
    public static final DeferredItem<net.minecraft.world.item.ShovelItem> PA_DE_PRATA_LUNAR = VaporEscama.ITENS.register("moon_silver_shovel",
            () -> new net.minecraft.world.item.ShovelItem(TiersFerramenta.PRATA_LUNAR, new Item.Properties()));
    public static final DeferredItem<net.minecraft.world.item.HoeItem> ENXADA_DE_PRATA_LUNAR = VaporEscama.ITENS.register("moon_silver_hoe",
            () -> new net.minecraft.world.item.HoeItem(TiersFerramenta.PRATA_LUNAR, new Item.Properties()));
    /** Fator do netherite (37), como a resistência; exceção da regra 2, como o do adamantino. */
    private static final int FATOR_DURABILIDADE_PRATA_LUNAR = 37;
    public static final java.util.List<DeferredItem<net.minecraft.world.item.ArmorItem>> ARMADURA_DE_PRATA_LUNAR = java.util.List.of(
            armadura("moon_silver_helmet", net.minecraft.world.item.ArmorItem.Type.HELMET, MateriaisArmadura.PRATA_LUNAR, FATOR_DURABILIDADE_PRATA_LUNAR),
            armadura("moon_silver_chestplate", net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, MateriaisArmadura.PRATA_LUNAR, FATOR_DURABILIDADE_PRATA_LUNAR),
            armadura("moon_silver_leggings", net.minecraft.world.item.ArmorItem.Type.LEGGINGS, MateriaisArmadura.PRATA_LUNAR, FATOR_DURABILIDADE_PRATA_LUNAR),
            armadura("moon_silver_boots", net.minecraft.world.item.ArmorItem.Type.BOOTS, MateriaisArmadura.PRATA_LUNAR, FATOR_DURABILIDADE_PRATA_LUNAR));
    /** Partes de prata lunar: saem só da forja a vapor (PLAN-0041, recipe/forja/). */
    public static final java.util.List<DeferredItem<Item>> PARTES_DE_PRATA_LUNAR =
            java.util.List.of(CHASSI_DE_PRATA_LUNAR, EMPUNHADURA_DE_PRATA_LUNAR, GUARDA_DE_PRATA_LUNAR, POMO_DE_PRATA_LUNAR);
    /** Ferramentas de prata lunar, na ordem picareta, machado, pá, enxada. */
    public static final java.util.List<DeferredItem<? extends Item>> FERRAMENTAS_DE_PRATA_LUNAR =
            java.util.List.of(PICARETA_DE_PRATA_LUNAR, MACHADO_DE_PRATA_LUNAR, PA_DE_PRATA_LUNAR, ENXADA_DE_PRATA_LUNAR);
    /** Os 14 itens do tier 2 deste plano, na ordem da aba criativa. */
    public static final java.util.List<DeferredItem<? extends Item>> TIER2 = java.util.stream.Stream.of(
            java.util.List.of(MONTANTE, MARRETA), PARTES_DE_PRATA_LUNAR, FERRAMENTAS_DE_PRATA_LUNAR, ARMADURA_DE_PRATA_LUNAR)
            .<DeferredItem<? extends Item>>flatMap(java.util.List::stream).toList();

    /** Moldes da forja a vapor (PLAN-0041): não se gastam; um por compartimento, por isso não empilham. */
    public static final DeferredItem<Item> MOLDE_DE_CHASSI = molde("molde_de_chassi");
    public static final DeferredItem<Item> MOLDE_DE_EMPUNHADURA = molde("molde_de_empunhadura");
    public static final DeferredItem<Item> MOLDE_DE_GUARDA = molde("molde_de_guarda");
    public static final DeferredItem<Item> MOLDE_DE_POMO = molde("molde_de_pomo");
    public static final java.util.List<DeferredItem<Item>> MOLDES = java.util.List.of(MOLDE_DE_CHASSI, MOLDE_DE_EMPUNHADURA, MOLDE_DE_GUARDA, MOLDE_DE_POMO);

    private static DeferredItem<Item> molde(String nome) {
        return VaporEscama.ITENS.registerSimpleItem(nome, new Item.Properties().stacksTo(1));
    }

    /** Carrega a classe (os campos acima registram no DeferredRegister do mod). */
    public static void iniciar() {}
}
