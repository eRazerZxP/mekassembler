package dev.mekassembler.recipe;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import dev.mekassembler.AssemblerConfig;
import dev.mekassembler.MekAssembler;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import mekanism.api.chemical.ChemicalStack;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Converts Avaritia recipes (Extreme Crafting Table) into shapeless Assembler recipes on load.
 * <p>
 * Works without an Avaritia dependency: only {@link Recipe#getIngredients()} and
 * {@link Recipe#getResultItem} are used, which every crafting recipe provides. The shape is ignored,
 * identical ingredients are counted together (9 infinity ingots in different slots = 1 entry with count 9).
 * The tier comes from Avaritia's table tier (or the grid size), duration and energy come from the config.
 * <p>
 * Converted recipes get the ID {@code mekassembler:avaritia/<namespace>/<path>}.
 */
public final class AvaritiaImport {

    private AvaritiaImport() {}

    public static List<RecipeHolder<AssemblerRecipe>> convert(RecipeManager manager, RegistryAccess registries,
                                                              Collection<RecipeHolder<AssemblerRecipe>> existing) {
        AssemblerConfig.Avaritia cfg = AssemblerConfig.AVARITIA;
        if (!AssemblerConfig.SPEC.isLoaded() || !cfg.enabled.get()) {
            return List.of();
        }
        List<Pattern> include = cfg.includeTypes.get().stream().filter(t -> !t.isBlank()).map(AvaritiaImport::glob).toList();
        List<Pattern> exclude = cfg.excludeTypes.get().stream().filter(t -> !t.isBlank()).map(AvaritiaImport::glob).toList();
        if (include.isEmpty()) {
            return List.of();
        }

        // outputs that already have own Assembler recipes (datapack/KubeJS take priority)
        Set<Item> ownOutputs = cfg.skipIfOutputExists.get()
                ? existing.stream().map(h -> h.value().itemOutput()).filter(s -> !s.isEmpty()).map(ItemStack::getItem).collect(Collectors.toSet())
                : Set.of();

        // Signatures (ingredients + counts + catalyst) of all recipes, to detect recipes with identical ingredients.
        // Shapeless they could not be told apart - the first one found wins, the others are logged.
        Map<String, ResourceLocation> signatures = new java.util.HashMap<>();
        for (RecipeHolder<AssemblerRecipe> own : existing) {
            ResourceLocation clash = signatures.putIfAbsent(signature(own.value()), own.id());
            if (clash != null) {
                MekAssembler.LOGGER.warn("Assembler recipes {} and {} have the same ingredients - only one of them will ever be crafted. "
                        + "Give one of them a catalyst or different counts.", clash, own.id());
            }
        }

        List<RecipeHolder<AssemblerRecipe>> result = new ArrayList<>();
        int skipped = 0;
        for (RecipeHolder<?> holder : manager.getRecipes()) {
            Recipe<?> recipe = holder.value();
            if (!matches(recipe, include) || matches(recipe, exclude)) {
                continue;
            }
            try {
                AssemblerRecipe converted = convert(recipe, registries, cfg);
                if (converted == null || ownOutputs.contains(converted.itemOutput().getItem())) {
                    skipped++;
                    continue;
                }
                ResourceLocation src = holder.id();
                ResourceLocation clash = signatures.putIfAbsent(signature(converted), src);
                if (clash != null) {
                    skipped++;
                    MekAssembler.LOGGER.warn("Avaritia recipe {} has the same ingredients as {} and is skipped "
                            + "(indistinguishable when shapeless - write an own Assembler recipe if needed)", src, clash);
                    continue;
                }
                ResourceLocation id = MekAssembler.rl("avaritia/" + src.getNamespace() + "/" + src.getPath());
                result.add(new RecipeHolder<>(id, converted));
            } catch (Exception e) {
                skipped++;
                MekAssembler.LOGGER.warn("Avaritia recipe {} could not be imported: {}", holder.id(), e.toString());
            }
        }
        if (!result.isEmpty() || skipped > 0) {
            MekAssembler.LOGGER.info("Avaritia import: {} recipes imported, {} skipped", result.size(), skipped);
        }
        return result;
    }

    private static boolean matches(Recipe<?> recipe, List<Pattern> patterns) {
        ResourceLocation type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
        ResourceLocation serializer = BuiltInRegistries.RECIPE_SERIALIZER.getKey(recipe.getSerializer());
        for (Pattern p : patterns) {
            if ((type != null && p.matcher(type.toString()).matches())
                    || (serializer != null && p.matcher(serializer.toString()).matches())) {
                return true;
            }
        }
        return false;
    }

    private static AssemblerRecipe convert(Recipe<?> recipe, RegistryAccess registries, AssemblerConfig.Avaritia cfg) {
        ItemStack output = recipe.getResultItem(registries);
        if (output.isEmpty()) {
            return null;
        }
        List<Ingredient> ingredients = recipe.getIngredients();

        // "no consume catalyst" recipes: the ingredient matching the result is kept -> catalyst slot
        Ingredient catalyst = Ingredient.EMPTY;
        ResourceLocation serializer = BuiltInRegistries.RECIPE_SERIALIZER.getKey(recipe.getSerializer());
        if (serializer != null && serializer.getPath().contains("no_consume_catalyst")) {
            for (Ingredient ing : ingredients) {
                if (ing != null && !ing.isEmpty() && ing.test(output)) {
                    catalyst = ing;
                    break;
                }
            }
        }

        // merge identical ingredients (compared via JSON so tags are kept)
        Map<String, Ingredient> byKey = new LinkedHashMap<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        boolean catalystRemoved = catalyst.isEmpty();
        for (Ingredient ing : ingredients) {
            if (ing == null || ing.isEmpty()) {
                continue;
            }
            if (!catalystRemoved && ing == catalyst) {
                catalystRemoved = true; // exactly one occurrence becomes the catalyst
                continue;
            }
            String key = key(ing);
            byKey.putIfAbsent(key, ing);
            counts.merge(key, 1, Integer::sum);
        }
        if (byKey.isEmpty()) {
            return null;
        }
        if (byKey.size() > AssemblerRecipe.MAX_ITEM_INPUTS) {
            MekAssembler.LOGGER.warn("Avaritia recipe for {} has {} different ingredients (max. {}), skipped",
                    BuiltInRegistries.ITEM.getKey(output.getItem()), byKey.size(), AssemblerRecipe.MAX_ITEM_INPUTS);
            return null;
        }
        List<SizedIngredient> inputs = new ArrayList<>(byKey.size());
        byKey.forEach((key, ing) -> inputs.add(new SizedIngredient(ing, counts.get(key))));

        // tier: map Avaritia's table tier (getTier()) via the config, otherwise estimate from the grid size
        int tier;
        int avaritiaTier = avaritiaTier(recipe);
        if (avaritiaTier > 0) {
            tier = cfg.mapTier(avaritiaTier);
        } else {
            int slots = ingredients.size();
            tier = slots >= cfg.tier3FromSlots.get() ? 3 : slots >= cfg.tier2FromSlots.get() ? 2 : 1;
        }

        return new AssemblerRecipe(inputs, List.of(), List.of(), output.copy(), FluidStack.EMPTY, ChemicalStack.EMPTY,
                cfg.durationFor(tier), cfg.energyFor(tier), tier, catalyst);
    }

    private static final Map<Class<?>, Method> TIER_METHODS = new ConcurrentHashMap<>();
    private static final Method NO_METHOD;

    static {
        try {
            NO_METHOD = Object.class.getMethod("hashCode");
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Re:Avaritia recipes have a public method int getTier() (1 = 3x3 ... 4 = 9x9). */
    private static int avaritiaTier(Recipe<?> recipe) {
        Method m = TIER_METHODS.computeIfAbsent(recipe.getClass(), cls -> {
            try {
                Method found = cls.getMethod("getTier");
                return found.getReturnType() == int.class ? found : NO_METHOD;
            } catch (NoSuchMethodException e) {
                return NO_METHOD;
            }
        });
        if (m == NO_METHOD) {
            return 0;
        }
        try {
            return (int) m.invoke(recipe);
        } catch (Exception e) {
            return 0;
        }
    }

    /**
     * What the machine "sees": resolved items (tags become their items, so #c:ingots/iron and
     * minecraft:iron_ingot are treated as equal) with counts, number of fluid/chemical inputs and the catalyst.
     */
    private static String signature(AssemblerRecipe r) {
        List<String> parts = new ArrayList<>();
        for (SizedIngredient si : r.itemInputs()) {
            parts.add(resolved(si.ingredient()) + "x" + si.count());
        }
        java.util.Collections.sort(parts);
        String fluidsChems = r.fluidInputs().size() + "/" + r.chemicalInputs().size();
        return String.join("|", parts) + "#" + fluidsChems + "#" + (r.hasCatalyst() ? key(r.catalyst()) : "");
    }

    private static String resolved(Ingredient ing) {
        List<String> ids = new ArrayList<>();
        for (ItemStack s : ing.getItems()) {
            ids.add(BuiltInRegistries.ITEM.getKey(s.getItem()) + s.getComponentsPatch().toString());
        }
        if (ids.isEmpty()) {
            return key(ing);
        }
        java.util.Collections.sort(ids);
        return String.join(",", ids);
    }

    private static String key(Ingredient ing) {
        JsonElement json = Ingredient.CODEC.encodeStart(JsonOps.INSTANCE, ing).result().orElse(null);
        if (json != null) {
            return json.toString();
        }
        // fallback: list of matching items
        StringBuilder sb = new StringBuilder("items:");
        for (ItemStack s : ing.getItems()) {
            sb.append(BuiltInRegistries.ITEM.getKey(s.getItem())).append(',');
        }
        return sb.toString();
    }

    /** "avaritia:*extreme*" -> Regex */
    public static Pattern glob(String glob) {
        StringBuilder re = new StringBuilder();
        for (char c : glob.trim().toCharArray()) {
            re.append(c == '*' ? ".*" : Pattern.quote(String.valueOf(c)));
        }
        return Pattern.compile(re.toString());
    }
}
