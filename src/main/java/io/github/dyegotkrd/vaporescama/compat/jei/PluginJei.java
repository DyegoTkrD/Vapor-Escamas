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

/** Receitas do triturador e da dissecação no JEI e a fornalha a vapor como catalisador da fundição. Só carrega quando o JEI está instalado. */
@JeiPlugin
public class PluginJei implements IModPlugin {
    static final RecipeType<ReceitaTriturador> TRITURADOR = RecipeType.create(VaporEscama.MODID, "triturador", ReceitaTriturador.class);
    static final RecipeType<ReceitaDissecacao> DISSECACAO = RecipeType.create(VaporEscama.MODID, "dissecacao", ReceitaDissecacao.class);

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registro) {
        registro.addRecipeCategories(new Categoria(registro.getJeiHelpers().getGuiHelper()
                .createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(Maquinas.TRITURADOR.get()))));
        registro.addRecipeCategories(new CategoriaDissecacao(registro.getJeiHelpers().getGuiHelper()
                .createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(Maquinas.BANCADA.get()))));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registro) {
        var nivel = Minecraft.getInstance().level;
        if (nivel != null) {
            registro.addRecipes(TRITURADOR, nivel.getRecipeManager().getAllRecipesFor(Maquinas.TIPO_TRITURADOR.get())
                    .stream().map(RecipeHolder::value).toList());
            registro.addRecipes(DISSECACAO, nivel.getRecipeManager().getAllRecipesFor(Maquinas.TIPO_DISSECACAO.get())
                    .stream().map(RecipeHolder::value).toList());
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registro) {
        registro.addRecipeCatalyst(new ItemStack(Maquinas.TRITURADOR.get()), TRITURADOR);
        registro.addRecipeCatalyst(new ItemStack(Maquinas.BANCADA.get()), DISSECACAO);
        // A fornalha a vapor funde as receitas de fundição do jogo base (PLAN-0006): entra na categoria do JEI.
        registro.addRecipeCatalyst(new ItemStack(Maquinas.FORNALHA.get()), mezz.jei.api.constants.RecipeTypes.SMELTING);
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
            layout.addSlot(RecipeIngredientRole.INPUT, 1, 1).addIngredients(receita.entrada());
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
}
