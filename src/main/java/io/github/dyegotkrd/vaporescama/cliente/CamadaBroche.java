package io.github.dyegotkrd.vaporescama.cliente;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Broche da classe no peito (PLAN-0011), visível a todos: a principal com 5×5 pixels do corpo (a densidade do jogo
 * base) e a secundária, menor, logo abaixo. Preso ao {@code body} do modelo, à frente do peitoral quando há armadura
 * (o inflado da camada de fora é 1 pixel) e da camada de cima da pele quando não há. Primeira camada própria no jogador.
 */
public class CamadaBroche extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final float PX = 1 / 16f;

    public CamadaBroche(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> pai) {
        super(pai);
    }

    static void registrar(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model modelo : event.getSkins()) {
            if (event.getSkin(modelo) instanceof PlayerRenderer r) {
                r.addLayer(new CamadaBroche(r));
            }
        }
    }

    private static ResourceLocation textura(String classe) {
        return ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "textures/entity/broche/" + classe + ".png");
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int luz, AbstractClientPlayer jogador, float limbSwing,
                       float limbSwingAmount, float parcial, float idade, float yawCabeca, float pitchCabeca) {
        var c = DiarioCliente.CLASSES.get(jogador.getId());
        if (c == null || c.principal().isEmpty() || jogador.isInvisible()) {
            return;
        }
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        float z = jogador.getItemBySlot(EquipmentSlot.CHEST).isEmpty() ? -2.3f * PX : -3.1f * PX;
        quadrado(pose, buffers, luz, textura(c.principal()), -1.5f * PX, 1.5f * PX, 5 * PX, z);
        if (!c.secundaria().isEmpty()) {
            quadrado(pose, buffers, luz, textura(c.secundaria()), -0.5f * PX, 7f * PX, 3 * PX, z);
        }
        pose.popPose();
    }

    /** Quadrado virado para a frente do corpo (−z no modelo, y para baixo). */
    private static void quadrado(PoseStack pose, MultiBufferSource buffers, int luz, ResourceLocation tex, float x, float y, float lado, float z) {
        var v = buffers.getBuffer(RenderType.entityCutoutNoCull(tex));
        var p = pose.last();
        vertice(v, p, x, y, z, 0, 0, luz);
        vertice(v, p, x, y + lado, z, 0, 1, luz);
        vertice(v, p, x + lado, y + lado, z, 1, 1, luz);
        vertice(v, p, x + lado, y, z, 1, 0, luz);
    }

    private static void vertice(com.mojang.blaze3d.vertex.VertexConsumer v, PoseStack.Pose p, float x, float y, float z, float u, float tv, int luz) {
        v.addVertex(p, x, y, z).setColor(-1).setUv(u, tv).setOverlay(OverlayTexture.NO_OVERLAY).setLight(luz).setNormal(p, 0, 0, -1);
    }
}
