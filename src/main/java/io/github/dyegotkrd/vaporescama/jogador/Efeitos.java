package io.github.dyegotkrd.vaporescama.jogador;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Efeitos do mod (PLAN-0024). A duração vem de quem aplica (a teia: {@code teia_preso} no JSON da aranha). */
public final class Efeitos {
    private Efeitos() {}

    public static final DeferredRegister<MobEffect> REGISTRO = DeferredRegister.create(Registries.MOB_EFFECT, VaporEscama.MODID);

    /** Preso na teia de cabos: sem andar e sem pular; a esquiva solta ({@link Esquiva#tentar}). Mecânica, não número. */
    public static final DeferredHolder<MobEffect, MobEffect> PRESO = REGISTRO.register("preso", () -> new MobEffect(MobEffectCategory.HARMFUL, 0x6B4630) {}
            .addAttributeModifier(Attributes.MOVEMENT_SPEED, ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "effect.preso"), -1.0,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
            .addAttributeModifier(Attributes.JUMP_STRENGTH, ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "effect.preso"), -1.0,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
}
