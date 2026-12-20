package dev.mekassembler.recipe;

import mekanism.api.chemical.ChemicalStack;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/**
 * Snapshot of the machine contents: item input slots, fluid and chemical input tanks, catalyst slot.
 */
public record AssemblerRecipeInput(List<ItemStack> items, List<FluidStack> fluids, List<ChemicalStack> chemicals, ItemStack catalyst)
        implements RecipeInput {

    @Override
    public ItemStack getItem(int index) {
        return items.get(index);
    }

    @Override
    public int size() {
        return items.size();
    }
}
