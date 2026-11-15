package io.github.dyegotkrd.vaporescama.compat.jei;

import io.github.dyegotkrd.vaporescama.VaporEscama;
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

/** Receitas do triturador no JEI e a fornalha a vapor como catalisador da fundição. Só carrega quando o JEI está instalado. */
@JeiPlugin
public class PluginJei implements IModPlugin {
    static final RecipeType<ReceitaTriturador> TRITURADOR = RecipeType.create(VaporEscama.MODID, "triturador", ReceitaTriturador.class);

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registro) {
        registro.addRecipeCategories(new Categoria(registro.getJeiHelpers().getGuiHelper()
                .createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(Maquinas.TRITURADOR.get()))));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registro) {
        var nivel = Minecraft.getInstance().level;
        if (nivel != null) {
            registro.addRecipes(TRITURADOR, nivel.getRecipeManager().getAllRecipesFor(Maquinas.TIPO_TRITURADOR.get())
                    .stream().map(RecipeHolder::value).toList());
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registro) {
        registro.addRecipeCatalyst(new ItemStack(Maquinas.TRITURADOR.get()), TRITURADOR);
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
}
