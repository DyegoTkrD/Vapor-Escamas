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
        return VaporEscama.ITENS.register(nome, () -> new net.minecraft.world.item.ArmorItem(MateriaisArmadura.ADAMANTINO, tipo,
                new Item.Properties().durability(tipo.getDurability(FATOR_DURABILIDADE_ADAMANTINO))));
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

    /** Carrega a classe (os campos acima registram no DeferredRegister do mod). */
    public static void iniciar() {}
}
