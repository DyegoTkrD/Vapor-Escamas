package io.github.dyegotkrd.vaporescama.cliente;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.maquina.MenuMaquina;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import static io.github.dyegotkrd.vaporescama.maquina.MenuMaquina.*;

/**
 * Tela das máquinas (Estilo Visual, "GUI"): painel de ferro com moldura de latão, pressão em manômetro de ponteiro,
 * calor em coluna de termômetro, progresso em barra, FE em coluna. Partes que mudam são desenhadas aqui.
 */
public class TelaMaquina extends AbstractContainerScreen<MenuMaquina> {
    private static final ResourceLocation PAINEL = ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "textures/gui/maquina.png");
    private static final int FUL = 0xFF1C1A19, VIDRO = 0xFFE8E4DA, LATAO = 0xFFB8893A, LATAO_S = 0xFF7A5524,
            MORNO = 0xFFC23A0E, QUENTE = 0xFFFF7A1A, INCAND = 0xFFFFD27A, ELETRICO = 0xFF5CC8FF, TEXTO = 0xFFE8E4DA;

    public TelaMaquina(MenuMaquina menu, Inventory inventario, Component titulo) {
        super(menu, inventario, titulo);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = imageHeight - 94;
        titleLabelX = 8;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float parcial) {
        super.render(g, mouseX, mouseY, parcial);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, TEXTO, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXTO, false);
        g.drawString(font, String.format("%.1f", menu.numero(PRESSAO) / 100.0), 13, 66, TEXTO, false);
    }

    @Override
    protected void renderBg(GuiGraphics g, float parcial, int mouseX, int mouseY) {
        int x0 = leftPos, y0 = topPos;
        g.blit(PAINEL, x0, y0, 0, 0, imageWidth, imageHeight);
        for (Slot s : compartimentos()) {
            compartimento(g, x0 + s.x - 1, y0 + s.y - 1);
        }
        manometro(g, x0 + 26, y0 + 40, 12);
        switch (menu.tipo) {
            case CALDEIRA -> {
                termometro(g, x0 + 150, y0 + 16, menu.numero(CALOR), menu.numero(CALOR_MAX));
                chama(g, x0 + 81, y0 + 36, menu.numero(COMBUSTIVEL) > 0);
            }
            case TRITURADOR -> barra(g, x0 + 78, y0 + 39, 34, 8, menu.numero(PROGRESSO), menu.numero(DURACAO), QUENTE);
            case CONVERSOR -> coluna(g, x0 + 120, y0 + 16, 14, 56, menu.numero(FE), menu.numero(FE_MAX), ELETRICO);
        }
    }

    private record Slot(int x, int y) {}

    private java.util.List<Slot> compartimentos() {
        int n = switch (menu.tipo) { case CALDEIRA -> 1; case TRITURADOR -> 2; case CONVERSOR -> 0; };
        java.util.List<Slot> s = new java.util.ArrayList<>();
        for (int i = 0; i < n; i++) {
            s.add(new Slot(menu.slots.get(i).x, menu.slots.get(i).y));
        }
        return s;
    }

    private static void compartimento(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFF5C6068);
        g.fill(x, y, x + 17, y + 17, FUL);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF2C2F34);
    }

    /** Mostrador com zona vermelha acima da máxima; o ponteiro vai de 0 ao estouro em 240 graus. */
    private void manometro(GuiGraphics g, int cx, int cy, int r) {
        for (int dy = -r - 1; dy <= r + 1; dy++) {
            int meia = (int) Math.floor(Math.sqrt(Math.max(0, (r + 1) * (r + 1) - dy * dy)));
            g.fill(cx - meia, cy + dy, cx + meia + 1, cy + dy + 1, LATAO_S);
            int dentro = (int) Math.floor(Math.sqrt(Math.max(0, r * r - dy * dy)));
            if (Math.abs(dy) <= r) {
                g.fill(cx - dentro, cy + dy, cx + dentro + 1, cy + dy + 1, VIDRO);
            }
        }
        double estouro = Math.max(1, menu.numero(ESTOURO));
        for (double v = menu.numero(MAXIMA); v <= estouro; v += estouro / 60) {
            ponto(g, cx, cy, angulo(v / estouro), r - 1, MORNO);
        }
        double frac = Math.min(1, menu.numero(PRESSAO) / estouro);
        int corPonteiro = menu.numero(PRESSAO) > menu.numero(MAXIMA) ? MORNO : FUL;
        for (int t = 0; t < r - 2; t++) {
            ponto(g, cx, cy, angulo(frac), t, corPonteiro);
        }
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, LATAO);
    }

    private static double angulo(double frac) {
        return Math.toRadians(210 - 240 * frac);
    }

    private static void ponto(GuiGraphics g, int cx, int cy, double ang, int raio, int cor) {
        int x = cx + (int) Math.round(Math.cos(ang) * raio);
        int y = cy - (int) Math.round(Math.sin(ang) * raio);
        g.fill(x, y, x + 1, y + 1, cor);
    }

    private static void termometro(GuiGraphics g, int x, int y, int calor, int maximo) {
        int altura = 50;
        g.fill(x - 1, y - 1, x + 7, y + altura + 1, LATAO_S);
        g.fill(x, y, x + 6, y + altura, FUL);
        int cheio = maximo > 0 ? altura * Math.min(calor, maximo) / maximo : 0;
        int cor = cheio > altura * 2 / 3 ? INCAND : cheio > altura / 3 ? QUENTE : MORNO;
        g.fill(x + 1, y + altura - cheio, x + 5, y + altura, cor);
        g.fill(x - 2, y + altura, x + 8, y + altura + 7, LATAO_S);
        g.fill(x - 1, y + altura + 1, x + 7, y + altura + 6, cheio > 0 ? cor : FUL);
    }

    private static void chama(GuiGraphics g, int x, int y, boolean acesa) {
        int[] largura = {2, 4, 6, 8, 8, 10, 10, 12, 12, 12};
        for (int i = 0; i < largura.length; i++) {
            int w = largura[i];
            g.fill(x + 7 - w / 2, y + i, x + 7 + w / 2, y + i + 1, acesa ? (i < 4 ? INCAND : QUENTE) : 0xFF3A3D42);
        }
    }

    private static void barra(GuiGraphics g, int x, int y, int w, int h, int valor, int maximo, int cor) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, LATAO_S);
        g.fill(x, y, x + w, y + h, FUL);
        int cheio = maximo > 0 ? w * Math.min(valor, maximo) / maximo : 0;
        g.fill(x, y, x + cheio, y + h, cor);
    }

    private static void coluna(GuiGraphics g, int x, int y, int w, int h, int valor, int maximo, int cor) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, LATAO_S);
        g.fill(x, y, x + w, y + h, FUL);
        int cheio = maximo > 0 ? h * Math.min(valor, maximo) / maximo : 0;
        g.fill(x, y + h - cheio, x + w, y + h, cor);
    }
}
