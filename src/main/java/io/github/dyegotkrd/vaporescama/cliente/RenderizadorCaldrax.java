package io.github.dyegotkrd.vaporescama.cliente;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.entidade.Caldrax;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Caldrax com brilho das placas e olhos (caldrax_glowmask.png). Tocos escondidos até a parte quebrar (PLAN-0003). */
public class RenderizadorCaldrax extends GeoEntityRenderer<Caldrax> {
    public RenderizadorCaldrax(EntityRendererProvider.Context ctx) {
        super(ctx, new DefaultedEntityGeoModel<Caldrax>(VaporEscama.CALDRAX.getId()) {
            @Override
            public void setCustomAnimations(Caldrax animavel, long id, software.bernie.geckolib.animation.AnimationState<Caldrax> estado) {
                super.setCustomAnimations(animavel, id, estado);
                getBone("chifre_toco").ifPresent(osso -> osso.setHidden(true));
                getBone("cauda_toco").ifPresent(osso -> osso.setHidden(true));
            }
        });
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        shadowRadius = 1.5f;
    }
}
