package dev.mekassembler.compat.jei;

import dev.mekassembler.MekAssembler;
import dev.mekassembler.client.GuiAssembler;
import dev.mekassembler.AssemblerConfig;
import dev.mekassembler.compat.avaritia.AvaritiaTables;
import dev.mekassembler.recipe.AssemblerRecipe;
import mezz.jei.api.runtime.IJeiRuntime;
import dev.mekassembler.recipe.RecipeCache;
import dev.mekassembler.registry.AssemblerBlocks;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.List;

@JeiPlugin
public class AssemblerJeiPlugin implements IModPlugin {

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static final RecipeType<RecipeHolder<AssemblerRecipe>> TYPE =
            new RecipeType<>(MekAssembler.rl("assembling"), (Class) RecipeHolder.class);

    @Override
    public ResourceLocation getPluginUid() {
        return MekAssembler.rl("jei_plugin");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new AssemblerJeiCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        // own recipes + automatically imported Avaritia recipes
        List<RecipeHolder<AssemblerRecipe>> recipes = RecipeCache.get(level).recipes()
                .stream()
                .sorted(java.util.Comparator.comparingInt(h -> h.value().tier()))
                .toList();
        registration.addRecipes(TYPE, recipes);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(AssemblerBlocks.BASIC_ASSEMBLER.asItem()), TYPE);
        registration.addRecipeCatalyst(new ItemStack(AssemblerBlocks.ADVANCED_ASSEMBLER.asItem()), TYPE);
        registration.addRecipeCatalyst(new ItemStack(AssemblerBlocks.ELITE_ASSEMBLER.asItem()), TYPE);
    }

    /** Config "disableAvaritiaTables": hide Avaritia's table recipe pages (the recipes are shown for the Assembler). */
    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        if (!AvaritiaTables.isEnabled()) {
            return;
        }
        var recipeManager = runtime.getRecipeManager();
        recipeManager.createRecipeCategoryLookup().get()
                .map(category -> category.getRecipeType())
                .filter(type -> AvaritiaTables.matchesAny(type.getUid(), AssemblerConfig.AVARITIA.hiddenJeiCategories.get()))
                .toList()
                .forEach(recipeManager::hideRecipeCategory);
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        // "+" button: move ingredients from the inventory into the open Assembler
        registration.addRecipeTransferHandler(new AssemblerTransferHandler(registration.getTransferHelper()), TYPE);
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        // clicking the Mekanism progress arrow opens the recipe category
        registration.addRecipeClickArea(GuiAssembler.class, GuiAssembler.PROGRESS_X, GuiAssembler.PROGRESS_Y, 32, 8, TYPE);
    }
}
