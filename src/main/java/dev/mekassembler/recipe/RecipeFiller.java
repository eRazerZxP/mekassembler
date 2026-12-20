package dev.mekassembler.recipe;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/**
 * Helper for the JEI "+" button: how often can the player fill the recipe from their inventory,
 * which ingredients are missing, and does it fit into the 36 input slots? Used on the client (display) and server (execution).
 */
public final class RecipeFiller {

    private RecipeFiller() {}

    /** How often the recipe can be paid in full from these stacks (max. {@code limit}). */
    public static int maxCrafts(AssemblerRecipe recipe, List<ItemStack> available, int limit) {
        int[] counts = counts(available);
        int crafts = 0;
        while (crafts < limit && consumeOnce(recipe, available, counts)) {
            crafts++;
        }
        return crafts;
    }

    /** Indices of the item ingredients missing for ONE run (empty = everything present). */
    public static List<Integer> missing(AssemblerRecipe recipe, List<ItemStack> available) {
        int[] counts = counts(available);
        List<Integer> missing = new ArrayList<>();
        List<SizedIngredient> inputs = recipe.itemInputs();
        for (int i = 0; i < inputs.size(); i++) {
            if (take(inputs.get(i), inputs.get(i).count(), available, counts) > 0) {
                missing.add(i);
            }
        }
        return missing;
    }

    /** Largest number of runs (<= wanted) whose ingredients fit into {@code slots} slots. */
    public static int fitToSlots(AssemblerRecipe recipe, int wanted, int slots) {
        for (int crafts = wanted; crafts > 0; crafts--) {
            int needed = 0;
            for (SizedIngredient si : recipe.itemInputs()) {
                ItemStack[] options = si.ingredient().getItems();
                int perSlot = options.length == 0 ? 64 : Math.max(1, Math.min(64, options[0].getMaxStackSize()));
                long total = (long) si.count() * crafts;
                needed += (int) ((total + perSlot - 1) / perSlot);
            }
            if (needed <= slots) {
                return crafts;
            }
        }
        return 0;
    }

    private static int[] counts(List<ItemStack> available) {
        int[] counts = new int[available.size()];
        for (int i = 0; i < available.size(); i++) {
            counts[i] = available.get(i).getCount();
        }
        return counts;
    }

    private static boolean consumeOnce(AssemblerRecipe recipe, List<ItemStack> available, int[] counts) {
        int[] backup = counts.clone();
        for (SizedIngredient si : recipe.itemInputs()) {
            if (take(si, si.count(), available, counts) > 0) {
                System.arraycopy(backup, 0, counts, 0, counts.length);
                return false;
            }
        }
        return true;
    }

    /** Subtracts {@code need} matching items from counts and returns how many are missing. */
    private static int take(SizedIngredient si, int need, List<ItemStack> available, int[] counts) {
        for (int i = 0; i < available.size() && need > 0; i++) {
            ItemStack stack = available.get(i);
            if (counts[i] <= 0 || stack.isEmpty() || !si.ingredient().test(stack)) {
                continue;
            }
            int t = Math.min(need, counts[i]);
            counts[i] -= t;
            need -= t;
        }
        return need;
    }
}
