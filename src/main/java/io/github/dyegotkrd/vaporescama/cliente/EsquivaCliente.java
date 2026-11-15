package io.github.dyegotkrd.vaporescama.cliente;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.dyegotkrd.vaporescama.jogador.Esquiva;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Tecla da esquiva e a inclinação de câmera que é a animação dela. Quem decide se esquivou é o servidor. */
public final class EsquivaCliente {
    private EsquivaCliente() {}

    static final KeyMapping TECLA = new KeyMapping("key.vaporescama.esquiva", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_LEFT_ALT, "key.categories.vaporescama");
    private static final int DURACAO_INCLINACAO = 6; // visual só; a invulnerabilidade vem do JSON no servidor

    private static int inclinacao;
    private static float lado;

    static void teclas(RegisterKeyMappingsEvent event) {
        event.register(TECLA);
    }

    static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (inclinacao > 0) {
            inclinacao--;
        }
        while (TECLA.consumeClick()) {
            if (mc.player == null || mc.screen != null) {
                continue;
            }
            float frente = mc.player.input.forwardImpulse, esq = mc.player.input.leftImpulse;
            float yaw = mc.player.getYRot() * Mth.DEG_TO_RAD;
            float sen = Mth.sin(yaw), cos = Mth.cos(yaw);
            // mesma conta do jogo base para virar a entrada em direção no mundo
            PacketDistributor.sendToServer(new Esquiva.Pedido(esq * cos - frente * sen, frente * cos + esq * sen));
            inclinacao = DURACAO_INCLINACAO;
            lado = esq == 0 ? 0 : -Math.signum(esq);
        }
    }

    static void camera(ViewportEvent.ComputeCameraAngles event) {
        if (inclinacao > 0) {
            float t = (inclinacao - (float) event.getPartialTick()) / DURACAO_INCLINACAO;
            event.setRoll(event.getRoll() + lado * 8f * Mth.sin(Math.max(t, 0) * Mth.PI));
        }
    }
}
