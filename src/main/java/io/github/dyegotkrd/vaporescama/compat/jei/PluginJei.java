package io.github.dyegotkrd.vaporescama.compat.jei;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.dissecacao.ReceitaDissecacao;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.ReceitaTriturador;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import io.github.dyegotkrd.vaporescama.equipamento.ArmaMontadaTipo;
import io.github.dyegotkrd.vaporescama.equipamento.Componentes;
import io.github.dyegotkrd.vaporescama.equipamento.ParteArma;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamento;
import io.github.dyegotkrd.vaporescama.equipamento.Reforco;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Receitas do triturador, da dissecação e da montagem (PLAN-0009) no JEI e a fornalha a vapor como catalisador da fundição. Só carrega quando o JEI está instalado. */
@JeiPlugin
public class PluginJei implements IModPlugin {
    static final RecipeType<ReceitaTriturador> TRITURADOR = RecipeType.create(VaporEscama.MODID, "triturador", ReceitaTriturador.class);
    static final RecipeType<ReceitaDissecacao> DISSECACAO = RecipeType.create(VaporEscama.MODID, "dissecacao", ReceitaDissecacao.class);
    static final RecipeType<io.github.dyegotkrd.vaporescama.maquina.ReceitaLavadora> LAVADORA = RecipeType.create(VaporEscama.MODID, "lavadora",
            io.github.dyegotkrd.vaporescama.maquina.ReceitaLavadora.class);
    static final RecipeType<Montagem> MONTAGEM = RecipeType.create(VaporEscama.MODID, "montagem", Montagem.class);
    static final RecipeType<io.github.dyegotkrd.vaporescama.forja.ReceitaForja> FORJA =
            RecipeType.create(VaporEscama.MODID, "forja", io.github.dyegotkrd.vaporescama.forja.ReceitaForja.class);

    /** Uma montagem no JEI (PLAN-0009): cada encaixe com as partes que cabem nele e a arma montada com as primeiras. */
    record Montagem(List<List<ItemStack>> partes, ItemStack arma) {}

    /** Gerada dos data maps {@code arma_montada} e {@code parte_arma}: uma por tipo de arma e cabeça. */
    static List<Montagem> montagens() {
        Map<ResourceKey<Item>, ParteArma> partes = BuiltInRegistries.ITEM.getDataMap(ParteArma.TIPO);
        List<Montagem> r = new ArrayList<>();
        BuiltInRegistries.ITEM.getDataMap(ArmaMontadaTipo.TIPO).forEach((arma, tipo) -> partes.forEach((cabeca, p) -> {
            if (p.parte() != ParteArma.Tipo.CABECA || p.golpe().orElse(null) != tipo.golpe()) {
                return;
            }
            List<List<ItemStack>> encaixes = new ArrayList<>();
            for (ParteArma.Tipo t : tipo.partes()) {
                encaixes.add(t == ParteArma.Tipo.CABECA ? List.of(pilha(cabeca))
                        : partes.entrySet().stream().filter(e -> e.getValue().parte() == t).map(e -> pilha(e.getKey())).toList());
            }
            if (encaixes.stream().anyMatch(List::isEmpty)) {
                return;
            }
            ItemStack montada = pilha(arma);
            montada.set(Componentes.PARTES.get(), encaixes.stream().map(l -> l.get(0).getItemHolder()).toList());
            r.add(new Montagem(encaixes, montada));
        }));
        return r;
    }

    static final RecipeType<Ajuste> AJUSTE = RecipeType.create(VaporEscama.MODID, "ajuste", Ajuste.class);

    /** Um ajuste no JEI (PLAN-0009): equipamento + material → equipamento com o reforço. */
    record Ajuste(ItemStack equipamento, ItemStack material, ItemStack resultado) {}

    /** Gerados do data map {@code reforco}: cada material com cada item que tem encaixe e o lado dele (armas montadas pelas montagens). */
    static List<Ajuste> ajustes() {
        List<ItemStack> ajustaveis = new ArrayList<>();
        List<Montagem> montagens = montagens();
        BuiltInRegistries.ITEM.getDataMap(Equipamento.TIPO).forEach((item, e) -> {
            if (e.encaixes().orElse(0) > 0) {
                List<ItemStack> montadas = montagens.stream().map(Montagem::arma).filter(a -> a.is(BuiltInRegistries.ITEM.getOrThrow(item))).toList();
                ajustaveis.addAll(montadas.isEmpty() ? List.of(pilha(item)) : montadas);
            }
        });
        List<Ajuste> r = new ArrayList<>();
        BuiltInRegistries.ITEM.getDataMap(Reforco.TIPO).forEach((material, reforco) -> {
            for (ItemStack eq : ajustaveis) {
                if (reforco.lado(eq).isPresent()) {
                    ItemStack m = pilha(material), saida = eq.copy();
                    saida.set(Componentes.REFORCOS.get(), List.of(m.getItemHolder()));
                    r.add(new Ajuste(eq, m, saida));
                }
            }
        });
        return r;
    }

    private static ItemStack pilha(ResourceKey<Item> item) {
        return new ItemStack(BuiltInRegistries.ITEM.getOrThrow(item));
    }

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "jei");
    }

    /** A lâmina e o martelo montados são um ingrediente por combinação de partes. */
    @Override
    public void registerItemSubtypes(ISubtypeRegistration registro) {
        BuiltInRegistries.ITEM.getDataMap(ArmaMontadaTipo.TIPO).keySet().forEach(k -> registro.registerSubtypeInterpreter(
                BuiltInRegistries.ITEM.getOrThrow(k), new ISubtypeInterpreter<>() {
                    @Override
                    public Object getSubtypeData(ItemStack pilha, UidContext contexto) {
                        return pilha.get(Componentes.PARTES.get());
                    }

                    @Override
                    public String getLegacyStringSubtypeInfo(ItemStack pilha, UidContext contexto) {
                        var partes = pilha.get(Componentes.PARTES.get());
                        return partes == null ? "" : partes.stream().map(h -> h.unwrapKey().map(Object::toString).orElse("?")).collect(Collectors.joining(","));
                    }
                }));
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registro) {
        registro.addRecipeCategories(new Categoria(registro.getJeiHelpers().getGuiHelper()
                .createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(Maquinas.TRITURADOR.get()))));
        registro.addRecipeCategories(new CategoriaLavadora(registro.getJeiHelpers().getGuiHelper()
                .createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(Maquinas.LAVADORA.get()))));
        registro.addRecipeCategories(new CategoriaDissecacao(registro.getJeiHelpers().getGuiHelper()
                .createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(Maquinas.BANCADA.get()))));
        registro.addRecipeCategories(new CategoriaAjuste(registro.getJeiHelpers().getGuiHelper()
                .createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(Maquinas.AJUSTE.get()))));
        registro.addRecipeCategories(new CategoriaMontagem(registro.getJeiHelpers().getGuiHelper()
                .createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(Maquinas.MONTADORA.get()))));
        registro.addRecipeCategories(new CategoriaForja(registro.getJeiHelpers().getGuiHelper()
                .createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(Maquinas.FORJA.get()))));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registro) {
        var nivel = Minecraft.getInstance().level;
        if (nivel != null) {
            registro.addRecipes(TRITURADOR, nivel.getRecipeManager().getAllRecipesFor(Maquinas.TIPO_TRITURADOR.get())
                    .stream().map(RecipeHolder::value).toList());
            registro.addRecipes(LAVADORA, nivel.getRecipeManager().getAllRecipesFor(Maquinas.TIPO_LAVADORA.get())
                    .stream().map(RecipeHolder::value).toList());
            registro.addRecipes(DISSECACAO, nivel.getRecipeManager().getAllRecipesFor(Maquinas.TIPO_DISSECACAO.get())
                    .stream().map(RecipeHolder::value).toList());
            registro.addRecipes(FORJA, nivel.getRecipeManager().getAllRecipesFor(Maquinas.TIPO_FORJA.get())
                    .stream().map(RecipeHolder::value).toList());
        }
        registro.addRecipes(MONTAGEM, montagens());
        registro.addRecipes(AJUSTE, ajustes());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registro) {
        registro.addRecipeCatalyst(new ItemStack(Maquinas.TRITURADOR.get()), TRITURADOR);
        registro.addRecipeCatalyst(new ItemStack(Maquinas.TRITURADOR_MEDIO.get()), TRITURADOR);
        registro.addRecipeCatalyst(new ItemStack(Maquinas.LAVADORA.get()), LAVADORA);
        registro.addRecipeCatalyst(new ItemStack(Maquinas.BANCADA.get()), DISSECACAO);
        registro.addRecipeCatalyst(new ItemStack(Maquinas.BANCADA_MEDIA.get()), DISSECACAO);
        registro.addRecipeCatalyst(new ItemStack(Maquinas.MONTADORA.get()), MONTAGEM);
        registro.addRecipeCatalyst(new ItemStack(Maquinas.AJUSTE.get()), AJUSTE);
        registro.addRecipeCatalyst(new ItemStack(Maquinas.FORJA.get()), FORJA);
        // A fornalha a vapor funde as receitas de fundição do jogo base (PLAN-0006): entra na categoria do JEI.
        registro.addRecipeCatalyst(new ItemStack(Maquinas.FORNALHA.get()), mezz.jei.api.constants.RecipeTypes.SMELTING);
        registro.addRecipeCatalyst(new ItemStack(Maquinas.FORNALHA_MEDIA.get()), mezz.jei.api.constants.RecipeTypes.SMELTING);
    }

    private record Categoria(IDrawable icone) implements IRecipeCategory<ReceitaTriturador> {
        @Override
        public RecipeType<ReceitaTriturador> getRecipeType() {
            return TRITURADOR;
        }

        @Override
        public Component getTitle() {
            return Maquinas.TRITURADOR.get().getName();
        }

        @Override
        public IDrawable getIcon() {
            return icone;
        }

        @Override
        public int getWidth() {
            return 96;
        }

        @Override
        public int getHeight() {
            return 20;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder layout, ReceitaTriturador receita, IFocusGroup focos) {
            // com a quantidade (a isca pede 2 óleos, PLAN-0014)
            layout.addSlot(RecipeIngredientRole.INPUT, 1, 1).addItemStacks(java.util.Arrays.stream(receita.entrada().getItems())
                    .map(i -> i.copyWithCount(receita.quantidade())).toList());
            layout.addSlot(RecipeIngredientRole.OUTPUT, 50, 1).addItemStack(receita.resultado());
        }

        @Override
        public void draw(ReceitaTriturador receita, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
            var fonte = Minecraft.getInstance().font;
            g.drawString(fonte, "→", 28, 6, 0xFF404040, false);
            if (receita.chanceExtra() > 0) {
                g.drawString(fonte, "+" + Math.round(receita.chanceExtra() * 100) + "%", 70, 6, 0xFF404040, false);
            }
        }
    }

    /** Lavadora (PLAN-0026): o bruto e o fluido (com a quantidade em mB) → os pós. */
    private record CategoriaLavadora(IDrawable icone) implements IRecipeCategory<io.github.dyegotkrd.vaporescama.maquina.ReceitaLavadora> {
        @Override
        public RecipeType<io.github.dyegotkrd.vaporescama.maquina.ReceitaLavadora> getRecipeType() {
            return LAVADORA;
        }

        @Override
        public Component getTitle() {
            return Maquinas.LAVADORA.get().getName();
        }

        @Override
        public IDrawable getIcon() {
            return icone;
        }

        @Override
        public int getWidth() {
            return 96;
        }

        @Override
        public int getHeight() {
            return 20;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder layout, io.github.dyegotkrd.vaporescama.maquina.ReceitaLavadora receita, IFocusGroup focos) {
            layout.addSlot(RecipeIngredientRole.INPUT, 1, 1).addIngredients(receita.entrada());
            layout.addSlot(RecipeIngredientRole.INPUT, 19, 1).setFluidRenderer(1000, false, 16, 16)
                    .addFluidStack(receita.fluido().getFluid(), receita.fluido().getAmount());
            layout.addSlot(RecipeIngredientRole.OUTPUT, 60, 1).addItemStack(receita.resultado());
        }

        @Override
        public void draw(io.github.dyegotkrd.vaporescama.maquina.ReceitaLavadora receita, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
            g.drawString(Minecraft.getInstance().font, "→", 42, 6, 0xFF404040, false);
        }
    }

    /** Dissecação (PLAN-0007): a peça e tudo o que ela rende; o tier mínimo aparece quando passa de 1. */
    private record CategoriaDissecacao(IDrawable icone) implements IRecipeCategory<ReceitaDissecacao> {
        @Override
        public RecipeType<ReceitaDissecacao> getRecipeType() {
            return DISSECACAO;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("vaporescama.jei.dissecacao");
        }

        @Override
        public IDrawable getIcon() {
            return icone;
        }

        @Override
        public int getWidth() {
            return 130;
        }

        @Override
        public int getHeight() {
            return 30;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder layout, ReceitaDissecacao receita, IFocusGroup focos) {
            layout.addSlot(RecipeIngredientRole.INPUT, 1, 1).addIngredients(receita.entrada());
            for (int i = 0; i < receita.resultados().size(); i++) {
                layout.addSlot(RecipeIngredientRole.OUTPUT, 44 + 18 * i, 1).addItemStack(receita.resultados().get(i));
            }
            if (!receita.fluido().isEmpty()) { // PLAN-0030: o fluido vai para o tanque da bancada, depois dos itens
                layout.addSlot(RecipeIngredientRole.OUTPUT, 44 + 18 * receita.resultados().size(), 1).setFluidRenderer(1000, false, 16, 16)
                        .addFluidStack(receita.fluido().getFluid(), receita.fluido().getAmount());
            }
        }

        @Override
        public void draw(ReceitaDissecacao receita, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
            var fonte = Minecraft.getInstance().font;
            g.drawString(fonte, "→", 26, 6, 0xFF404040, false);
            if (receita.tierMinimo() > 1) {
                g.drawString(fonte, Component.translatable("vaporescama.jei.tier", receita.tierMinimo()), 1, 21, 0xFF404040, false);
            }
        }
    }

    /** Montagem (PLAN-0009): as partes da esquerda (cima da arma) para a direita, e a arma. */
    private record CategoriaMontagem(IDrawable icone) implements IRecipeCategory<Montagem> {
        @Override
        public RecipeType<Montagem> getRecipeType() {
            return MONTAGEM;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("vaporescama.jei.montagem");
        }

        @Override
        public IDrawable getIcon() {
            return icone;
        }

        @Override
        public int getWidth() {
            return 18 * ArmaMontadaTipo.MAX_PARTES + 40;
        }

        @Override
        public int getHeight() {
            return 20;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder layout, Montagem m, IFocusGroup focos) {
            for (int i = 0; i < m.partes().size(); i++) {
                layout.addSlot(RecipeIngredientRole.INPUT, 1 + 18 * i, 1).addItemStacks(m.partes().get(i));
            }
            layout.addSlot(RecipeIngredientRole.OUTPUT, getWidth() - 18, 1).addItemStack(m.arma());
        }

        @Override
        public void draw(Montagem m, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
            g.drawString(Minecraft.getInstance().font, "→", getWidth() - 30, 6, 0xFF404040, false);
        }
    }

    /** Ajuste (PLAN-0009): equipamento e material, e o equipamento com o reforço. */
    private record CategoriaAjuste(IDrawable icone) implements IRecipeCategory<Ajuste> {
        @Override
        public RecipeType<Ajuste> getRecipeType() {
            return AJUSTE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("vaporescama.jei.ajuste");
        }

        @Override
        public IDrawable getIcon() {
            return icone;
        }

        @Override
        public int getWidth() {
            return 96;
        }

        @Override
        public int getHeight() {
            return 20;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder layout, Ajuste a, IFocusGroup focos) {
            layout.addSlot(RecipeIngredientRole.INPUT, 1, 1).addItemStack(a.equipamento());
            layout.addSlot(RecipeIngredientRole.INPUT, 25, 1).addItemStack(a.material());
            layout.addSlot(RecipeIngredientRole.OUTPUT, 78, 1).addItemStack(a.resultado());
        }

        @Override
        public void draw(Ajuste a, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
            var fonte = Minecraft.getInstance().font;
            g.drawString(fonte, "+", 19, 6, 0xFF404040, false);
            g.drawString(fonte, "→", 55, 6, 0xFF404040, false);
        }
    }

    /** Forja (PLAN-0041): molde, lingotes com a quantidade e a parte. */
    private record CategoriaForja(IDrawable icone) implements IRecipeCategory<io.github.dyegotkrd.vaporescama.forja.ReceitaForja> {
        @Override
        public RecipeType<io.github.dyegotkrd.vaporescama.forja.ReceitaForja> getRecipeType() {
            return FORJA;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("vaporescama.jei.forja");
        }

        @Override
        public IDrawable getIcon() {
            return icone;
        }

        @Override
        public int getWidth() {
            return 96;
        }

        @Override
        public int getHeight() {
            return 20;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder layout, io.github.dyegotkrd.vaporescama.forja.ReceitaForja r, IFocusGroup focos) {
            layout.addSlot(RecipeIngredientRole.INPUT, 1, 1).addIngredients(r.molde());
            layout.addSlot(RecipeIngredientRole.INPUT, 25, 1).addItemStacks(java.util.Arrays.stream(r.entrada().getItems())
                    .map(i -> i.copyWithCount(r.quantidade())).toList());
            layout.addSlot(RecipeIngredientRole.OUTPUT, 78, 1).addItemStack(r.resultado());
        }

        @Override
        public void draw(io.github.dyegotkrd.vaporescama.forja.ReceitaForja r, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
            var fonte = Minecraft.getInstance().font;
            g.drawString(fonte, "+", 19, 6, 0xFF404040, false);
            g.drawString(fonte, "→", 55, 6, 0xFF404040, false);
        }
    }
}
