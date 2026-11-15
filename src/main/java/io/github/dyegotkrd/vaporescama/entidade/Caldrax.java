package io.github.dyegotkrd.vaporescama.entidade;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.Animation;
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
    /** Toda animação além do idle: a luta (PLAN-0003) dispara estas; o comando de depuração também. */
    public static final List<String> DISPARAVEIS = List.of("walk",
            "telegraph.investida", "attack.investida", "recover.investida",
            "telegraph.cauda", "attack.cauda", "recover.cauda",
            "telegraph.jato", "attack.jato", "recover.jato",
            "telegraph.superaquecimento", "attack.superaquecimento",
            "stagger", "break.chifre", "break.cauda", "death");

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

    /** O modelo (cerca de 5 blocos de comprimento e de envergadura) passa da caixa de 3: sem isto, asa e cauda somem na borda da tela. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(2.0, 1.0, 2.0);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controladores) {
        var controlador = new AnimationController<>(this, CONTROLADOR, 4, estado -> estado.setAndContinue(IDLE));
        for (String nome : DISPARAVEIS) {
            // DEFAULT: vale o "loop" do .animation.json (walk repete, death segura); fonte única do tipo de loop.
            controlador.triggerableAnim(nome, RawAnimation.begin().then(nome, Animation.LoopType.DEFAULT));
        }
        controladores.add(controlador);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
