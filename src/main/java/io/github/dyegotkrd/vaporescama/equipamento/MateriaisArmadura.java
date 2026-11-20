package io.github.dyegotkrd.vaporescama.equipamento;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.mundo.Minerios;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.List;

/**
 * Materiais de armadura do mod (PLAN-0009). Só o que o registro fixa: encantabilidade, som, reparo e a camada desenhada
 * (exceção da regra 2). Defesa e resistência ficam zeradas aqui e vêm do data map {@code equipamento} ({@link Equipamento#aplicar}).
 */
public final class MateriaisArmadura {
    private MateriaisArmadura() {}

    public static final DeferredRegister<ArmorMaterial> REGISTRO = DeferredRegister.create(Registries.ARMOR_MATERIAL, VaporEscama.MODID);

    /** Adamantino: camada em {@code textures/models/armor/adamantine_layer_1.png} e {@code _layer_2.png}. */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> ADAMANTINO = REGISTRO.register("adamantine", () -> new ArmorMaterial(
            new EnumMap<>(ArmorItem.Type.class), 12, SoundEvents.ARMOR_EQUIP_IRON,
            () -> Ingredient.of(Minerios.ADAMANTINO.tagItem("ingots")),
            List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "adamantine"))), 0f, 0f));

    /** Prata lunar (PLAN-0031): camada em {@code textures/models/armor/moon_silver_layer_1.png} e {@code _layer_2.png}. */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> PRATA_LUNAR = REGISTRO.register("moon_silver", () -> new ArmorMaterial(
            new EnumMap<>(ArmorItem.Type.class), 15, SoundEvents.ARMOR_EQUIP_IRON,
            () -> Ingredient.of(Minerios.PRATA_LUNAR.tagItem("ingots")),
            List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "moon_silver"))), 0f, 0f));
}
