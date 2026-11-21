package io.github.dyegotkrd.vaporescama.cliente;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.maquina.ManometroBlock;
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
    /** Compartimento já desenhado no painel (o primeiro do inventário, {@code tools/arte/modelos/painel.py}). */
    private static final int COMP_U = 7, COMP_V = 83, COMP_LADO = 18;
    // Cores de tools/arte/materiais.py, a mesma paleta das texturas.
    private static final int FUL = 0xFF1C1A19;      // FULIGEM
    private static final int VIDRO = 0xFFE8E4DA;    // RAMPAS["vapor"][0]
    private static final int TEXTO = VIDRO;
    private static final int LATAO = 0xFFB8893A;    // RAMPAS["latao"][1]
    private static final int LATAO_S = 0xFF7A5524;  // RAMPAS["latao"][2]
    private static final int FERRO = 0xFF3A3D42;    // RAMPAS["ferro"][1]
    private static final int MORNO = 0xFFC23A0E;    // BRASA[0]
    private static final int QUENTE = 0xFFFF7A1A;   // BRASA[1]
    private static final int INCAND = 0xFFFFD27A;   // BRASA[2]
    private static final int ELETRICO = 0xFF5CC8FF; // bobina do conversor funcionando (modelos/blocos_vapor.py)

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
        // Número só para o Engenheiro dono com manometro_exato (PLAN-0011, pergunta 7); os outros recebem só a faixa.
        g.drawString(font, exato() ? Component.literal(String.format("%.1f", menu.numero(PRESSAO) / 100.0))
                : Component.translatable("vaporescama.tela.faixa." + faixa().name().toLowerCase(java.util.Locale.ROOT)), 13, 66, TEXTO, false);
        // Quantidade da coluna em texto, à esquerda dela (pedido do Dyego): calor na caldeira, FE no conversor.
        switch (menu.tipo) {
            case CALDEIRA -> aDireita(g, menu.numero(CALOR) + "/" + menu.numero(CALOR_MAX), 146, 66);
            case CONVERSOR -> aDireita(g, menu.numero(FE) + "/" + menu.numero(FE_MAX), 117, 66);
            case LAVADORA -> aDireita(g, menu.numero(FLUIDO) + "/" + menu.numero(FLUIDO_MAX) + " mB", 143, 66);
            // A bancada com tanque (PLAN-0030): a coluna fica à direita das saídas.
            case BANCADA -> {
                if (menu.numero(FLUIDO_MAX) > 0) {
                    aDireita(g, menu.numero(FLUIDO) + "/" + menu.numero(FLUIDO_MAX) + " mB", 143, 74);
                }
            }
            default -> {}
        }
    }

    private void aDireita(GuiGraphics g, String texto, int fim, int y) {
        g.drawString(font, texto, fim - font.width(texto), y, TEXTO, false);
    }

    @Override
    protected void renderBg(GuiGraphics g, float parcial, int mouseX, int mouseY) {
        int x0 = leftPos, y0 = topPos;
        g.blit(PAINEL, x0, y0, 0, 0, imageWidth, imageHeight);
        for (Compartimento c : menu.tipo.slots) {
            g.blit(PAINEL, x0 + c.x() - 1, y0 + c.y() - 1, COMP_U, COMP_V, COMP_LADO, COMP_LADO);
        }
        manometro(g, x0 + 26, y0 + 40, 12);
        switch (menu.tipo) {
            case CALDEIRA -> {
                termometro(g, x0 + 150, y0 + 16, menu.numero(CALOR), menu.numero(CALOR_MAX));
                chama(g, x0 + 81, y0 + 36, menu.numero(COMBUSTIVEL) > 0);
            }
            case TRITURADOR, FORNALHA, AJUSTE, FORJA -> barra(g, x0 + 78, y0 + 39, 34, 8, menu.numero(PROGRESSO), menu.numero(DURACAO), QUENTE);
            case BANCADA -> {
                barra(g, x0 + 78, y0 + 39, 34, 8, menu.numero(PROGRESSO), menu.numero(DURACAO), QUENTE);
                if (menu.numero(FLUIDO_MAX) > 0) {
                    coluna(g, x0 + 150, y0 + 16, 12, 56, menu.numero(FLUIDO), menu.numero(FLUIDO_MAX), corDoFluido(menu.numero(FLUIDO_ID)));
                }
            }
            case MONTADORA -> barra(g, x0 + 78, y0 + 48, 34, 8, menu.numero(PROGRESSO), menu.numero(DURACAO), QUENTE);
            case CONVERSOR -> coluna(g, x0 + 120, y0 + 16, 14, 56, menu.numero(FE), menu.numero(FE_MAX), ELETRICO);
            case LAVADORA -> {
                barra(g, x0 + 78, y0 + 39, 34, 8, menu.numero(PROGRESSO), menu.numero(DURACAO), QUENTE);
                coluna(g, x0 + 148, y0 + 16, 12, 56, menu.numero(FLUIDO), menu.numero(FLUIDO_MAX), corDoFluido(menu.numero(FLUIDO_ID)));
            }
        }
    }

    /**
     * Mostrador com zona vermelha acima da máxima e marca de latão na mínima (abaixo dela a máquina para);
     * o ponteiro vai de 0 ao estouro em 240 graus.
     */
    private void manometro(GuiGraphics g, int cx, int cy, int r) {
        for (int dy = -r - 1; dy <= r + 1; dy++) {
            int meia = (int) Math.floor(Math.sqrt(Math.max(0, (r + 1) * (r + 1) - dy * dy)));
            g.fill(cx - meia, cy + dy, cx + meia + 1, cy + dy + 1, LATAO_S);
            int dentro = (int) Math.floor(Math.sqrt(Math.max(0, r * r - dy * dy)));
            if (Math.abs(dy) <= r) {
                g.fill(cx - dentro, cy + dy, cx + dentro + 1, cy + dy + 1, VIDRO);
            }
        }
        // Sem o número, a escala é fixa em terços (mínima 1, máxima 2, estouro 3) e o ponteiro fica no meio da faixa.
        boolean exato = exato();
        double estouro = exato ? Math.max(1, menu.numero(ESTOURO)) : 3, minima = exato ? menu.numero(MINIMA) : 1,
                maxima = exato ? menu.numero(MAXIMA) : 2, pressao = exato ? menu.numero(PRESSAO) : faixa().ordinal() + 0.5;
        for (double v = maxima; v <= estouro; v += estouro / 60) {
            ponto(g, cx, cy, angulo(v / estouro), r - 1, MORNO);
        }
        if (minima > 0) {
            for (int t = r - 4; t < r; t++) {
                ponto(g, cx, cy, angulo(minima / estouro), t, LATAO_S);
            }
        }
        double frac = Math.min(1, pressao / estouro);
        int corPonteiro = pressao > maxima ? MORNO : FUL;
        for (int t = 0; t < r - 2; t++) {
            ponto(g, cx, cy, angulo(frac), t, corPonteiro);
        }
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, LATAO);
    }

    /** Cor do fluido pelo id do registro (PLAN-0026): a tinta do tipo de fluido, opaca. */
    private static int corDoFluido(int id) {
        var fluido = net.minecraft.core.registries.BuiltInRegistries.FLUID.byId(id);
        return 0xFF000000 | net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions.of(fluido).getTintColor();
    }

    private boolean exato() {
        return menu.numero(NUMERO) == 1;
    }

    /** Sem o número, o servidor manda em {@code PRESSAO} só a faixa (PLAN-0011, rodada 1). */
    private ManometroBlock.Faixa faixa() {
        var faixas = ManometroBlock.Faixa.values();
        return faixas[Math.clamp(menu.numero(PRESSAO), 0, faixas.length - 1)];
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
        int cheio = maximo > 0 ? (int) ((long) altura * Math.min(calor, maximo) / maximo) : 0;
        int cor = cheio > altura * 2 / 3 ? INCAND : cheio > altura / 3 ? QUENTE : MORNO;
        g.fill(x + 1, y + altura - cheio, x + 5, y + altura, cor);
        g.fill(x - 2, y + altura, x + 8, y + altura + 7, LATAO_S);
        g.fill(x - 1, y + altura + 1, x + 7, y + altura + 6, cheio > 0 ? cor : FUL);
    }

    private static void chama(GuiGraphics g, int x, int y, boolean acesa) {
        int[] largura = {2, 4, 6, 8, 8, 10, 10, 12, 12, 12};
        for (int i = 0; i < largura.length; i++) {
            int w = largura[i];
            g.fill(x + 7 - w / 2, y + i, x + 7 + w / 2, y + i + 1, acesa ? (i < 4 ? INCAND : QUENTE) : FERRO);
        }
    }

    private static void barra(GuiGraphics g, int x, int y, int w, int h, int valor, int maximo, int cor) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, LATAO_S);
        g.fill(x, y, x + w, y + h, FUL);
        int cheio = maximo > 0 ? (int) ((long) w * Math.min(valor, maximo) / maximo) : 0;
        g.fill(x, y, x + cheio, y + h, cor);
    }

    private static void coluna(GuiGraphics g, int x, int y, int w, int h, int valor, int maximo, int cor) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, LATAO_S);
        g.fill(x, y, x + w, y + h, FUL);
        int cheio = maximo > 0 ? (int) ((long) h * Math.min(valor, maximo) / maximo) : 0;
        g.fill(x, y + h - cheio, x + w, y + h, cor);
    }
}
