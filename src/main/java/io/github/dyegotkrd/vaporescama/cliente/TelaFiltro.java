package io.github.dyegotkrd.vaporescama.cliente;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.logistica.MenuFiltro;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * Tela do tubo de filtro (PLAN-0027): a fileira de encaixes-fantasma, o botão do modo (item ou tag) e, no modo tag, o
 * botão da próxima tag e o nome dela. Os botões mandam {@code clickMenuButton} ao servidor.
 */
public class TelaFiltro extends AbstractContainerScreen<MenuFiltro> {
    private static final ResourceLocation PAINEL = ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "textures/gui/maquina.png");
    private static final int COMP_U = 7, COMP_V = 83, COMP_LADO = 18;
    private static final int TEXTO = 0xFFE8E4DA; // a cor do texto da TelaMaquina
    private Button modo, proxima;

    public TelaFiltro(MenuFiltro menu, Inventory inventario, Component titulo) {
        super(menu, inventario, titulo);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        modo = addRenderableWidget(Button.builder(Component.empty(), b -> clicar(MenuFiltro.MODO)).bounds(leftPos + 7, topPos + 42, 50, 18).build());
        proxima = addRenderableWidget(Button.builder(Component.literal(">"), b -> clicar(MenuFiltro.PROXIMA_TAG))
                .bounds(leftPos + 60, topPos + 42, 18, 18).build());
    }

    private void clicar(int botao) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, botao);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float parcial) {
        modo.setMessage(Component.translatable(menu.modoTag() ? "vaporescama.filtro.modo.tag" : "vaporescama.filtro.modo.item"));
        proxima.visible = menu.modoTag();
        super.render(g, mouseX, mouseY, parcial);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, TEXTO, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXTO, false);
        if (menu.modoTag()) {
            var tag = menu.tag();
            g.drawString(font, tag == null ? Component.translatable("vaporescama.filtro.sem_tag") : Component.literal("#" + tag),
                    82, 47, TEXTO, false);
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float parcial, int mouseX, int mouseY) {
        g.blit(PAINEL, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        for (int i = 0; i < io.github.dyegotkrd.vaporescama.logistica.TuboFiltroBE.ENCAIXES; i++) {
            g.blit(PAINEL, leftPos + 7 + i * 18, topPos + 19, COMP_U, COMP_V, COMP_LADO, COMP_LADO);
        }
    }
}
