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

    /** Barra de fôlego na pilha da direita (fome, montaria, ar), acima do que já estiver lá; só enquanto não está cheia. */
    static void camadas(net.neoforged.neoforge.client.event.RegisterGuiLayersEvent event) {
        event.registerAbove(net.neoforged.neoforge.client.gui.VanillaGuiLayers.AIR_LEVEL,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(io.github.dyegotkrd.vaporescama.VaporEscama.MODID, "folego"),
                EsquivaCliente::barra);
    }

    private static final int LARGURA = 81, ALTURA = 3; // a largura da fileira de fome do jogo base
    private static final int FUNDO = 0xA0000000, LATAO = 0xFFE0B860, VAZIO = 0xFF7A5524;

    private static void barra(net.minecraft.client.gui.GuiGraphics g, net.minecraft.client.DeltaTracker tempo) {
        var mc = Minecraft.getInstance();
        Esquiva.FolegoVisto visto = Esquiva.folegoVisto;
        if (visto == null || mc.player == null || mc.options.hideGui || mc.player.isSpectator()) {
            return;
        }
        var f = visto.estado();
        var n = new Esquiva.Numeros(0, 0, 0, f.max(), 0, f.espera(), f.regen(), 0);
        double agora = n.folego(f.valor(), visto.recebidoEm(), mc.player.level().getGameTime());
        if (agora >= f.max()) {
            return;
        }
        // rightHeight é a altura já ocupada à direita (fome, vida da montaria, bolhas de ar): a barra vai logo acima
        int x = g.guiWidth() / 2 + 10, y = g.guiHeight() - mc.gui.rightHeight + 5;
        mc.gui.rightHeight += 6;
        int cheio = (int) Math.round(LARGURA * agora / f.max());
        g.fill(x - 1, y - 1, x + LARGURA + 1, y + ALTURA + 1, FUNDO);
        g.fill(x, y, x + LARGURA, y + ALTURA, VAZIO);
        g.fill(x, y, x + cheio, y + ALTURA, LATAO);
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
