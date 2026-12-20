package dev.mekassembler.recipe;

import dev.mekassembler.registry.ModRegistries;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Cache per RecipeManager (client and server separately): sorted recipe list and
 * "is this a valid input at all?" lookups for hoppers/AE2/pipes.
 */
public final class RecipeCache {

    private static final Map<RecipeManager, RecipeCache> CACHES = Collections.synchronizedMap(new WeakHashMap<>());
    private static final AtomicInteger GENERATION = new AtomicInteger();

    private final List<RecipeHolder<AssemblerRecipe>> sorted;
    // index = machine tier (1..3); an input is valid if a recipe with tier <= that tier uses it
    private final List<Map<Item, Boolean>> validItems = tierMaps();
    private final List<Map<Fluid, Boolean>> validFluids = tierMaps();
    private final List<Map<Chemical, Boolean>> validChemicals = tierMaps();
    private final List<Map<Item, Boolean>> validCatalysts = tierMaps();

    private static <K> List<Map<K, Boolean>> tierMaps() {
        List<Map<K, Boolean>> maps = new ArrayList<>(4);
        for (int i = 0; i <= 3; i++) {
            maps.add(new ConcurrentHashMap<>());
        }
        return maps;
    }

    private static int clampTier(int tier) {
        return Math.max(1, Math.min(3, tier));
    }

    private RecipeCache(RecipeManager manager, RegistryAccess registries) {
        List<RecipeHolder<AssemblerRecipe>> own = manager.getAllRecipesFor(ModRegistries.ASSEMBLING.get());
        List<RecipeHolder<AssemblerRecipe>> list = new ArrayList<>(own);
        // automatically imported Avaritia recipes (see AvaritiaImport / config "avaritiaImport")
        list.addAll(AvaritiaImport.convert(manager, registries, own));
        // biggest/most specific recipes first, so subset recipes don't "win"
        list.sort(Comparator.comparingLong((RecipeHolder<AssemblerRecipe> h) -> h.value().complexity()).reversed());
        this.sorted = List.copyOf(list);
    }

    public static RecipeCache get(Level level) {
        RecipeManager manager = level.getRecipeManager();
        return CACHES.computeIfAbsent(manager, m -> new RecipeCache(m, level.registryAccess()));
    }

    public static void invalidateAll() {
        CACHES.clear();
        GENERATION.incrementAndGet();
    }

    /** Used by block entities to drop their cached recipe after /reload. */
    public static int generation() {
        return GENERATION.get();
    }

    public List<RecipeHolder<AssemblerRecipe>> recipes() {
        return sorted;
    }

    public boolean isItemInput(ItemStack stack, int machineTier) {
        if (stack.isEmpty()) {
            return false;
        }
        int t = clampTier(machineTier);
        return validItems.get(t).computeIfAbsent(stack.getItem(), item -> sorted.stream()
                .filter(h -> h.value().tier() <= t)
                .anyMatch(h -> h.value().itemInputs().stream().anyMatch(si -> si.ingredient().test(stack))));
    }

    public boolean isFluidInput(FluidStack stack, int machineTier) {
        if (stack.isEmpty()) {
            return false;
        }
        int t = clampTier(machineTier);
        return validFluids.get(t).computeIfAbsent(stack.getFluid(), fluid -> sorted.stream()
                .filter(h -> h.value().tier() <= t)
                .anyMatch(h -> h.value().fluidInputs().stream().anyMatch(fi -> fi.ingredient().test(stack))));
    }

    /** May this item go into the catalyst slot of a machine of this tier? */
    public boolean isCatalyst(ItemStack stack, int machineTier) {
        if (stack.isEmpty()) {
            return false;
        }
        int t = clampTier(machineTier);
        return validCatalysts.get(t).computeIfAbsent(stack.getItem(), item -> sorted.stream()
                .filter(h -> h.value().tier() <= t && h.value().hasCatalyst())
                .anyMatch(h -> h.value().catalyst().test(stack)));
    }

    public boolean isChemicalInput(ChemicalStack stack, int machineTier) {
        if (stack.isEmpty()) {
            return false;
        }
        int t = clampTier(machineTier);
        return validChemicals.get(t).computeIfAbsent(stack.getChemical(), chem -> sorted.stream()
                .filter(h -> h.value().tier() <= t)
                .anyMatch(h -> h.value().chemicalInputs().stream().anyMatch(ci -> ci.test(stack))));
    }
}
