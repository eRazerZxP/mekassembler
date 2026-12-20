package dev.mekassembler.registry;

import dev.mekassembler.MekAssembler;
import dev.mekassembler.recipe.AssemblerRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Non-Mekanism registrations: recipe type, serializer, creative tab.
 */
public final class ModRegistries {

    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, MekAssembler.MODID);
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, MekAssembler.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MekAssembler.MODID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<AssemblerRecipe>> ASSEMBLING =
            RECIPE_TYPES.register("assembling", () -> RecipeType.simple(MekAssembler.rl("assembling")));

    public static final DeferredHolder<RecipeSerializer<?>, AssemblerRecipe.Serializer> ASSEMBLING_SERIALIZER =
            RECIPE_SERIALIZERS.register("assembling", AssemblerRecipe.Serializer::new);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.mekassembler"))
                    .icon(() -> new ItemStack(AssemblerBlocks.ELITE_ASSEMBLER.asItem()))
                    .displayItems((params, output) -> {
                        output.accept(AssemblerBlocks.BASIC_ASSEMBLER.asItem());
                        output.accept(AssemblerBlocks.ADVANCED_ASSEMBLER.asItem());
                        output.accept(AssemblerBlocks.ELITE_ASSEMBLER.asItem());
                    })
                    .build());

    public static void register(IEventBus bus) {
        RECIPE_TYPES.register(bus);
        RECIPE_SERIALIZERS.register(bus);
        TABS.register(bus);
    }

    private ModRegistries() {}
}
