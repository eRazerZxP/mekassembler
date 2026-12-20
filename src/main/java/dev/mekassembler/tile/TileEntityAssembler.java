package dev.mekassembler.tile;

import dev.mekassembler.AssemblerConfig;
import dev.mekassembler.AssemblerTier;
import dev.mekassembler.recipe.AssemblerRecipe;
import dev.mekassembler.recipe.AssemblerRecipeInput;
import dev.mekassembler.recipe.RecipeCache;
import dev.mekassembler.recipe.RecipeFiller;
import dev.mekassembler.recipe.RecipeMatcher;
import dev.mekassembler.registry.AssemblerBlocks;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.api.Upgrade;
import mekanism.api.chemical.BasicChemicalTank;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.capabilities.fluid.BasicFluidTank;
import mekanism.common.capabilities.holder.chemical.ChemicalTankHelper;
import mekanism.common.capabilities.holder.chemical.IChemicalTankHolder;
import mekanism.common.capabilities.holder.energy.EnergyContainerHelper;
import mekanism.common.capabilities.holder.energy.IEnergyContainerHolder;
import mekanism.common.capabilities.holder.fluid.FluidTankHelper;
import mekanism.common.capabilities.holder.fluid.IFluidTankHolder;
import mekanism.common.capabilities.holder.slot.IInventorySlotHolder;
import mekanism.common.capabilities.holder.slot.InventorySlotHelper;
import mekanism.common.inventory.container.MekanismContainer;
import mekanism.common.inventory.container.sync.SyncableByteArray;
import mekanism.common.inventory.container.sync.SyncableInt;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.inventory.slot.OutputInventorySlot;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.tile.component.TileComponentConfig;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.component.config.ConfigInfo;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.component.config.slot.InventorySlotInfo;
import mekanism.common.tile.prefab.TileEntityConfigurableMachine;
import mekanism.common.util.MekanismUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The Assembler as a real Mekanism machine (TileEntityConfigurableMachine):
 * side configuration, auto-eject, redstone, security and upgrades come straight from Mekanism.
 * Only recipe lookup and processing are custom (shapeless, any number of ingredients with counts).
 */
public class TileEntityAssembler extends TileEntityConfigurableMachine {

    public static final int INPUT_SLOTS = 36;
    public static final int FLUID_INPUTS = 2;
    public static final int CHEMICAL_INPUTS = 2;
    private static final int DEFAULT_TICKS = 200;

    // ---- GUI layout (slot positions, see GuiAssembler) ----
    public static final int INPUT_X = 20, INPUT_Y = 72;
    public static final int OUTPUT_X = 127, OUTPUT_Y = 33;
    /** Catalyst slot below the progress arrow (like the presses in the AE2 Inscriber). */
    public static final int CATALYST_X = 96, CATALYST_Y = 49;

    // Careful: no field initializers! The getInitial* methods run inside the super constructor.
    private List<InputInventorySlot> inputSlots;
    private OutputInventorySlot outputSlot;
    private InputInventorySlot catalystSlot;
    private List<BasicFluidTank> fluidInputTanks;
    private BasicFluidTank fluidOutputTank;
    private List<IChemicalTank> chemicalInputTanks;
    private IChemicalTank chemicalOutputTank;
    private AssemblerEnergyContainer energyContainer;

    private int operatingTicks;
    private int baseTicksRequired;
    private int ticksRequired;
    private long recipeEnergyPerTick;
    private boolean recipeDirty;
    /** Delay after an external change before a recipe is searched (inserting by hand/pipes). */
    private int settleTicks;
    private boolean internalChange;
    /** Resolved lazily from the block, because the getInitial* methods run before the constructor body. */
    private AssemblerTier tier;
    private int recipeGeneration;
    @Nullable
    private RecipeHolder<AssemblerRecipe> currentRecipe;
    /** Recipe chosen by the player (GUI selection bar / JEI "+"), null = automatic */
    @Nullable
    private ResourceLocation selectedRecipe;

    public TileEntityAssembler(Holder<Block> block, BlockPos pos, BlockState state) {
        super(block, pos, state);
        baseTicksRequired = DEFAULT_TICKS;
        ticksRequired = DEFAULT_TICKS;
        recipeDirty = true;
        recipeGeneration = -1;

        // ---- Mekanism side configuration ----
        setupItemConfig();
        setupTankConfig(TransmissionType.FLUID, fluidInputTanks, fluidOutputTank);
        setupTankConfig(TransmissionType.CHEMICAL, chemicalInputTanks, chemicalOutputTank);
        configComponent.setupInputConfig(TransmissionType.ENERGY, energyContainer);

        ejectorComponent = new TileComponentEjector(this);
        ejectorComponent.setOutputData(configComponent, TransmissionType.ITEM, TransmissionType.FLUID, TransmissionType.CHEMICAL);
    }

    private void setupItemConfig() {
        ConfigInfo info = configComponent.getConfig(TransmissionType.ITEM);
        if (info != null) {
            List<IInventorySlot> inputs = new ArrayList<>(inputSlots);
            List<IInventorySlot> all = new ArrayList<>(inputs);
            all.add(outputSlot);
            info.addSlotInfo(DataType.INPUT, new InventorySlotInfo(true, false, inputs));
            info.addSlotInfo(DataType.OUTPUT, new InventorySlotInfo(false, true, List.<IInventorySlot>of(outputSlot)));
            info.addSlotInfo(DataType.INPUT_OUTPUT, new InventorySlotInfo(true, true, all));
        }
    }

    private void setupTankConfig(TransmissionType type, List<?> inputs, Object output) {
        ConfigInfo info = configComponent.getConfig(type);
        if (info != null) {
            info.addSlotInfo(DataType.INPUT, TileComponentConfig.createInfo(type, true, false, inputs));
            info.addSlotInfo(DataType.OUTPUT, TileComponentConfig.createInfo(type, false, true, List.of(output)));
        }
    }

    // =====================================================================
    //  Containers (created by Mekanism inside the super constructor)
    // =====================================================================

    private IContentsListener recipeListener(IContentsListener listener) {
        return () -> {
            listener.onContentsChanged();
            // Our own consumption while crafting does not trigger a new search (craft() decides that itself),
            // otherwise leftovers could start a smaller recipe
            if (!internalChange) {
                recipeDirty = true;
                settleTicks = AssemblerConfig.START_DELAY.get();
            }
        };
    }

    @NotNull
    @Override
    protected IEnergyContainerHolder getInitialEnergyContainers(IContentsListener listener) {
        EnergyContainerHelper builder = EnergyContainerHelper.forSideWithConfig(this);
        energyContainer = AssemblerEnergyContainer.input(this, listener);
        builder.addContainer(energyContainer);
        return builder.build();
    }

    @NotNull
    @Override
    protected IFluidTankHolder getInitialFluidTanks(IContentsListener listener) {
        FluidTankHelper builder = FluidTankHelper.forSideWithConfig(this);
        IContentsListener recipeListener = recipeListener(listener);
        int capacity = getTier().fluidTankCapacity();
        fluidInputTanks = new ArrayList<>(FLUID_INPUTS);
        for (int i = 0; i < FLUID_INPUTS; i++) {
            final int index = i;
            BasicFluidTank tank = BasicFluidTank.input(capacity, fluid -> canInsertFluid(index, fluid), this::isValidFluidInput, recipeListener);
            fluidInputTanks.add(tank);
            builder.addTank(tank);
        }
        fluidOutputTank = BasicFluidTank.output(capacity, listener);
        builder.addTank(fluidOutputTank);
        return builder.build();
    }

    @NotNull
    @Override
    public IChemicalTankHolder getInitialChemicalTanks(IContentsListener listener) {
        ChemicalTankHelper builder = ChemicalTankHelper.forSideWithConfig(this);
        IContentsListener recipeListener = recipeListener(listener);
        long capacity = getTier().chemicalTankCapacity();
        chemicalInputTanks = new ArrayList<>(CHEMICAL_INPUTS);
        for (int i = 0; i < CHEMICAL_INPUTS; i++) {
            final int index = i;
            IChemicalTank tank = BasicChemicalTank.inputModern(capacity, stack -> canInsertChemical(index, stack), this::isValidChemicalInput, recipeListener);
            chemicalInputTanks.add(tank);
            builder.addTank(tank);
        }
        chemicalOutputTank = BasicChemicalTank.output(capacity, listener);
        builder.addTank(chemicalOutputTank);
        return builder.build();
    }

    @NotNull
    @Override
    protected IInventorySlotHolder getInitialInventory(IContentsListener listener) {
        InventorySlotHelper builder = InventorySlotHelper.forSideWithConfig(this);
        IContentsListener recipeListener = recipeListener(listener);
        inputSlots = new ArrayList<>(INPUT_SLOTS);
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 9; col++) {
                InputInventorySlot slot = InputInventorySlot.at(this::isValidItemInput, recipeListener, INPUT_X + col * 18, INPUT_Y + row * 18);
                inputSlots.add(builder.addSlot(slot));
            }
        }
        outputSlot = builder.addSlot(OutputInventorySlot.at(listener, OUTPUT_X, OUTPUT_Y));
        // Catalyst: can only be inserted by hand (not part of any side config -> pipes/AE2 can't reach it)
        catalystSlot = builder.addSlot(InputInventorySlot.at(this::isValidCatalyst, recipeListener, CATALYST_X, CATALYST_Y));
        return builder.build();
    }

    // =====================================================================
    //  Processing
    // =====================================================================

    @Override
    protected boolean onUpdateServer() {
        boolean sendUpdatePacket = super.onUpdateServer();

        if (recipeGeneration != RecipeCache.generation()) {
            recipeGeneration = RecipeCache.generation();
            recipeDirty = true;
        }
        if (recipeDirty) {
            if (settleTicks > 0) {
                // Items are still being inserted: wait, so a partial recipe does not start
                // before all ingredients of the intended recipe are in the slots
                settleTicks--;
                setActive(false);
                return sendUpdatePacket;
            }
            recipeDirty = false;
            findRecipe();
        }

        boolean active = false;
        if (currentRecipe == null) {
            operatingTicks = 0;
        } else if (canFunction()) {
            AssemblerRecipe recipe = currentRecipe.value();
            if (canOutput(recipe)) {
                long energyPerTick = energyContainer.getEnergyPerTick();
                if (energyContainer.getEnergy() >= energyPerTick) {
                    energyContainer.extract(energyPerTick, Action.EXECUTE, AutomationType.INTERNAL);
                    active = true;
                    operatingTicks++;
                    if (operatingTicks >= ticksRequired) {
                        operatingTicks = 0;
                        craft(recipe);
                    }
                }
            }
        }
        setActive(active);
        return sendUpdatePacket;
    }

    private AssemblerRecipeInput buildInput() {
        List<ItemStack> items = new ArrayList<>(INPUT_SLOTS);
        for (InputInventorySlot slot : inputSlots) {
            items.add(slot.getStack());
        }
        List<FluidStack> fluids = new ArrayList<>(FLUID_INPUTS);
        for (BasicFluidTank tank : fluidInputTanks) {
            fluids.add(tank.getFluid());
        }
        List<ChemicalStack> chemicals = new ArrayList<>(CHEMICAL_INPUTS);
        for (IChemicalTank tank : chemicalInputTanks) {
            chemicals.add(tank.getStack());
        }
        return new AssemblerRecipeInput(items, fluids, chemicals, catalystSlot.getStack());
    }

    private void findRecipe() {
        if (level == null) {
            return;
        }
        setRecipe(chooseRecipe(candidates(), buildInput()));
    }

    /**
     * All recipes possible with the current contents: the tier fits, the ingredients are enough for at least
     * one run and every item type in the slots belongs to the recipe. Also runs on the client (selection bar).
     */
    public List<RecipeHolder<AssemblerRecipe>> candidates() {
        if (level == null) {
            return List.of();
        }
        AssemblerRecipeInput input = buildInput();
        if (input.items().stream().allMatch(ItemStack::isEmpty) && input.fluids().stream().allMatch(FluidStack::isEmpty)
                && input.chemicals().stream().allMatch(ChemicalStack::isEmpty)) {
            return List.of();
        }
        int machineTier = getTier().level();
        List<RecipeHolder<AssemblerRecipe>> result = new ArrayList<>();
        for (RecipeHolder<AssemblerRecipe> holder : RecipeCache.get(level).recipes()) {
            if (holder.value().tier() <= machineTier && RecipeMatcher.match(holder.value(), input, RecipeMatcher.Mode.TYPES) != null) {
                result.add(holder);
            }
        }
        return result;
    }

    /**
     * Which of the possible recipes runs:
     * 1. the one chosen by the player (selection bar / JEI "+"), if possible
     * 2. a recipe whose ingredients are present EXACTLY once - this way AE2 (blocking mode) always gets the pattern output
     * 3. the only possible recipe
     * Otherwise nothing: with several options the player has to choose.
     */
    @Nullable
    private RecipeHolder<AssemblerRecipe> chooseRecipe(List<RecipeHolder<AssemblerRecipe>> candidates, AssemblerRecipeInput input) {
        if (candidates.isEmpty()) {
            return null;
        }
        if (selectedRecipe != null) {
            for (RecipeHolder<AssemblerRecipe> holder : candidates) {
                if (holder.id().equals(selectedRecipe)) {
                    return holder;
                }
            }
        }
        for (RecipeHolder<AssemblerRecipe> holder : candidates) {
            if (RecipeMatcher.match(holder.value(), input, RecipeMatcher.Mode.EXACT) != null) {
                return holder;
            }
        }
        return candidates.size() == 1 ? candidates.getFirst() : null;
    }

    // ---- for Jade ----

    @Nullable
    public RecipeHolder<AssemblerRecipe> getCurrentRecipe() {
        return currentRecipe;
    }

    public int getOperatingTicks() {
        return operatingTicks;
    }

    public int getTicksRequired() {
        return ticksRequired;
    }

    /** Usage per tick in Joules (including upgrades) */
    public long getEnergyUsage() {
        return energyContainer.getEnergyPerTick();
    }

    @Nullable
    public ResourceLocation getSelectedRecipe() {
        return selectedRecipe;
    }

    /** Set the selection (null = automatic). Sent by the client via packet. */
    public void setSelectedRecipe(@Nullable ResourceLocation id) {
        if (!Objects.equals(selectedRecipe, id)) {
            selectedRecipe = id;
            recipeDirty = true;
            settleTicks = 0;
            markForSave();
        }
    }

    /** For the JEI transfer: current contents of the input slots. */
    public List<ItemStack> getInputStacks() {
        List<ItemStack> list = new ArrayList<>(INPUT_SLOTS);
        for (InputInventorySlot slot : inputSlots) {
            list.add(slot.getStack());
        }
        return list;
    }


    private void setRecipe(@Nullable RecipeHolder<AssemblerRecipe> holder) {
        ResourceLocation oldId = currentRecipe == null ? null : currentRecipe.id();
        ResourceLocation newId = holder == null ? null : holder.id();
        currentRecipe = holder;
        // only reset progress on a real recipe change (not on the first lookup after loading)
        if (oldId != null && !Objects.equals(oldId, newId)) {
            operatingTicks = 0;
        }
        baseTicksRequired = holder == null ? DEFAULT_TICKS : scaledDuration(holder.value().duration());
        recipeEnergyPerTick = holder == null ? 0 : holder.value().energyPerTick();
        ticksRequired = Math.max(1, MekanismUtils.getTicks(this, baseTicksRequired));
        energyContainer.updateEnergyPerTick();
    }

    /** Recipe duration divided by the tier's speed multiplier (speed upgrades are applied afterwards). */
    private int scaledDuration(int duration) {
        return Math.max(1, (int) Math.round(duration / getTier().speedMultiplier()));
    }

    private boolean canOutput(AssemblerRecipe recipe) {
        ItemStack itemOut = recipe.itemOutput();
        if (!itemOut.isEmpty() && !outputSlot.insertItem(itemOut.copy(), Action.SIMULATE, AutomationType.INTERNAL).isEmpty()) {
            return false;
        }
        FluidStack fluidOut = recipe.fluidOutput();
        if (!fluidOut.isEmpty() && !fluidOutputTank.insert(fluidOut.copy(), Action.SIMULATE, AutomationType.INTERNAL).isEmpty()) {
            return false;
        }
        ChemicalStack chemOut = recipe.chemicalOutput();
        return chemOut.isEmpty() || chemicalOutputTank.insert(chemOut.copy(), Action.SIMULATE, AutomationType.INTERNAL).isEmpty();
    }

    // =====================================================================
    //  JEI "+" button: insert ingredients from the player inventory
    // =====================================================================

    /**
     * Moves everything in the input slots back to the inventory, then inserts the ingredients for
     * {@code recipe} (once, or with shift as often as inventory and slots allow).
     */
    public void fillFromPlayer(Player player, RecipeHolder<AssemblerRecipe> holder, boolean max) {
        AssemblerRecipe recipe = holder.value();
        if (recipe.tier() > getTier().level()) {
            return;
        }
        setSelectedRecipe(holder.id());
        Inventory inv = player.getInventory();
        // 1. empty the input slots (back into the inventory)
        for (InputInventorySlot slot : inputSlots) {
            if (!slot.isEmpty()) {
                ItemStack back = slot.getStack().copy();
                slot.setEmpty();
                inv.placeItemBackInInventory(back);
            }
        }
        // 2. how many times?
        int crafts = RecipeFiller.maxCrafts(recipe, inv.items, max ? 64 * INPUT_SLOTS : 1);
        crafts = RecipeFiller.fitToSlots(recipe, crafts, INPUT_SLOTS);
        if (crafts <= 0) {
            return;
        }
        // 3. move ingredients from the inventory into the slots
        for (SizedIngredient si : recipe.itemInputs()) {
            int need = si.count() * crafts;
            for (int i = 0; i < inv.items.size() && need > 0; i++) {
                ItemStack stack = inv.items.get(i);
                if (stack.isEmpty() || !si.ingredient().test(stack)) {
                    continue;
                }
                ItemStack moving = stack.split(Math.min(need, stack.getCount()));
                need -= moving.getCount();
                for (InputInventorySlot slot : inputSlots) {
                    if (moving.isEmpty()) {
                        break;
                    }
                    moving = slot.insertItem(moving, Action.EXECUTE, AutomationType.INTERNAL);
                }
                if (!moving.isEmpty()) {
                    need += moving.getCount();
                    inv.placeItemBackInInventory(moving);
                }
            }
        }
        inv.setChanged();
        player.containerMenu.broadcastChanges();
    }

    // =====================================================================
    //  Fill/empty tanks with the mouse (bucket, Mekanism tank, ... on the cursor)
    // =====================================================================

    /**
     * tank: 0/1 fluid input, 2/3 chemical input, 4 fluid output, 5 chemical output.
     * Input tank: left click = empty the container into the tank, right click = back into the container.
     * Output tank: fill the container from the tank.
     */
    public void handleTankClick(Player player, int tank, boolean rightClick) {
        ItemStack carried = player.containerMenu.getCarried();
        if (carried.isEmpty()) {
            return;
        }
        ItemStack one = carried.copyWithCount(1);
        ItemStack result = null;
        if (tank >= 0 && tank < FLUID_INPUTS) {
            result = rightClick ? fluidToItem(one, fluidInputTanks.get(tank)) : fluidToTank(one, fluidInputTanks.get(tank));
        } else if (tank >= 2 && tank < 2 + CHEMICAL_INPUTS) {
            IChemicalTank t = chemicalInputTanks.get(tank - 2);
            result = rightClick ? chemicalToItem(one, t) : chemicalToTank(one, t);
        } else if (tank == 4) {
            result = fluidToItem(one, fluidOutputTank);
        } else if (tank == 5) {
            result = chemicalToItem(one, chemicalOutputTank);
        }
        if (result == null) {
            return;
        }
        // replace the container on the cursor (stacked containers: take one, result goes to the inventory)
        if (carried.getCount() == 1) {
            player.containerMenu.setCarried(result);
        } else {
            carried.shrink(1);
            if (!result.isEmpty() && !player.getInventory().add(result)) {
                player.drop(result, false);
            }
        }
        player.containerMenu.broadcastChanges();
        markForSave();
    }

    @Nullable
    private static ItemStack fluidToTank(ItemStack one, BasicFluidTank tank) {
        IFluidHandlerItem handler = one.getCapability(Capabilities.FluidHandler.ITEM);
        if (handler == null || handler.getTanks() == 0) {
            return null;
        }
        FluidStack contained = handler.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.SIMULATE);
        if (contained.isEmpty()) {
            return null;
        }
        FluidStack remainder = tank.insert(contained, Action.SIMULATE, AutomationType.MANUAL);
        int accepted = contained.getAmount() - remainder.getAmount();
        if (accepted <= 0) {
            return null;
        }
        // buckets can only be emptied completely -> drain returns nothing if not everything fits
        FluidStack drained = handler.drain(contained.copyWithAmount(accepted), IFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty()) {
            return null;
        }
        tank.insert(drained, Action.EXECUTE, AutomationType.MANUAL);
        return handler.getContainer();
    }

    @Nullable
    private static ItemStack fluidToItem(ItemStack one, BasicFluidTank tank) {
        if (tank.isEmpty()) {
            return null;
        }
        IFluidHandlerItem handler = one.getCapability(Capabilities.FluidHandler.ITEM);
        if (handler == null) {
            return null;
        }
        int fill = handler.fill(tank.getFluid().copy(), IFluidHandler.FluidAction.SIMULATE);
        if (fill <= 0) {
            return null;
        }
        FluidStack extracted = tank.extract(fill, Action.SIMULATE, AutomationType.MANUAL);
        // buckets only take exactly 1000 mB
        if (extracted.getAmount() < fill) {
            return null;
        }
        extracted = tank.extract(fill, Action.EXECUTE, AutomationType.MANUAL);
        handler.fill(extracted, IFluidHandler.FluidAction.EXECUTE);
        return handler.getContainer();
    }

    @Nullable
    private static ItemStack chemicalToTank(ItemStack one, IChemicalTank tank) {
        IChemicalHandler handler = mekanism.common.capabilities.Capabilities.CHEMICAL.getCapability(one);
        if (handler == null) {
            return null;
        }
        ChemicalStack contained = handler.extractChemical(Long.MAX_VALUE, Action.SIMULATE);
        if (contained.isEmpty()) {
            return null;
        }
        ChemicalStack remainder = tank.insert(contained, Action.SIMULATE, AutomationType.MANUAL);
        long accepted = contained.getAmount() - remainder.getAmount();
        if (accepted <= 0) {
            return null;
        }
        ChemicalStack extracted = handler.extractChemical(accepted, Action.EXECUTE);
        tank.insert(extracted, Action.EXECUTE, AutomationType.MANUAL);
        return one;
    }

    @Nullable
    private static ItemStack chemicalToItem(ItemStack one, IChemicalTank tank) {
        if (tank.isEmpty()) {
            return null;
        }
        IChemicalHandler handler = mekanism.common.capabilities.Capabilities.CHEMICAL.getCapability(one);
        if (handler == null) {
            return null;
        }
        ChemicalStack inTank = tank.getStack().copy();
        ChemicalStack remainder = handler.insertChemical(inTank, Action.SIMULATE);
        long accepted = inTank.getAmount() - remainder.getAmount();
        if (accepted <= 0) {
            return null;
        }
        ChemicalStack extracted = tank.extract(accepted, Action.EXECUTE, AutomationType.MANUAL);
        handler.insertChemical(extracted, Action.EXECUTE);
        return one;
    }

    private void craft(AssemblerRecipe recipe) {
        internalChange = true;
        try {
            craftInternal(recipe);
        } finally {
            internalChange = false;
        }
    }

    private void craftInternal(AssemblerRecipe recipe) {
        RecipeMatcher.Plan plan = RecipeMatcher.match(recipe, buildInput());
        if (plan == null || !canOutput(recipe)) {
            recipeDirty = true;
            return;
        }
        for (int i = 0; i < INPUT_SLOTS; i++) {
            if (plan.itemConsume()[i] > 0) {
                inputSlots.get(i).extractItem(plan.itemConsume()[i], Action.EXECUTE, AutomationType.INTERNAL);
            }
        }
        for (int i = 0; i < FLUID_INPUTS; i++) {
            if (plan.fluidConsume()[i] > 0) {
                fluidInputTanks.get(i).extract(plan.fluidConsume()[i], Action.EXECUTE, AutomationType.INTERNAL);
            }
        }
        for (int i = 0; i < CHEMICAL_INPUTS; i++) {
            if (plan.chemicalConsume()[i] > 0) {
                chemicalInputTanks.get(i).extract(plan.chemicalConsume()[i], Action.EXECUTE, AutomationType.INTERNAL);
            }
        }
        if (!recipe.itemOutput().isEmpty()) {
            outputSlot.insertItem(recipe.itemOutput().copy(), Action.EXECUTE, AutomationType.INTERNAL);
        }
        if (!recipe.fluidOutput().isEmpty()) {
            fluidOutputTank.insert(recipe.fluidOutput().copy(), Action.EXECUTE, AutomationType.INTERNAL);
        }
        if (!recipe.chemicalOutput().isEmpty()) {
            chemicalOutputTank.insert(recipe.chemicalOutput().copy(), Action.EXECUTE, AutomationType.INTERNAL);
        }
        markForSave();
        // Keep going with the same recipe while the ingredients last. When they run out, do NOT switch
        // to another recipe automatically (leftovers could otherwise e.g. produce plates).
        if (RecipeMatcher.match(recipe, buildInput(), RecipeMatcher.Mode.ANY) == null) {
            setRecipe(null);
        }
    }

    // =====================================================================
    //  Upgrades (Mekanism formulas via MekanismUtils)
    // =====================================================================

    @Override
    public void recalculateUpgrades(Upgrade upgrade) {
        super.recalculateUpgrades(upgrade);
        if (upgrade == Upgrade.SPEED && baseTicksRequired > 0) {
            ticksRequired = Math.max(1, MekanismUtils.getTicks(this, baseTicksRequired));
        }
    }

    // =====================================================================
    //  Validation (only recipe-relevant inputs)
    // =====================================================================

    private boolean strict() {
        return AssemblerConfig.STRICT_INPUT_VALIDATION.get();
    }

    public boolean isValidItemInput(ItemStack stack) {
        return level == null || !strict() || RecipeCache.get(level).isItemInput(stack, getTier().level());
    }

    public boolean isValidCatalyst(ItemStack stack) {
        return level == null || RecipeCache.get(level).isCatalyst(stack, getTier().level());
    }

    public boolean isValidFluidInput(FluidStack stack) {
        return level == null || !strict() || RecipeCache.get(level).isFluidInput(stack, getTier().level());
    }

    public boolean isValidChemicalInput(ChemicalStack stack) {
        return level == null || !strict() || RecipeCache.get(level).isChemicalInput(stack, getTier().level());
    }

    /** The same fluid must not end up in both input tanks. */
    private boolean canInsertFluid(int index, FluidStack fluid) {
        for (int i = 0; i < FLUID_INPUTS; i++) {
            if (i == index) continue;
            BasicFluidTank other = fluidInputTanks.get(i);
            if (!other.isEmpty() && FluidStack.isSameFluidSameComponents(other.getFluid(), fluid)) {
                return false;
            }
        }
        return true;
    }

    private boolean canInsertChemical(int index, ChemicalStack stack) {
        for (int i = 0; i < CHEMICAL_INPUTS; i++) {
            if (i == index) continue;
            IChemicalTank other = chemicalInputTanks.get(i);
            if (!other.isEmpty() && ChemicalStack.isSameChemical(other.getStack(), stack)) {
                return false;
            }
        }
        return true;
    }

    // =====================================================================
    //  Getter (GUI)
    // =====================================================================

    public AssemblerTier getTier() {
        if (tier == null) {
            tier = AssemblerBlocks.tierOf(getBlockHolder());
        }
        return tier;
    }

    public AssemblerEnergyContainer getEnergyContainer() {
        return energyContainer;
    }

    public long getRecipeEnergyPerTick() {
        return recipeEnergyPerTick;
    }

    public BasicFluidTank getFluidInput(int index) {
        return fluidInputTanks.get(index);
    }

    public BasicFluidTank getFluidOutput() {
        return fluidOutputTank;
    }

    public IChemicalTank getChemicalInput(int index) {
        return chemicalInputTanks.get(index);
    }

    public IChemicalTank getChemicalOutput() {
        return chemicalOutputTank;
    }

    public double getScaledProgress() {
        return ticksRequired <= 0 ? 0 : operatingTicks / (double) ticksRequired;
    }


    // =====================================================================
    //  Sync + NBT
    // =====================================================================

    @Override
    public void addContainerTrackers(MekanismContainer container) {
        super.addContainerTrackers(container);
        container.track(SyncableInt.create(() -> operatingTicks, value -> operatingTicks = value));
        container.track(SyncableInt.create(() -> ticksRequired, value -> ticksRequired = value));
        container.track(SyncableByteArray.create(
                () -> selectedRecipe == null ? new byte[0] : selectedRecipe.toString().getBytes(StandardCharsets.UTF_8),
                value -> selectedRecipe = value.length == 0 ? null : ResourceLocation.tryParse(new String(value, StandardCharsets.UTF_8))));
    }

    @Override
    public void saveAdditional(@NotNull CompoundTag nbtTags, @NotNull HolderLookup.Provider provider) {
        super.saveAdditional(nbtTags, provider);
        nbtTags.putInt("assemblerProgress", operatingTicks);
        if (selectedRecipe != null) {
            nbtTags.putString("assemblerSelected", selectedRecipe.toString());
        }
    }

    @Override
    public void loadAdditional(@NotNull CompoundTag nbt, @NotNull HolderLookup.Provider provider) {
        super.loadAdditional(nbt, provider);
        operatingTicks = nbt.getInt("assemblerProgress");
        selectedRecipe = nbt.contains("assemblerSelected") ? ResourceLocation.tryParse(nbt.getString("assemblerSelected")) : null;
        recipeDirty = true;
    }
}
