package io.github.dyegotkrd.vaporescama.cliente;

import io.github.dyegotkrd.vaporescama.entidade.Montaria;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Montaria (PLAN-0037): modelo, textura e animações por id. Irmão do {@link RenderizadorMonstro}, que lê o estágio das
 * partes de um {@code Monstro} e não serve aqui. O assento é o {@code passengerAttachments} do tipo.
 */
public class RenderizadorMontaria<T extends Montaria> extends GeoEntityRenderer<T> {
    public RenderizadorMontaria(EntityRendererProvider.Context ctx, ResourceLocation id, float sombra) {
        super(ctx, new DefaultedEntityGeoModel<>(id));
        addRenderLayer(new software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer<>(this)); // olhos e fornalha ({@code <id>_glowmask.png})
        shadowRadius = sombra;
    }

    /** Sem o giro de lado do jogo base ao morrer: ela some e vira o item na hora. */
    @Override
    protected float getDeathMaxRotation(T m) {
        return 0;
    }
}
