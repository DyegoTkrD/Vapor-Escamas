package io.github.dyegotkrd.vaporescama.cliente;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.rpg.Guia;
import io.github.dyegotkrd.vaporescama.rpg.Perks;
import io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador;
import io.github.dyegotkrd.vaporescama.rpg.RedeRpg;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * O diário de campo (PLAN-0011, TASK-0036): livro aberto com as abas Guia (páginas abertas pelas descobertas: lista à
 * esquerda, texto à direita) e Classe (nível, XP, as classes com os perks por degrau e a escolha, que é definitiva).
 * Bestiário e Covis entram depois como abas novas. O servidor decide tudo; a tela só mostra e pede.
 */
public class TelaDiario extends Screen {
    private static final ResourceLocation FUNDO = ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "textures/gui/diario.png");
    private static final int L = 248, A = 180, PAGINA = 104, ESQ = 12, DIR = 132, TOPO = 12, LINHA = 10;
    /** Escala do texto miúdo (foco, perks, degraus): em tamanho cheio a classe não cabe na página. */
    private static final float MIUDO = 0.75f;
    // Tinta escura sobre o papel (tools/arte/modelos/diario.py); cinza para o travado, verde-oliva para o ativo.
    private static final int TINTA = 0xFF2C2018, APAGADO = 0xFF7A6A55, ATIVO = 0xFF3F6B2A, BARRA = 0xFFB8893A, BARRA_FUNDO = 0xFFB9A98A;

    private enum Aba { GUIA, CLASSE }

    private static Aba aba = Aba.GUIA;
    private static String paginaAtual = "inicio";
    private int rolagem;
    private int x0, y0;
    private RedeRpg.EstadoRpg visto;
    private List<Guia.Pagina> abertas = List.of();

    public TelaDiario() {
        super(Component.translatable("vaporescama.diario.titulo"));
    }

    @Override
    protected void init() {
        x0 = (width - L) / 2;
        y0 = (height - A) / 2 + 10;
        visto = DiarioCliente.estado;
        for (Aba a : Aba.values()) {
            var b = addRenderableWidget(Button.builder(Component.translatable("vaporescama.diario.aba." + a.name().toLowerCase()), x -> {
                aba = a;
                rebuildWidgets();
            }).bounds(x0 + 8 + a.ordinal() * 64, y0 - 20, 60, 18).build());
            b.active = aba != a;
        }
        if (aba == Aba.GUIA) {
            abertas = Guia.abertas(DiarioCliente.paginas(), DiarioCliente.chaves(visto));
            if (abertas.stream().noneMatch(p -> p.id().equals(paginaAtual)) && !abertas.isEmpty()) {
                paginaAtual = abertas.get(0).id();
            }
            for (int i = 0; i < abertas.size(); i++) {
                String id = abertas.get(i).id();
                var b = addRenderableWidget(Button.builder(Component.translatable("vaporescama.diario.guia." + id + ".titulo"), x -> {
                    paginaAtual = id;
                    rolagem = 0;
                    rebuildWidgets();
                }).bounds(x0 + ESQ, y0 + TOPO + i * 20, PAGINA, 18).build());
                b.active = !id.equals(paginaAtual);
            }
        } else if (visto != null) {
            int i = 0;
            for (String classe : visto.classes().keySet()) {
                int vaga = visto.principal().isEmpty() ? ProgressoJogador.PRINCIPAL
                        : visto.secundaria().isEmpty() && !classe.equals(visto.principal()) ? ProgressoJogador.SECUNDARIA : -1;
                if (vaga >= 0 && i < 2) {
                    String chave = vaga == ProgressoJogador.PRINCIPAL ? "vaporescama.diario.escolher_principal" : "vaporescama.diario.escolher_secundaria";
                    addRenderableWidget(Button.builder(Component.translatable(chave), x -> confirmar(vaga, classe))
                            .bounds(x0 + (i == 0 ? ESQ : DIR), y0 + A - 30, PAGINA, 18).build());
                }
                i++;
            }
        }
    }

    /** A confirmação do jogo base, dizendo que é definitivo; o "sim" manda o pedido, e o servidor decide. */
    private void confirmar(int vaga, String classe) {
        Component comoVaga = vaga == ProgressoJogador.PRINCIPAL ? Component.translatable("vaporescama.diario.principal")
                : Component.translatable("vaporescama.diario.secundaria", visto.teto());
        minecraft.setScreen(new ConfirmScreen(sim -> {
            if (sim) {
                PacketDistributor.sendToServer(new RedeRpg.EscolherClasse(vaga, classe));
            }
            minecraft.setScreen(this);
        }, Component.translatable("vaporescama.diario.confirmar.titulo", Component.translatable("vaporescama.classe." + classe), comoVaga),
                Component.translatable("vaporescama.diario.confirmar.texto")));
    }

    @Override
    public void tick() {
        if (DiarioCliente.estado != visto) {
            rebuildWidgets(); // o servidor mandou estado novo (escolha aceita, descoberta)
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float parcial) {
        super.renderBackground(g, mouseX, mouseY, parcial);
        g.blit(FUNDO, x0, y0, 0, 0, L, A);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float parcial) {
        super.render(g, mouseX, mouseY, parcial);
        if (aba == Aba.GUIA) {
            guia(g);
        } else {
            classe(g);
        }
    }

    private void guia(GuiGraphics g) {
        if (abertas.isEmpty()) {
            return;
        }
        g.drawString(font, Component.translatable("vaporescama.diario.guia." + paginaAtual + ".titulo").withStyle(ChatFormatting.BOLD),
                x0 + DIR, y0 + TOPO, TINTA, false);
        var linhas = font.split(Component.translatable("vaporescama.diario.guia." + paginaAtual + ".texto"), PAGINA);
        int cabe = (A - TOPO - 30) / LINHA;
        rolagem = Math.max(0, Math.min(rolagem, linhas.size() - cabe));
        for (int i = 0; i < cabe && i + rolagem < linhas.size(); i++) {
            g.drawString(font, linhas.get(i + rolagem), x0 + DIR, y0 + TOPO + 16 + i * LINHA, TINTA, false);
        }
        if (linhas.size() > cabe) {
            g.drawString(font, (rolagem > 0 ? "▲ " : "  ") + (rolagem + cabe < linhas.size() ? "▼" : ""), x0 + DIR + PAGINA - 16, y0 + A - 14, APAGADO, false);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        rolagem -= (int) Math.signum(scrollY);
        return true;
    }

    private void classe(GuiGraphics g) {
        if (visto == null || visto.classes().isEmpty()) {
            texto(g, Component.translatable("vaporescama.diario.sem_regras"), x0 + ESQ, y0 + TOPO, TINTA, 1);
            return;
        }
        g.drawString(font, Component.translatable("vaporescama.diario.nivel", visto.nivel()).withStyle(ChatFormatting.BOLD), x0 + ESQ, y0 + TOPO, TINTA, false);
        Component xp = visto.proximo() < 0 ? Component.translatable("vaporescama.diario.xp_max", visto.xp())
                : Component.translatable("vaporescama.diario.xp", visto.xp(), visto.proximo());
        g.drawString(font, xp, x0 + ESQ + PAGINA - font.width(xp), y0 + TOPO, TINTA, false);
        int cheio = visto.proximo() < 0 ? PAGINA
                : (int) ((long) PAGINA * (visto.xp() - visto.inicio()) / Math.max(1, visto.proximo() - visto.inicio()));
        g.fill(x0 + ESQ, y0 + TOPO + 11, x0 + ESQ + PAGINA, y0 + TOPO + 15, BARRA_FUNDO);
        g.fill(x0 + ESQ, y0 + TOPO + 11, x0 + ESQ + cheio, y0 + TOPO + 15, BARRA);
        int i = 0;
        for (var e : visto.classes().entrySet()) {
            if (i < 2) {
                bloco(g, e.getKey(), e.getValue(), x0 + (i == 0 ? ESQ : DIR), y0 + TOPO + (i == 0 ? 24 : 0));
            }
            i++;
        }
    }

    /** Uma classe: nome (e a vaga, se escolhida), foco e cada perk com o valor de agora e os degraus. */
    private void bloco(GuiGraphics g, String classe, Map<String, Map<Integer, Double>> perks, int x, int y) {
        boolean principal = classe.equals(visto.principal()), secundaria = classe.equals(visto.secundaria());
        MutableComponent nome = Component.translatable("vaporescama.classe." + classe).withStyle(ChatFormatting.BOLD);
        if (principal || secundaria) {
            nome.append(Component.literal(" · ").append(principal ? Component.translatable("vaporescama.diario.principal")
                    : Component.translatable("vaporescama.diario.secundaria", visto.teto())).withStyle(ChatFormatting.ITALIC));
        }
        y = texto(g, nome, x, y, TINTA, 1) + 2;
        y = texto(g, Component.translatable("vaporescama.classe." + classe + ".foco"), x, y, APAGADO, MIUDO) + 4;
        int nivelEfetivo = principal ? visto.nivel() : secundaria ? Math.min(visto.nivel(), visto.teto()) : 0;
        for (var p : new TreeMap<>(perks).entrySet()) {
            var degraus = new TreeMap<>(p.getValue());
            var agora = degraus.floorEntry(nivelEfetivo);
            double valor = agora != null ? agora.getValue() : degraus.isEmpty() ? 0 : degraus.firstEntry().getValue();
            y = texto(g, Component.translatable("vaporescama.perk." + p.getKey(), valor(p.getKey(), valor)), x, y, agora != null ? ATIVO : TINTA, MIUDO);
            List<String> lista = new ArrayList<>();
            degraus.forEach((n, v) -> lista.add(Component.translatable("vaporescama.diario.degrau", n).getString()
                    + (p.getKey().equals("manometro_exato") ? "" : ": " + valor(p.getKey(), v))));
            y = texto(g, Component.literal(String.join(" · ", lista)), x + 4, y, APAGADO, MIUDO) + 2;
        }
    }

    /** Fração em por cento; pressão em número; o manômetro exato não tem valor a mostrar. */
    static String valor(String perk, double v) {
        if (perk.equals("manometro_exato")) {
            return "";
        }
        return Perks.FRACOES.contains(perk) ? Math.round(v * 100) + "%" : (v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v));
    }

    /** Texto quebrado na largura da página, na escala dada (a página tem 104 px); devolve o y seguinte. */
    private int texto(GuiGraphics g, Component c, int x, int y, int cor, float escala) {
        var linhas = font.split(c, (int) ((x0 + (x < x0 + DIR ? ESQ : DIR) + PAGINA - x) / escala)); // até a borda da página
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(escala, escala, 1);
        for (int i = 0; i < linhas.size(); i++) {
            g.drawString(font, linhas.get(i), 0, i * LINHA, cor, false);
        }
        g.pose().popPose();
        return y + (int) Math.ceil(linhas.size() * LINHA * escala);
    }
}
