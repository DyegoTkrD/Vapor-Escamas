package io.github.dyegotkrd.vaporescama.cliente;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.entidade.Caldrax;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/** Caldrax com brilho (caldrax_glowmask.png), rachaduras por estágio e toco no lugar da parte quebrada. */
public class RenderizadorCaldrax extends GeoEntityRenderer<Caldrax> {
    public RenderizadorCaldrax(EntityRendererProvider.Context ctx) {
        super(ctx, new DefaultedEntityGeoModel<Caldrax>(VaporEscama.CALDRAX.getId()) {
            @Override
            public void setCustomAnimations(Caldrax c, long id, AnimationState<Caldrax> estado) {
                super.setCustomAnimations(c, id, estado);
                boolean chifre = c.estagio("chifre") == Caldrax.QUEBRADA;
                boolean cauda = c.estagio("cauda") == Caldrax.QUEBRADA;
                getBone("chifre").ifPresent(o -> o.setHidden(chifre));
                getBone("chifre_toco").ifPresent(o -> o.setHidden(!chifre));
                getBone("cauda_meio").ifPresent(o -> o.setHidden(cauda));
                getBone("cauda_toco").ifPresent(o -> o.setHidden(!cauda));
            }
        });
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        addRenderLayer(new Rachadura(this, "chifre"));
        addRenderLayer(new Rachadura(this, "cauda"));
        shadowRadius = 1.5f;
    }

    /** Sem o giro de lado do jogo base ao morrer: quem faz a queda é a animação death. */
    @Override
    protected float getDeathMaxRotation(Caldrax c) {
        return 0;
    }

    /** Camada transparente com as rachaduras do estágio atual da parte (tools/arte: caldrax_<parte>_rachado<N>.png). */
    private static final class Rachadura extends GeoRenderLayer<Caldrax> {
        private final ResourceLocation[] texturas;
        private final String parte;

        Rachadura(GeoRenderer<Caldrax> renderizador, String parte) {
            super(renderizador);
            this.parte = parte;
            this.texturas = new ResourceLocation[]{
                    ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "textures/entity/caldrax_" + parte + "_rachado1.png"),
                    ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "textures/entity/caldrax_" + parte + "_rachado2.png")};
        }

        @Override
        public void render(PoseStack pilha, Caldrax c, BakedGeoModel modelo, RenderType tipo, MultiBufferSource buffers,
                           VertexConsumer vertices, float parcial, int luz, int sobreposicao) {
            int estagio = c.estagio(parte);
            if (estagio <= 0 || estagio == Caldrax.QUEBRADA) {
                return;
            }
            RenderType rt = RenderType.entityCutoutNoCull(texturas[Math.min(estagio, texturas.length) - 1]);
            getRenderer().reRender(modelo, pilha, buffers, c, rt, buffers.getBuffer(rt), parcial, luz, sobreposicao, 0xFFFFFFFF);
        }
    }
}
