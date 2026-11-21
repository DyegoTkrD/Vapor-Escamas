package io.github.dyegotkrd.vaporescama.cliente;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.entidade.Mobs;
import io.github.dyegotkrd.vaporescama.equipamento.Usos;
import io.github.dyegotkrd.vaporescama.rpg.Descobertas;
import io.github.dyegotkrd.vaporescama.rpg.Guia;
import io.github.dyegotkrd.vaporescama.rpg.Indice;
import io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador;
import io.github.dyegotkrd.vaporescama.rpg.RedeRpg;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import io.github.dyegotkrd.vaporescama.dissecacao.ReceitaDissecacao;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.ReceitaTriturador;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntConsumer;
import org.slf4j.Logger;

/**
 * O diário de campo (PLAN-0011, TASK-0036), livro de figuras desde o PLAN-0021: as abas Guia e Drops abrem num índice
 * de ícones paginado ({@link Indice}); a página é dupla, com a gravura à esquerda (ícone em 3×, receita, fluxo, silhueta)
 * e, à direita, o título e até 40 palavras (Guia) ou os usos em ícones (Drops, {@link Usos}). Setas ◀ ▶ percorrem as
 * páginas sem voltar ao índice. Classe: nível, XP e as classes com os perks. O servidor decide tudo; a tela só mostra e pede.
 */
public class TelaDiario extends Screen {
    private static final ResourceLocation FUNDO = ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "textures/gui/diario.png");
    private static final int L = 248, A = 180, PAGINA = 104, ESQ = 12, DIR = 132, TOPO = 12, LINHA = 10, USO = 28, SILHUETA = 72, DETALHE = 48, ALTURA = A - TOPO - 30, BAIXO = A - 26;
    /** Sprites na faixa livre da folha (tools/arte/modelos/diario.py): u, v, largura, altura; a seta com o mouse em cima fica logo abaixo. */
    private static final int[] SETA = {0, 180, 10, 7}, MOLDURA = {12, 180, 18, 18}, VAPOR = {32, 180, 12, 8}, VOLTAR = {46, 180, 9, 9}, AVANCAR = {56, 180, 9, 9};
    /** Escala do texto miúdo (foco, perks, degraus). */
    private static final float MIUDO = 0.75f;
    // Tinta escura sobre o papel (tools/arte/modelos/diario.py); cinza para o travado, verde-oliva para o ativo.
    private static final int TINTA = 0xFF2C2018, APAGADO = 0xFF7A6A55, ATIVO = 0xFF3F6B2A, BARRA = 0xFFB8893A, BARRA_FUNDO = 0xFFB9A98A;

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final java.util.Set<String> AVISADAS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private enum Aba { GUIA, CLASSE, DROPS }

    private static Aba aba = Aba.GUIA;
    /** A página aberta de cada aba ({@code null}: o índice) e a folha do índice; ficam entre aberturas da tela. */
    private static String paginaAtual;
    private static Item dropAtual;
    private static int folha;
    private int rolagem;
    /** A aba Classe tem perk que não coube no bloco neste quadro (PLAN-0038: até 10 perks por classe): a roda desce. */
    private boolean classeTemMais;
    private int x0, y0;
    private RedeRpg.EstadoRpg visto;
    /** As páginas da aba, na ordem do índice. */
    private final List<Entrada> entradas = new ArrayList<>();
    private int aberta = -1;
    /** O que a página aberta desenha, montado ao abrir (não a cada quadro, TASK-0040). */
    private Component titulo = Component.empty();
    private List<FormattedCharSequence> linhas = List.of();
    private Guia.Pagina guiaAberta;
    /** A receita da página, lida do {@code RecipeManager} do cliente ao abrir; {@code null} sem receita ou se ela sumiu. */
    private Recipe<?> receita;
    /** A receita de mesa de uma página de estação (rodada 2), desenhada no lugar do ícone grande. */
    private Recipe<?> mesa;
    private ItemStack gravura = ItemStack.EMPTY;
    /** {@code Usos.de} por item enquanto a tela está aberta (TASK-0049): trocar de aba ou de página não refaz a busca. */
    private final Map<Item, List<Usos.Uso>> usos = new HashMap<>();
    private final List<Alvo> alvos = new ArrayList<>();
    private Alvo voltar;
    /** O que está sob o mouse neste quadro: um item ou um texto, desenhado por cima de tudo. */
    private ItemStack dicaItem = ItemStack.EMPTY;
    private Component dicaTexto;

    private record Entrada(ItemStack icone, Component nome, Runnable abrir) {}

    /** Área clicável desenhada à mão (ícone do índice, setas); {@code sprite} nulo: não é seta. */
    private record Alvo(int x, int y, int l, int a, int[] sprite, Runnable acao) {
        boolean sob(double mx, double my) {
            return mx >= x && mx < x + l && my >= y && my < y + a;
        }
    }

    public TelaDiario() {
        super(Component.translatable("vaporescama.diario.titulo"));
    }

    @Override
    protected void init() {
        x0 = (width - L) / 2;
        y0 = (height - A) / 2 + 10;
        visto = DiarioCliente.estado;
        alvos.clear();
        entradas.clear();
        aberta = -1;
        voltar = null;
        for (Aba a : Aba.values()) {
            var b = addRenderableWidget(Button.builder(Component.translatable("vaporescama.diario.aba." + a.name().toLowerCase()), x -> {
                aba = a;
                folha = 0;
                rolagem = 0; // a rolagem não passa de uma aba para outra (TASK-0049)
                rebuildWidgets();
            }).bounds(x0 + 8 + a.ordinal() * 64, y0 - 20, 60, 18).build());
            b.active = aba != a;
        }
        switch (aba) {
            case GUIA -> montarGuia();
            case DROPS -> montarDrops();
            case CLASSE -> {
                montarClasse();
                return;
            }
        }
        if (aberta < 0) {
            montarIndice();
            return;
        }
        setas(aberta, entradas.size(), i -> entradas.get(i).abrir().run());
        int largura = font.width(Component.translatable("vaporescama.diario.voltar"));
        voltar = new Alvo(x0 + ESQ + (PAGINA - largura) / 2, y0 + BAIXO, largura, 9, null, () -> abrir(null));
        alvos.add(voltar);
    }

    private void montarGuia() {
        var abertas = Guia.abertas(DiarioCliente.paginas(), DiarioCliente.chaves(visto));
        for (int i = 0; i < abertas.size(); i++) {
            Guia.Pagina p = abertas.get(i);
            entradas.add(new Entrada(p.icone().map(TelaDiario::pilha).orElse(ItemStack.EMPTY),
                    Component.translatable("vaporescama.diario.guia." + p.id() + ".titulo"), () -> abrir(p.id())));
            if (p.id().equals(paginaAtual)) {
                aberta = i;
                guiaAberta = p;
                titulo = entradas.get(i).nome();
                gravura = entradas.get(i).icone();
                linhas = font.split(Component.translatable("vaporescama.diario.guia." + p.id() + ".texto"), PAGINA);
                receita = p.receita().map(TelaDiario::receita).orElse(null);
                mesa = p.mesa().map(TelaDiario::receita).orElse(null);
            }
        }
    }

    private void montarDrops() {
        var chaves = DiarioCliente.chaves(visto);
        List<ItemStack> dropsDescobertos = new ArrayList<>();
        for (var h : BuiltInRegistries.ITEM.getTagOrEmpty(Mobs.TAG_DROPS)) {
            if (Descobertas.chaveDrop(BuiltInRegistries.ITEM.getKey(h.value())).filter(chaves::contains).isPresent()) {
                dropsDescobertos.add(new ItemStack(h.value()));
            }
        }
        for (int i = 0; i < dropsDescobertos.size(); i++) {
            ItemStack d = dropsDescobertos.get(i);
            entradas.add(new Entrada(d, d.getHoverName(), () -> abrir(d.getItem())));
            if (d.is(dropAtual)) {
                aberta = i;
                titulo = d.getHoverName();
                gravura = d;
            }
        }
    }

    private List<Usos.Uso> usosDe(ItemStack d) {
        return usos.computeIfAbsent(d.getItem(), i -> Usos.de(d, minecraft.level));
    }

    /** Abre a página (id do Guia ou item do drop); {@code null} volta ao índice, na folha onde a página está. */
    private void abrir(Object pagina) {
        if (pagina == null && aberta >= 0) {
            folha = Indice.posicao(aberta).pagina();
        }
        if (aba == Aba.GUIA) {
            paginaAtual = (String) pagina;
        } else {
            dropAtual = (Item) pagina;
        }
        rolagem = 0;
        rebuildWidgets();
    }

    private void montarIndice() {
        int folhas = Indice.paginas(entradas.size());
        folha = Math.max(0, Math.min(folha, folhas - 1));
        for (int i = 0; i < entradas.size(); i++) {
            var pos = Indice.posicao(i);
            if (pos.pagina() == folha) {
                alvos.add(new Alvo(x0 + ESQ + pos.x(), y0 + TOPO + pos.y(), Indice.ICONE, Indice.ICONE, null, entradas.get(i).abrir()));
            }
        }
        setas(folha, folhas, f -> {
            folha = f;
            rebuildWidgets();
        });
    }

    /** ◀ ▶ embaixo do livro, quando há para onde ir. */
    private void setas(int atual, int total, IntConsumer ir) {
        if (atual > 0) {
            alvos.add(new Alvo(x0 + ESQ, y0 + BAIXO, VOLTAR[2], VOLTAR[3], VOLTAR, () -> ir.accept(atual - 1)));
        }
        if (atual < total - 1) {
            alvos.add(new Alvo(x0 + DIR + PAGINA - AVANCAR[2], y0 + BAIXO, AVANCAR[2], AVANCAR[3], AVANCAR, () -> ir.accept(atual + 1)));
        }
    }

    private void montarClasse() {
        if (visto == null) {
            return;
        }
        List<String> classes = classesDaFolha();
        for (int i = 0; i < classes.size(); i++) {
            String classe = classes.get(i);
            int vaga = vaga(classe);
            if (vaga >= 0) {
                String chave = vaga == ProgressoJogador.PRINCIPAL ? "vaporescama.diario.escolher_principal" : "vaporescama.diario.escolher_secundaria";
                // 11 px a menos do lado de fora: as setas da folha ficam no canto de baixo de cada página
                addRenderableWidget(Button.builder(Component.translatable(chave), x -> confirmar(vaga, classe))
                        .bounds(x0 + (i == 0 ? ESQ + 11 : DIR), y0 + A - 30, PAGINA - 11, 18).build());
            }
        }
        setas(folha, (visto.classes().size() + 1) / 2, f -> {
            folha = f;
            rebuildWidgets();
        });
    }

    /** A vaga que a classe ainda pode ocupar (o botão "Escolher" aparece), ou -1. */
    private int vaga(String classe) {
        return visto.principal().isEmpty() ? ProgressoJogador.PRINCIPAL
                : visto.secundaria().isEmpty() && !classe.equals(visto.principal()) ? ProgressoJogador.SECUNDARIA : -1;
    }

    /** Duas classes por folha (PLAN-0032: com o Artilheiro são três), na ordem do nome; a folha fica entre aberturas. */
    private List<String> classesDaFolha() {
        List<String> todas = new ArrayList<>(visto.classes().keySet());
        folha = Math.max(0, Math.min(folha, (todas.size() - 1) / 2));
        return todas.subList(2 * folha, Math.min(todas.size(), 2 * folha + 2));
    }

    /** O item de um id do {@code guia.json}; id que não existe vira pilha vazia (o GameTest {@code idsDoGuiaExistem} cobra). */
    static ItemStack pilha(String id) {
        var rl = ResourceLocation.tryParse(id);
        return rl == null ? ItemStack.EMPTY : BuiltInRegistries.ITEM.getOptional(rl).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    /** Receita que um datapack tirou: a página fica só com o ícone, e o log avisa uma vez por id. */
    private static Recipe<?> receita(String id) {
        var rl = ResourceLocation.tryParse(id);
        var achada = rl == null ? java.util.Optional.<RecipeHolder<?>>empty() : Minecraft.getInstance().level.getRecipeManager().byKey(rl);
        if (achada.isEmpty() && AVISADAS.add(id)) {
            LOGGER.warn("Vapor & Escama: a receita {} do guia.json não existe; a página mostra só o ícone", id);
        }
        return achada.map(RecipeHolder::value).orElse(null);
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
        dicaItem = ItemStack.EMPTY;
        dicaTexto = null;
        if (aba == Aba.CLASSE) {
            classe(g, mouseX, mouseY);
        } else if (entradas.isEmpty()) {
            if (aba == Aba.DROPS) {
                texto(g, Component.translatable("vaporescama.diario.drops.vazio"), x0 + ESQ, y0 + TOPO, APAGADO, 1);
            }
        } else if (aberta < 0) {
            indice(g, mouseX, mouseY);
        } else {
            if (aba == Aba.GUIA) {
                gravuraGuia(g, mouseX, mouseY);
                pagina(g, titulo, linhas, guiaAberta.detalhe().isPresent() ? ALTURA - DETALHE : ALTURA);
                guiaAberta.detalhe().map(ResourceLocation::tryParse).ifPresent(d ->
                        g.blit(d, x0 + DIR, y0 + TOPO + ALTURA - DETALHE, 0, 0, PAGINA, DETALHE, PAGINA, DETALHE));
            } else {
                desenharDrops(g, mouseX, mouseY);
            }
            Component v = Component.translatable("vaporescama.diario.voltar");
            g.drawString(font, voltar.sob(mouseX, mouseY) ? v.copy().withStyle(ChatFormatting.UNDERLINE) : v, voltar.x(), voltar.y() + 1, APAGADO, false);
        }
        for (Alvo a : alvos) {
            if (a.sprite() != null) {
                int[] s = a.sprite();
                g.blit(FUNDO, a.x(), a.y(), s[0], s[1] + (a.sob(mouseX, mouseY) ? s[3] + 1 : 0), s[2], s[3]);
            }
        }
        if (!dicaItem.isEmpty()) {
            g.renderTooltip(font, dicaItem, mouseX, mouseY);
        } else if (dicaTexto != null) {
            g.renderTooltip(font, font.split(dicaTexto, 180), mouseX, mouseY);
        }
    }

    /** Índice: a grade de ícones da folha à esquerda; à direita, o nome da aba e como usar. */
    private void indice(GuiGraphics g, int mouseX, int mouseY) {
        for (int i = 0; i < entradas.size(); i++) {
            var pos = Indice.posicao(i);
            if (pos.pagina() == folha) {
                int x = x0 + ESQ + pos.x(), y = y0 + TOPO + pos.y();
                moldura(g, x, y);
                icone(g, entradas.get(i).icone(), x + 1, y + 1, 1, mouseX, mouseY);
                if (mouseX >= x && mouseX < x + Indice.ICONE && mouseY >= y && mouseY < y + Indice.ICONE) {
                    dicaItem = ItemStack.EMPTY;
                    dicaTexto = entradas.get(i).nome(); // o nome da página, não o do item
                }
            }
        }
        int folhas = Indice.paginas(entradas.size());
        Component nome = Component.translatable("vaporescama.diario.aba." + aba.name().toLowerCase());
        pagina(g, folhas > 1 ? nome.copy().append(" " + (folha + 1) + "/" + folhas) : nome,
                font.split(Component.translatable("vaporescama.diario.indice"), PAGINA));
    }

    private void moldura(GuiGraphics g, int x, int y) {
        sprite(g, MOLDURA, x, y);
    }

    /** Ícone de item em escala inteira (1×, 2× ou 3×: escala quebrada borra o pixel); com o mouse em cima, a dica do item. */
    private void icone(GuiGraphics g, ItemStack pilha, int x, int y, int escala, int mouseX, int mouseY) {
        if (pilha.isEmpty()) {
            return;
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(escala, escala, 1);
        g.renderItem(pilha, 0, 0);
        g.renderItemDecorations(font, pilha, 0, 0);
        g.pose().popPose();
        if (mouseX >= x && mouseX < x + 16 * escala && mouseY >= y && mouseY < y + 16 * escala) {
            dicaItem = pilha;
        }
    }

    /** O ícone grande no alto da página da esquerda. */
    private void iconeGrande(GuiGraphics g, int mouseX, int mouseY) {
        icone(g, gravura, x0 + ESQ + (PAGINA - 48) / 2, y0 + TOPO, 3, mouseX, mouseY);
    }

    /** A gravura da página do Guia, à esquerda, pelo tipo da página. */
    private void gravuraGuia(GuiGraphics g, int mouseX, int mouseY) {
        if (guiaAberta.tipo().equals("fluxo")) {
            fluxo(g, mouseX, mouseY);
            return;
        }
        if (guiaAberta.tipo().equals("chefe")) {
            chefe(g);
            return;
        }
        int abaixo = TOPO + 58; // embaixo do ícone grande
        if (mesa instanceof CraftingRecipe m) { // estação com a receita de mesa: a grade fica no lugar do ícone (o resultado é ele)
            grade(g, m, x0 + ESQ + 7, y0 + TOPO, mouseX, mouseY);
            abaixo = TOPO + 62;
        } else {
            iconeGrande(g, mouseX, mouseY);
        }
        if (receita instanceof CraftingRecipe r) {
            grade(g, r, x0 + ESQ + 7, y0 + abaixo, mouseX, mouseY);
        } else if (receita != null) {
            estacao(g, receita, x0 + ESQ + 4, y0 + abaixo, mouseX, mouseY);
        }
        var rotulos = guiaAberta.rotulos();
        for (int i = 0; i < rotulos.size(); i++) { // rodada 2: ícone + texto curto (ex.: o que dá XP no início)
            int x = x0 + ESQ + 4, y = y0 + abaixo + i * 18;
            moldura(g, x, y);
            icone(g, pilha(rotulos.get(i).item()), x + 1, y + 1, 1, mouseX, mouseY);
            texto(g, Component.translatable("vaporescama.diario.rotulo." + rotulos.get(i).chave()), x + 22, y + 6, TINTA, MIUDO);
        }
    }

    /** Receita de mesa: grade 3×3 de molduras, seta, resultado. 90 px de largura. */
    private void grade(GuiGraphics g, CraftingRecipe r, int x, int y, int mouseX, int mouseY) {
        int largura = r instanceof ShapedRecipe f ? f.getWidth() : 3;
        var ingredientes = r.getIngredients();
        for (int i = 0; i < 9; i++) {
            int cx = x + (i % 3) * 18, cy = y + (i / 3) * 18;
            moldura(g, cx, cy);
            int col = i % 3, lin = i / 3;
            int j = lin * largura + col;
            if (col < largura && j < ingredientes.size()) {
                icone(g, daVez(ingredientes.get(j)), cx + 1, cy + 1, 1, mouseX, mouseY);
            }
        }
        sprite(g, SETA, x + 58, y + 23);
        moldura(g, x + 72, y + 18);
        icone(g, r.getResultItem(minecraft.level.registryAccess()), x + 73, y + 19, 1, mouseX, mouseY);
    }

    /**
     * Receita de estação: entrada (com a quantidade) → a estação da página → saídas em coluna, com a chance extra
     * embaixo. Triturador, dissecação ou qualquer receita de uma entrada.
     */
    private void estacao(GuiGraphics g, Recipe<?> r, int x, int y, int mouseX, int mouseY) {
        var entrada = r.getIngredients().isEmpty() ? ItemStack.EMPTY : daVez(r.getIngredients().get(0));
        float chance = 0;
        if (r instanceof ReceitaTriturador t) {
            entrada = entrada.copyWithCount(t.quantidade());
            chance = t.chanceExtra();
        }
        List<ItemStack> saidas = r instanceof ReceitaDissecacao d ? d.resultados() : List.of(r.getResultItem(minecraft.level.registryAccess()));
        int meio = y + (saidas.size() * 18) / 2 - 9;
        moldura(g, x, meio);
        icone(g, entrada, x + 1, meio + 1, 1, mouseX, mouseY);
        sprite(g, SETA, x + 21, meio + 5);
        icone(g, gravura, x + 34, meio + 1, 1, mouseX, mouseY);
        sprite(g, SETA, x + 53, meio + 5);
        for (int i = 0; i < saidas.size(); i++) {
            moldura(g, x + 66, y + i * 18);
            icone(g, saidas.get(i), x + 67, y + i * 18 + 1, 1, mouseX, mouseY);
        }
        if (chance > 0) {
            texto(g, Component.literal("+1 " + Math.round(chance * 100) + "%"), x + 66, y + saidas.size() * 18 + 2, ATIVO, MIUDO);
        }
    }

    /** Fluxo: os itens em coluna, cada um com o nome ao lado, e entre eles a seta para baixo com vapor. */
    private void fluxo(GuiGraphics g, int mouseX, int mouseY) {
        var itens = guiaAberta.fluxo();
        int x = x0 + ESQ + 4;
        for (int i = 0; i < itens.size(); i++) {
            int y = y0 + TOPO + i * Guia.FLUXO_PASSO;
            ItemStack pilha = pilha(itens.get(i));
            moldura(g, x, y);
            icone(g, pilha, x + 1, y + 1, 1, mouseX, mouseY);
            texto(g, pilha.getHoverName(), x + 22, y + 5, TINTA, MIUDO);
            if (i + 1 < itens.size()) {
                g.pose().pushPose(); // a seta do livro aponta para a direita; girada, aponta para baixo
                g.pose().translate(x + 13, y + 19, 0);
                g.pose().mulPose(Axis.ZP.rotationDegrees(90));
                sprite(g, SETA, 0, 0);
                g.pose().popPose();
                sprite(g, VAPOR, x + 14, y + 20);
            }
        }
    }

    /**
     * Chefe: a silhueta (104×72, gerada por {@code tools/arte/modelos/diario_caldrax.py}, partes quebráveis em latão) e,
     * embaixo, um pictograma por aviso com até 4 palavras ao lado.
     */
    private void chefe(GuiGraphics g) {
        var imagem = ResourceLocation.tryParse(guiaAberta.imagem().orElseThrow());
        if (imagem != null) {
            g.blit(imagem, x0 + ESQ, y0 + TOPO, 0, 0, PAGINA, SILHUETA, PAGINA, SILHUETA);
        }
        var avisos = guiaAberta.avisos();
        for (int i = 0; i < avisos.size(); i++) {
            int y = y0 + TOPO + SILHUETA + 2 + i * 16;
            g.blit(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "textures/gui/diario/aviso/" + avisos.get(i) + ".png"), x0 + ESQ, y, 0, 0, 16, 16, 16, 16);
            texto(g, Component.translatable("vaporescama.diario.aviso." + avisos.get(i)), x0 + ESQ + 19, y + 1, TINTA, MIUDO);
        }
    }

    /** O item da vez num ingrediente de tag: troca a cada segundo. */
    private static ItemStack daVez(Ingredient ingrediente) {
        ItemStack[] itens = ingrediente.getItems();
        return itens.length == 0 ? ItemStack.EMPTY : itens[(int) (Util.getMillis() / 1000 % itens.length)];
    }

    private void sprite(GuiGraphics g, int[] s, int x, int y) {
        g.blit(FUNDO, x, y, s[0], s[1], s[2], s[3]);
    }

    /**
     * Página do drop: o ícone em 3× à esquerda; à direita, o nome e uma linha por uso, drop → estação → resultado, com o
     * rótulo curto ({@link Usos#rotulo}) em destaque; a frase inteira ({@link Usos#texto}) é a dica da linha.
     */
    private void desenharDrops(GuiGraphics g, int mouseX, int mouseY) {
        icone(g, gravura, x0 + ESQ + (PAGINA - 48) / 2, y0 + TOPO + (ALTURA - 48) / 2, 3, mouseX, mouseY);
        g.drawString(font, titulo.copy().withStyle(ChatFormatting.BOLD), x0 + DIR, y0 + TOPO, TINTA, false);
        var lista = usosDe(gravura);
        if (lista.isEmpty()) { // datapack que apagou o uso (TASK-0049)
            texto(g, Component.translatable("vaporescama.diario.uso.vazio"), x0 + DIR, y0 + TOPO + 16, APAGADO, 1);
            return;
        }
        int cabe = (ALTURA - 16) / USO;
        rolagem = Math.max(0, Math.min(rolagem, lista.size() - cabe));
        for (int i = 0; i < cabe && i + rolagem < lista.size(); i++) {
            var u = lista.get(i + rolagem);
            int x = x0 + DIR, y = y0 + TOPO + 16 + i * USO;
            usoEmIcones(g, u, x, y, mouseX, mouseY);
            if (mouseX >= x && mouseX < x + PAGINA && mouseY >= y && mouseY < y + USO) {
                dicaItem = ItemStack.EMPTY;
                dicaTexto = Usos.texto(u);
            }
        }
        if (lista.size() > cabe) {
            g.drawString(font, (rolagem > 0 ? "▲ " : "  ") + (rolagem + cabe < lista.size() ? "▼" : ""), x0 + DIR + PAGINA - 30, y0 + BAIXO + 1, APAGADO, false);
        }
    }

    /** Uma linha de uso: o drop (com a quantidade que a receita gasta) → a estação → o resultado; o rótulo embaixo. */
    private void usoEmIcones(GuiGraphics g, Usos.Uso u, int x, int y, int mouseX, int mouseY) {
        ItemStack drop = u instanceof Usos.Uso.Receita r ? gravura.copyWithCount(r.quantidade()) : gravura;
        ItemStack estacao = switch (u) {
            case Usos.Uso.Reforco r -> new ItemStack(Maquinas.AJUSTE.get());
            case Usos.Uso.Parte p -> new ItemStack(Maquinas.MONTADORA.get());
            case Usos.Uso.Receita r -> r.estacao();
            case Usos.Uso.Combustivel c -> new ItemStack(Items.FURNACE);
        };
        // arma e armadura sem item próprio: a espada e o peitoral do jogo base dizem "arma" e "armadura" de longe
        ItemStack resultado = switch (u) {
            case Usos.Uso.Reforco r -> new ItemStack(r.lado().equals("arma") ? Items.IRON_SWORD : Items.IRON_CHESTPLATE);
            case Usos.Uso.Parte p -> new ItemStack(Items.IRON_SWORD);
            case Usos.Uso.Receita r -> r.resultado();
            case Usos.Uso.Combustivel c -> ItemStack.EMPTY;
        };
        icone(g, drop, x, y + 1, 1, mouseX, mouseY);
        sprite(g, SETA, x + 18, y + 5);
        icone(g, estacao, x + 30, y + 1, 1, mouseX, mouseY);
        if (!resultado.isEmpty()) {
            sprite(g, SETA, x + 48, y + 5);
            icone(g, resultado, x + 60, y + 1, 1, mouseX, mouseY);
        }
        texto(g, Usos.rotulo(u).copy().withStyle(ChatFormatting.BOLD), x, y + 18, ATIVO, MIUDO);
    }

    /** A página da direita: título em negrito e as linhas já quebradas, com a rolagem do mouse. */
    private void pagina(GuiGraphics g, Component titulo, List<FormattedCharSequence> linhas) {
        pagina(g, titulo, linhas, ALTURA);
    }

    /** {@code altura}: quanto da página o texto pode ocupar (o resto é de uma gravura embaixo). */
    private void pagina(GuiGraphics g, Component titulo, List<FormattedCharSequence> linhas, int altura) {
        g.drawString(font, titulo.copy().withStyle(ChatFormatting.BOLD), x0 + DIR, y0 + TOPO, TINTA, false);
        int cabe = (altura - 16) / LINHA;
        rolagem = Math.max(0, Math.min(rolagem, linhas.size() - cabe));
        for (int i = 0; i < cabe && i + rolagem < linhas.size(); i++) {
            g.drawString(font, linhas.get(i + rolagem), x0 + DIR, y0 + TOPO + 16 + i * LINHA, TINTA, false);
        }
        if (linhas.size() > cabe) {
            g.drawString(font, (rolagem > 0 ? "▲ " : "  ") + (rolagem + cabe < linhas.size() ? "▼" : ""), x0 + DIR + PAGINA - 30, y0 + BAIXO + 1, APAGADO, false);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int botao) {
        if (botao == 0) {
            for (Alvo a : List.copyOf(alvos)) {
                if (a.sob(mouseX, mouseY)) {
                    a.acao().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, botao);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (aba == Aba.CLASSE && scrollY < 0 && !classeTemMais) {
            return true; // na aba Classe, a roda só desce enquanto houver perk de fora (PLAN-0038)
        }
        rolagem = aba == Aba.CLASSE ? Math.max(0, rolagem - (int) Math.signum(scrollY)) : rolagem - (int) Math.signum(scrollY);
        return true;
    }

    /** A tecla que abre o diário também o fecha (TASK-0040). */
    @Override
    public boolean keyPressed(int tecla, int codigo, int modificadores) {
        if (DiarioCliente.TECLA.matches(tecla, codigo)) {
            onClose();
            return true;
        }
        return super.keyPressed(tecla, codigo, modificadores);
    }

    private void classe(GuiGraphics g, int mouseX, int mouseY) {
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
        List<String> classes = classesDaFolha();
        classeTemMais = false;
        for (int i = 0; i < classes.size(); i++) {
            // o bloco para em cima do botão "Escolher" (ou da borda da página); o resto desce com a roda do mouse
            int limite = y0 + (vaga(classes.get(i)) >= 0 ? A - 30 : A - 7);
            bloco(g, classes.get(i), visto.classes().get(classes.get(i)), x0 + (i == 0 ? ESQ : DIR), y0 + TOPO + (i == 0 ? 24 : 0), limite, mouseX, mouseY);
        }
    }

    /**
     * Uma classe: broche em 3× e nome (e a vaga, se escolhida), foco e um perk por linha, com o valor de agora em negrito; os
     * degraus, na dica do perk. Os perks vão até {@code limite}; com mais do que cabem, a roda do mouse os desce (PLAN-0038).
     */
    private void bloco(GuiGraphics g, String classe, Map<String, Map<Integer, Double>> perks, int x, int y, int limite, int mouseX, int mouseY) {
        boolean principal = classe.equals(visto.principal()), secundaria = classe.equals(visto.secundaria());
        MutableComponent nome = Component.translatable("vaporescama.classe." + classe).withStyle(ChatFormatting.BOLD);
        if (principal || secundaria) {
            nome.append(Component.literal(" · ").append(principal ? Component.translatable("vaporescama.diario.principal")
                    : Component.translatable("vaporescama.diario.secundaria", visto.teto())).withStyle(ChatFormatting.ITALIC));
        }
        g.blit(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "textures/entity/broche/" + classe + ".png"), x, y, 15, 15, 0, 0, 5, 5, 5, 5);
        y = Math.max(texto(g, nome, x + 18, y + 4, TINTA, 1), y + 15) + 2;
        y = texto(g, Component.translatable("vaporescama.classe." + classe + ".foco"), x, y, APAGADO, MIUDO) + 4;
        int nivelEfetivo = principal ? visto.nivel() : secundaria ? Math.min(visto.nivel(), visto.teto()) : 0;
        var todos = new ArrayList<>(new TreeMap<>(perks).entrySet());
        // a rolagem é da folha, mas cada bloco para onde o resto já cabe: o bloco que cabe inteiro não perde perk (revisão)
        int primeiro = 0;
        if (!cabe(todos, 0, x, y, limite)) {
            limite -= LINHA; // a última linha do bloco fica para as setas da rolagem
            int xx = x;
            int[] alturas = todos.stream().mapToInt(p -> altura(Component.translatable("vaporescama.perk." + p.getKey(), "00%"), xx, MIUDO) + 2).toArray();
            primeiro = primeiroDoBloco(rolagem, alturas, limite - y);
            g.drawString(font, (primeiro > 0 ? "▲ " : "  ") + (cabe(todos, primeiro, x, y, limite) ? "" : "▼"), x + PAGINA - 30, limite + 1, APAGADO, false);
        }
        for (var p : todos.subList(primeiro, todos.size())) {
            if (y + altura(Component.translatable("vaporescama.perk." + p.getKey(), "00%"), x, MIUDO) + 2 > limite) {
                classeTemMais = true;
                break;
            }
            var degraus = new TreeMap<>(p.getValue());
            var agora = degraus.floorEntry(nivelEfetivo);
            double valor = agora != null ? agora.getValue() : degraus.isEmpty() ? 0 : degraus.firstEntry().getValue();
            Component numero = Component.literal(valor(p.getKey(), valor)).withStyle(ChatFormatting.BOLD);
            int antes = y;
            y = texto(g, Component.translatable("vaporescama.perk." + p.getKey(), numero), x, y, agora != null ? ATIVO : TINTA, MIUDO) + 2;
            if (mouseX >= x && mouseX < x + PAGINA && mouseY >= antes && mouseY < y) {
                // os degraus vão na dica: na página, o bloco do caçador encostava no botão "Escolher" (revisão, rodada 1)
                List<String> lista = new ArrayList<>();
                degraus.forEach((n, v) -> lista.add(Component.translatable("vaporescama.diario.degrau", n).getString()
                        + (valor(p.getKey(), v).isEmpty() ? "" : ": " + valor(p.getKey(), v))));
                dicaTexto = Component.literal(String.join(" · ", lista));
            }
        }
    }

    /**
     * O primeiro perk que o bloco mostra com a rolagem da folha: {@code rolagem}, mas nunca além do início a partir do qual
     * o resto já cabe em {@code espaco} (o último perk, se nem ele couber sozinho). Assim, rolar a folha pelo bloco longo
     * não esconde perk do bloco vizinho que cabe (revisão do PLAN-0038).
     */
    static int primeiroDoBloco(int rolagem, int[] alturas, int espaco) {
        int i = alturas.length, resto = 0;
        while (i > 0 && resto + alturas[i - 1] <= espaco) {
            resto += alturas[--i];
        }
        return Math.max(0, Math.min(rolagem, Math.min(i, alturas.length - 1)));
    }

    /** Se os perks de {@code de} em diante cabem até {@code limite}, a partir de {@code y}. */
    private boolean cabe(List<Map.Entry<String, Map<Integer, Double>>> lista, int de, int x, int y, int limite) {
        for (var p : lista.subList(de, lista.size())) {
            y += altura(Component.translatable("vaporescama.perk." + p.getKey(), "00%"), x, MIUDO) + 2;
        }
        return y <= limite;
    }

    /** A altura do texto quebrado como {@link #texto} o desenha. */
    private int altura(Component c, int x, float escala) {
        int linhasQuebradas = font.split(c, (int) ((x0 + (x < x0 + DIR ? ESQ : DIR) + PAGINA - x) / escala)).size();
        return (int) Math.ceil(linhasQuebradas * LINHA * escala);
    }

    static String valor(String perk, double v) {
        return io.github.dyegotkrd.vaporescama.rpg.EventosRpg.valorPerk(perk, v);
    }

    /** Texto quebrado na largura da página, na escala dada (a página tem 104 px); devolve o y seguinte. */
    private int texto(GuiGraphics g, Component c, int x, int y, int cor, float escala) {
        var quebradas = font.split(c, (int) ((x0 + (x < x0 + DIR ? ESQ : DIR) + PAGINA - x) / escala)); // até a borda da página
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(escala, escala, 1);
        for (int i = 0; i < quebradas.size(); i++) {
            g.drawString(font, quebradas.get(i), 0, i * LINHA, cor, false);
        }
        g.pose().popPose();
        return y + (int) Math.ceil(quebradas.size() * LINHA * escala);
    }

    /** No mundo local a tela não pausa: a escolha de classe chega ao servidor na hora, não ao fechar. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
