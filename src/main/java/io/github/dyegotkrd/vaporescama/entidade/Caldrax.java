package io.github.dyegotkrd.vaporescama.entidade;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;

/**
 * Peça de prova do estilo (PLAN-0002): só modelo e animação, sem IA. A luta é do PLAN-0003.
 * Animações disparáveis pelo comando de depuração {@code /vaporescama caldrax <animação>}.
 */
public class Caldrax extends Mob implements GeoEntity {
    public static final String ID = "caldrax";
    public static final String CONTROLADOR = "principal";
    public static final List<String> DISPARAVEIS = List.of("telegraph.investida");

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public Caldrax(EntityType<? extends Caldrax> tipo, Level nivel) {
        super(tipo, nivel);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder atributos() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 200.0);
    }

    @Override
    public boolean removeWhenFarAway(double distancia) {
        return false;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controladores) {
        var controlador = new AnimationController<>(this, CONTROLADOR, 4, estado -> estado.setAndContinue(IDLE));
        for (String nome : DISPARAVEIS) {
            controlador.triggerableAnim(nome, RawAnimation.begin().thenPlay(nome));
        }
        controladores.add(controlador);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
