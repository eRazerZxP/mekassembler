package dev.mekassembler.recipe;

import mekanism.api.chemical.ChemicalStack;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Shapeless matching with counts: positions don't matter, counts may be spread over
 * several slots/tanks. The result is a plan of what is taken from which slot/tank.
 */
public final class RecipeMatcher {

    public record Plan(int[] itemConsume, int[] fluidConsume, long[] chemicalConsume) {}

    /**
     * EXACT: the slots hold exactly the ingredients for ONE run (typical for AE2 in blocking mode).
     * TYPES: the ingredients are enough for at least one run AND every item type in the slots belongs to the recipe
     *        (counts don't matter - 64 of everything gives as many runs as possible).
     * ANY:   the ingredients are enough, the rest doesn't matter (for the already chosen recipe while processing).
     */
    public enum Mode { EXACT, TYPES, ANY }

    @Nullable
    public static Plan match(AssemblerRecipe recipe, AssemblerRecipeInput input) {
        return match(recipe, input, Mode.ANY);
    }

    @Nullable
    public static Plan match(AssemblerRecipe recipe, AssemblerRecipeInput input, Mode mode) {
        // ---- catalyst (only checked, not consumed) ----
        if (recipe.hasCatalyst() && !recipe.catalyst().test(input.catalyst())) {
            return null;
        }

        // ---- Items ----
        List<ItemStack> items = input.items();
        int[] itemRemaining = new int[items.size()];
        int[] itemConsume = new int[items.size()];
        for (int i = 0; i < items.size(); i++) {
            itemRemaining[i] = items.get(i).getCount();
        }
        for (SizedIngredient ing : recipe.itemInputs()) {
            int need = ing.count();
            for (int s = 0; s < items.size() && need > 0; s++) {
                ItemStack stack = items.get(s);
                if (itemRemaining[s] <= 0 || stack.isEmpty() || !ing.ingredient().test(stack)) {
                    continue;
                }
                int take = Math.min(need, itemRemaining[s]);
                itemRemaining[s] -= take;
                itemConsume[s] += take;
                need -= take;
            }
            if (need > 0) {
                return null;
            }
        }
        if (mode == Mode.EXACT) {
            for (int r : itemRemaining) {
                if (r > 0) {
                    return null;
                }
            }
        } else if (mode == Mode.TYPES) {
            // every item type in the slots must match an ingredient - otherwise it is a different recipe
            for (ItemStack stack : items) {
                if (!stack.isEmpty() && recipe.itemInputs().stream().noneMatch(si -> si.ingredient().test(stack))) {
                    return null;
                }
            }
        }

        // ---- fluids ----
        List<FluidStack> fluids = input.fluids();
        int[] fluidRemaining = new int[fluids.size()];
        int[] fluidConsume = new int[fluids.size()];
        for (int i = 0; i < fluids.size(); i++) {
            fluidRemaining[i] = fluids.get(i).getAmount();
        }
        for (SizedFluidIngredient ing : recipe.fluidInputs()) {
            int need = ing.amount();
            for (int t = 0; t < fluids.size() && need > 0; t++) {
                FluidStack stack = fluids.get(t);
                if (fluidRemaining[t] <= 0 || stack.isEmpty() || !ing.ingredient().test(stack)) {
                    continue;
                }
                int take = Math.min(need, fluidRemaining[t]);
                fluidRemaining[t] -= take;
                fluidConsume[t] += take;
                need -= take;
            }
            if (need > 0) {
                return null;
            }
        }

        // ---- chemicals ----
        List<ChemicalStack> chems = input.chemicals();
        long[] chemRemaining = new long[chems.size()];
        long[] chemConsume = new long[chems.size()];
        for (int i = 0; i < chems.size(); i++) {
            chemRemaining[i] = chems.get(i).getAmount();
        }
        for (ChemicalIngredient ing : recipe.chemicalInputs()) {
            long need = ing.amount();
            for (int t = 0; t < chems.size() && need > 0; t++) {
                ChemicalStack stack = chems.get(t);
                if (chemRemaining[t] <= 0 || stack.isEmpty() || !ing.test(stack)) {
                    continue;
                }
                long take = Math.min(need, chemRemaining[t]);
                chemRemaining[t] -= take;
                chemConsume[t] += take;
                need -= take;
            }
            if (need > 0) {
                return null;
            }
        }

        return new Plan(itemConsume, fluidConsume, chemConsume);
    }

    private RecipeMatcher() {}
}
