package dev.mekassembler.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.mekassembler.registry.ModRegistries;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.List;
import java.util.Optional;

/**
 * Shapeless Assembler recipe (type "mekassembler:assembling").
 *
 * <pre>
 * {
 *   "type": "mekassembler:assembling",
 *   "item_inputs":     [ { "item": "minecraft:diamond", "count": 64 }, { "tag": "c:ingots/iron", "count": 128 } ],
 *   "fluid_inputs":    [ { "fluid": "minecraft:lava", "amount": 4000 } ],                 // max. 2
 *   "chemical_inputs": [ { "chemical": "mekanism:hydrogen", "amount": 1000 } ],          // max. 2
 *   "item_output":     { "id": "minecraft:nether_star", "count": 1 },                     // optional
 *   "fluid_output":    { "id": "minecraft:water", "amount": 1000 },                       // optional
 *   "chemical_output": { "chemical": "mekanism:oxygen", "amount": 500 },                  // optional
 *   "catalyst":        { "item": "ae2:silicon_press" },                                   // optional, NOT consumed
 *   "tier": 2,                                                                            // 1 = Basic, 2 = Advanced, 3 = Elite (default 1)
 *   "duration": 400,
 *   "energy_per_tick": 2000
 * }
 * </pre>
 */
public record AssemblerRecipe(
        List<SizedIngredient> itemInputs,
        List<SizedFluidIngredient> fluidInputs,
        List<ChemicalIngredient> chemicalInputs,
        ItemStack itemOutput,
        FluidStack fluidOutput,
        ChemicalStack chemicalOutput,
        int duration,
        long energyPerTick,
        int tier,
        Ingredient catalyst
) implements Recipe<AssemblerRecipeInput> {

    public static final int MAX_ITEM_INPUTS = 36;
    public static final int MAX_FLUID_INPUTS = 2;
    public static final int MAX_CHEMICAL_INPUTS = 2;

    /** Chemical output: { "chemical": "...", "amount": 123 } */
    public static final Codec<ChemicalStack> CHEMICAL_OUTPUT_CODEC = RecordCodecBuilder.create(i -> i.group(
            Chemical.HOLDER_CODEC.fieldOf("chemical").forGetter(ChemicalStack::getChemicalHolder),
            Codec.LONG.fieldOf("amount").forGetter(ChemicalStack::getAmount)
    ).apply(i, ChemicalStack::new));

    public static final MapCodec<AssemblerRecipe> CODEC = RecordCodecBuilder.<AssemblerRecipe>mapCodec(i -> i.group(
            SizedIngredient.FLAT_CODEC.listOf().optionalFieldOf("item_inputs", List.of()).forGetter(AssemblerRecipe::itemInputs),
            SizedFluidIngredient.FLAT_CODEC.listOf().optionalFieldOf("fluid_inputs", List.of()).forGetter(AssemblerRecipe::fluidInputs),
            ChemicalIngredient.CODEC.listOf().optionalFieldOf("chemical_inputs", List.of()).forGetter(AssemblerRecipe::chemicalInputs),
            ItemStack.CODEC.optionalFieldOf("item_output").forGetter(r -> r.itemOutput().isEmpty() ? Optional.empty() : Optional.of(r.itemOutput())),
            FluidStack.CODEC.optionalFieldOf("fluid_output").forGetter(r -> r.fluidOutput().isEmpty() ? Optional.empty() : Optional.of(r.fluidOutput())),
            CHEMICAL_OUTPUT_CODEC.optionalFieldOf("chemical_output").forGetter(r -> r.chemicalOutput().isEmpty() ? Optional.empty() : Optional.of(r.chemicalOutput())),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("duration", 200).forGetter(AssemblerRecipe::duration),
            Codec.LONG.optionalFieldOf("energy_per_tick", 100L).forGetter(AssemblerRecipe::energyPerTick),
            Codec.intRange(1, 3).optionalFieldOf("tier", 1).forGetter(AssemblerRecipe::tier),
            Ingredient.CODEC_NONEMPTY.optionalFieldOf("catalyst").forGetter(r -> r.hasCatalyst() ? Optional.of(r.catalyst()) : Optional.empty())
    ).apply(i, (items, fluids, chems, itemOut, fluidOut, chemOut, duration, energy, tier, catalyst) -> new AssemblerRecipe(
            items, fluids, chems, itemOut.orElse(ItemStack.EMPTY),
            fluidOut.orElse(FluidStack.EMPTY),
            chemOut.orElse(ChemicalStack.EMPTY),
            duration, energy, tier, catalyst.orElse(Ingredient.EMPTY)))).validate(AssemblerRecipe::validate);

    private static final StreamCodec<RegistryFriendlyByteBuf, List<SizedIngredient>> ITEM_INPUTS_STREAM =
            SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list());
    private static final StreamCodec<RegistryFriendlyByteBuf, List<SizedFluidIngredient>> FLUID_INPUTS_STREAM =
            SizedFluidIngredient.STREAM_CODEC.apply(ByteBufCodecs.list());
    private static final StreamCodec<RegistryFriendlyByteBuf, List<ChemicalIngredient>> CHEM_INPUTS_STREAM =
            ChemicalIngredient.STREAM_CODEC.apply(ByteBufCodecs.list());

    public static final StreamCodec<RegistryFriendlyByteBuf, AssemblerRecipe> STREAM_CODEC =
            StreamCodec.of(AssemblerRecipe::write, AssemblerRecipe::read);

    private static void write(RegistryFriendlyByteBuf buf, AssemblerRecipe r) {
        ITEM_INPUTS_STREAM.encode(buf, r.itemInputs());
        FLUID_INPUTS_STREAM.encode(buf, r.fluidInputs());
        CHEM_INPUTS_STREAM.encode(buf, r.chemicalInputs());
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, r.itemOutput());
        FluidStack.OPTIONAL_STREAM_CODEC.encode(buf, r.fluidOutput());
        ChemicalStack.OPTIONAL_STREAM_CODEC.encode(buf, r.chemicalOutput());
        buf.writeVarInt(r.duration());
        buf.writeVarLong(r.energyPerTick());
        buf.writeVarInt(r.tier());
        Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.catalyst());
    }

    private static AssemblerRecipe read(RegistryFriendlyByteBuf buf) {
        return new AssemblerRecipe(
                ITEM_INPUTS_STREAM.decode(buf),
                FLUID_INPUTS_STREAM.decode(buf),
                CHEM_INPUTS_STREAM.decode(buf),
                ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                FluidStack.OPTIONAL_STREAM_CODEC.decode(buf),
                ChemicalStack.OPTIONAL_STREAM_CODEC.decode(buf),
                buf.readVarInt(),
                buf.readVarLong(),
                buf.readVarInt(),
                Ingredient.CONTENTS_STREAM_CODEC.decode(buf));
    }

    private static DataResult<AssemblerRecipe> validate(AssemblerRecipe r) {
        if (r.itemInputs().isEmpty() && r.fluidInputs().isEmpty() && r.chemicalInputs().isEmpty()) {
            return DataResult.error(() -> "Assembler recipe needs at least one input");
        }
        if (r.itemInputs().size() > MAX_ITEM_INPUTS) {
            return DataResult.error(() -> "Too many item_inputs (max " + MAX_ITEM_INPUTS + ")");
        }
        if (r.fluidInputs().size() > MAX_FLUID_INPUTS) {
            return DataResult.error(() -> "Too many fluid_inputs (max " + MAX_FLUID_INPUTS + ")");
        }
        if (r.chemicalInputs().size() > MAX_CHEMICAL_INPUTS) {
            return DataResult.error(() -> "Too many chemical_inputs (max " + MAX_CHEMICAL_INPUTS + ")");
        }
        if (r.itemOutput().isEmpty() && r.fluidOutput().isEmpty() && r.chemicalOutput().isEmpty()) {
            return DataResult.error(() -> "Assembler recipe needs at least one output");
        }
        if (r.energyPerTick() < 0) {
            return DataResult.error(() -> "energy_per_tick must be >= 0");
        }
        return DataResult.success(r);
    }

    /** Sum of all ingredient counts - bigger recipes are preferred when matching. */
    public boolean hasCatalyst() {
        return !catalyst.isEmpty();
    }

    /** Recipes with a catalyst are checked first, then the biggest ones. */
    public long complexity() {
        if (hasCatalyst()) {
            return Long.MAX_VALUE / 2 + complexityWithoutCatalyst();
        }
        return complexityWithoutCatalyst();
    }

    private long complexityWithoutCatalyst() {
        long sum = 0;
        for (SizedIngredient s : itemInputs) sum += s.count();
        for (SizedFluidIngredient f : fluidInputs) sum += f.amount();
        for (ChemicalIngredient c : chemicalInputs) sum += c.amount();
        return sum + (long) (itemInputs.size() + fluidInputs.size() + chemicalInputs.size()) * 1_000_000L;
    }

    // ---------------- Recipe ----------------

    @Override
    public boolean matches(AssemblerRecipeInput input, Level level) {
        return RecipeMatcher.match(this, input) != null;
    }

    @Override
    public ItemStack assemble(AssemblerRecipeInput input, HolderLookup.Provider registries) {
        return getResultItem(registries).copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return itemOutput;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRegistries.ASSEMBLING_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRegistries.ASSEMBLING.get();
    }

    @Override
    public boolean isSpecial() {
        // don't show in the vanilla recipe book
        return true;
    }

    @Override
    public boolean showNotification() {
        return false;
    }

    public static class Serializer implements RecipeSerializer<AssemblerRecipe> {
        @Override
        public MapCodec<AssemblerRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, AssemblerRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
