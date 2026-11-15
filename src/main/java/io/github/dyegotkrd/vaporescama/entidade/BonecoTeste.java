package io.github.dyegotkrd.vaporescama.entidade;

import net.minecraft.world.damagesource.DamageSource;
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

/** Entidade de teste do M0: prova GeckoLib no cliente e animação disparada pelo servidor. */
public class BonecoTeste extends Mob implements GeoEntity {
    public static final String ID = "boneco_teste";
    public static final String CONTROLADOR = "principal";
    public static final String ANIM_DANO = "dano";

    private static final RawAnimation GIRAR = RawAnimation.begin().thenLoop("girar");
    private static final RawAnimation DANO = RawAnimation.begin().thenPlay("dano");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    // A GeckoLib não guarda estado no servidor ao disparar; isto é o que o GameTest consegue observar.
    private String ultimaDisparada;

    public BonecoTeste(EntityType<? extends BonecoTeste> tipo, Level nivel) {
        super(tipo, nivel);
    }

    public static AttributeSupplier.Builder atributos() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0);
    }

    @Override
    public boolean removeWhenFarAway(double distancia) {
        return false;
    }

    @Override
    public boolean hurt(DamageSource fonte, float dano) {
        boolean ferido = super.hurt(fonte, dano);
        // O servidor decide e manda tocar; o cliente só mostra (Arquitetura, invariante 1).
        if (ferido && !level().isClientSide()) {
            triggerAnim(CONTROLADOR, ANIM_DANO);
        }
        return ferido;
    }

    @Override
    public void triggerAnim(String controlador, String animacao) {
        GeoEntity.super.triggerAnim(controlador, animacao);
        ultimaDisparada = animacao;
    }

    public String ultimaDisparada() {
        return ultimaDisparada;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controladores) {
        controladores.add(new AnimationController<>(this, CONTROLADOR, 0, estado -> estado.setAndContinue(GIRAR))
                .triggerableAnim(ANIM_DANO, DANO));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
