package io.github.dyegotkrd.vaporescama.equipamento;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.mundo.Minerios;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.SimpleTier;

/**
 * Tiers das ferramentas do mod (PLAN-0009). Só o que o registro fixa: durabilidade, velocidade de mineração,
 * encantabilidade e reparo (exceção da regra 2, como no PLAN-0007). Dano e velocidade de ataque vêm do data map.
 */
public final class TiersFerramenta {
    private TiersFerramenta() {}

    /** O que a ferramenta de oricalco não colhe: a cópia de {@code #minecraft:incorrect_for_iron_tool} (o mesmo nível). */
    public static final TagKey<Block> INCORRETO_ORICALCO = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "incorrect_for_orichalcum_tool"));

    /** Oricalco: nível do ferro, mais durável (500, contra 250) e mais rápido (7, contra 6). */
    public static final Tier ORICALCO = new SimpleTier(INCORRETO_ORICALCO, 500, 7f, 0f, 16,
            () -> Ingredient.of(Minerios.ORICALCO.tagItem("ingots")));
}
