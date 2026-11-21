package io.github.dyegotkrd.vaporescama.cliente;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.entidade.Monstro;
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

import java.util.List;

/**
 * Mob do mod (PLAN-0010): modelo, textura e animações por id, brilho ({@code <id>_glowmask.png}) e, para cada parte
 * quebrável, as rachaduras por estágio ({@code <id>_<parte>_rachado<N>.png}) e o osso {@code <parte>} trocado por
 * {@code <parte>_toco} quando quebra. Vale para os chefões também (PLAN-0024): o osso inteiro pode ter outro nome
 * ({@code ossos}: a cauda do Caldrax é {@code cauda_meio}).
 */
public class RenderizadorMonstro<T extends Monstro> extends GeoEntityRenderer<T> {
    public RenderizadorMonstro(EntityRendererProvider.Context ctx, ResourceLocation id, List<String> partes, float sombra) {
        this(ctx, id, partes, java.util.Map.of(), sombra);
    }

    /** {@code ossos}: parte → osso inteiro, quando não é o nome da parte. */
    public RenderizadorMonstro(EntityRendererProvider.Context ctx, ResourceLocation id, List<String> partes,
                               java.util.Map<String, String> ossos, float sombra) {
        super(ctx, new DefaultedEntityGeoModel<T>(id) {
            @Override
            public void setCustomAnimations(T m, long instancia, AnimationState<T> estado) {
                super.setCustomAnimations(m, instancia, estado);
                for (String parte : partes) {
                    boolean quebrada = m.estagio(parte) == Monstro.QUEBRADA;
                    getBone(ossos.getOrDefault(parte, parte)).ifPresent(o -> o.setHidden(quebrada));
                    getBone(parte + "_toco").ifPresent(o -> o.setHidden(!quebrada));
                }
                if (m instanceof io.github.dyegotkrd.vaporescama.entidade.Leviata l) {
                    // PLAN-0034: o corpo curva pela trilha da cabeça. Junta curvaN sem animação, girada em valor absoluto a cada
                    // quadro; Y da GeckoLib é o do arquivo com sinal trocado, e Y positivo do arquivo vira a frente para a direita.
                    float[] curvas = l.curvas();
                    for (int i = 0; i < curvas.length; i++) {
                        float rad = -curvas[i] * net.minecraft.util.Mth.DEG_TO_RAD;
                        getBone("curva" + (i + 1)).ifPresent(o -> o.setRotY(rad));
                    }
                }
            }
        });
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        partes.forEach(p -> addRenderLayer(new Rachadura<>(this, id.getPath(), p)));
        shadowRadius = sombra;
    }

    /**
     * Invisível para quem olha, nada se desenha: a GeckoLib pula o corpo, mas as camadas (brilho, rachadura) desenhariam a
     * Toupeira enterrada (PLAN-0036).
     */
    @Override
    public void render(T m, float yaw, float parcial, PoseStack pilha, MultiBufferSource buffers, int luz) {
        if (!m.isInvisibleTo(net.minecraft.client.Minecraft.getInstance().player)) {
            super.render(m, yaw, parcial, pilha, buffers, luz);
        }
    }

    /** Sem o giro de lado do jogo base ao morrer: quem faz a queda é a animação death. */
    @Override
    protected float getDeathMaxRotation(T m) {
        return 0;
    }

    private static final class Rachadura<T extends Monstro> extends GeoRenderLayer<T> {
        private final ResourceLocation[] texturas;
        private final String parte;

        Rachadura(GeoRenderer<T> renderizador, String id, String parte) {
            super(renderizador);
            this.parte = parte;
            this.texturas = new ResourceLocation[]{
                    ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "textures/entity/" + id + "_" + parte + "_rachado1.png"),
                    ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "textures/entity/" + id + "_" + parte + "_rachado2.png")};
        }

        @Override
        public void render(PoseStack pilha, T m, BakedGeoModel modelo, RenderType tipo, MultiBufferSource buffers,
                           VertexConsumer vertices, float parcial, int luz, int sobreposicao) {
            int estagio = m.estagio(parte);
            if (estagio <= 0 || estagio == Monstro.QUEBRADA) {
                return;
            }
            RenderType rt = RenderType.entityCutoutNoCull(texturas[Math.min(estagio, texturas.length) - 1]);
            getRenderer().reRender(modelo, pilha, buffers, m, rt, buffers.getBuffer(rt), parcial, luz, sobreposicao, 0xFFFFFFFF);
        }
    }
}
