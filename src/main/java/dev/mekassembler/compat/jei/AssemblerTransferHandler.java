package dev.mekassembler.compat.jei;

import dev.mekassembler.AssemblerTier;
import dev.mekassembler.MekAssembler;
import dev.mekassembler.network.FillRecipePayload;
import dev.mekassembler.recipe.AssemblerRecipe;
import dev.mekassembler.recipe.RecipeFiller;
import dev.mekassembler.registry.AssemblerContainerTypes;
import dev.mekassembler.tile.TileEntityAssembler;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * JEI "+" button in the open Assembler: moves the ingredients from the player inventory into the input slots
 * (shift click: as often as possible). Missing ingredients are highlighted red in JEI.
 * Fluids and chemicals still have to be filled through the tanks.
 */
public class AssemblerTransferHandler
        implements IRecipeTransferHandler<MekanismTileContainer<TileEntityAssembler>, RecipeHolder<AssemblerRecipe>> {

    private final IRecipeTransferHandlerHelper helper;

    public AssemblerTransferHandler(IRecipeTransferHandlerHelper helper) {
        this.helper = helper;
    }

    /**
     * JEI looks up the handler by the EXACT class of the open container. Mekanism's ContainerBuilder
     * (because of .offset(...)) creates an anonymous subclass of MekanismTileContainer - we have to
     * return that class, otherwise the "+" button does not appear.
     */
    private static final String BUILDER_CONTAINER = "mekanism.common.registration.impl.ContainerTypeDeferredRegister$ContainerBuilder$1";

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Override
    public Class<? extends MekanismTileContainer<TileEntityAssembler>> getContainerClass() {
        try {
            Class<?> cls = Class.forName(BUILDER_CONTAINER);
            if (MekanismTileContainer.class.isAssignableFrom(cls)) {
                return (Class) cls;
            }
        } catch (ClassNotFoundException ignored) {
        }
        MekAssembler.LOGGER.warn("Mekanism container class not found, the JEI \"+\" button may be unavailable");
        return (Class) MekanismTileContainer.class;
    }

    @Override
    public Optional<MenuType<MekanismTileContainer<TileEntityAssembler>>> getMenuType() {
        return Optional.of(AssemblerContainerTypes.ASSEMBLER.get());
    }

    @Override
    public RecipeType<RecipeHolder<AssemblerRecipe>> getRecipeType() {
        return AssemblerJeiPlugin.TYPE;
    }

    @Override
    public @Nullable IRecipeTransferError transferRecipe(MekanismTileContainer<TileEntityAssembler> container,
                                                         RecipeHolder<AssemblerRecipe> holder, IRecipeSlotsView slots,
                                                         Player player, boolean maxTransfer, boolean doTransfer) {
        if (!(container.getTileEntity() instanceof TileEntityAssembler tile)) {
            return helper.createInternalError();
        }
        AssemblerRecipe recipe = holder.value();

        // tier too low
        if (recipe.tier() > tile.getTier().level()) {
            return helper.createUserErrorWithTooltip(Component.translatable("mekassembler.jei.needs_tier",
                    AssemblerTier.byLevel(recipe.tier()).displayName()));
        }
        if (recipe.itemInputs().isEmpty()) {
            return helper.createUserErrorWithTooltip(Component.translatable("mekassembler.jei.no_items"));
        }

        // available: player inventory + whatever is already in the input slots (that gets moved back)
        List<ItemStack> available = new ArrayList<>(player.getInventory().items);
        available.addAll(tile.getInputStacks());
        List<Integer> missing = RecipeFiller.missing(recipe, available);
        if (!missing.isEmpty()) {
            // item inputs are the first input slots of the JEI page (tanks come after them)
            List<IRecipeSlotView> inputViews = slots.getSlotViews(RecipeIngredientRole.INPUT);
            List<IRecipeSlotView> missingViews = new ArrayList<>();
            for (int index : missing) {
                if (index < inputViews.size()) {
                    missingViews.add(inputViews.get(index));
                }
            }
            return helper.createUserErrorForMissingSlots(Component.translatable("mekassembler.jei.missing"), missingViews);
        }

        if (doTransfer) {
            PacketDistributor.sendToServer(new FillRecipePayload(holder.id(), maxTransfer));
        }
        return null;
    }
}
