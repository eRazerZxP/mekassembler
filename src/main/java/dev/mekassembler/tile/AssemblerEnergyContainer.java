package dev.mekassembler.tile;

import java.util.function.Predicate;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.api.annotations.NothingNullByDefault;
import mekanism.api.functions.ConstantPredicates;
import mekanism.common.block.attribute.AttributeEnergy;
import mekanism.common.capabilities.energy.MachineEnergyContainer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Like Mekanism's PRCEnergyContainer: base usage + energy_per_tick of the current recipe.
 * Speed and energy upgrades scale this via MachineEnergyContainer#updateEnergyPerTick.
 */
@NothingNullByDefault
public class AssemblerEnergyContainer extends MachineEnergyContainer<TileEntityAssembler> {

    public static AssemblerEnergyContainer input(TileEntityAssembler tile, @Nullable IContentsListener listener) {
        AttributeEnergy electricBlock = validateBlock(tile);
        return new AssemblerEnergyContainer(electricBlock.getStorage(), electricBlock.getUsage(), notExternal, ConstantPredicates.alwaysTrue(), tile, listener);
    }

    private AssemblerEnergyContainer(long maxEnergy, long energyPerTick, Predicate<@NotNull AutomationType> canExtract,
                                     Predicate<@NotNull AutomationType> canInsert, TileEntityAssembler tile, @Nullable IContentsListener listener) {
        super(maxEnergy, energyPerTick, canExtract, canInsert, tile, listener);
    }

    @Override
    public long getBaseEnergyPerTick() {
        return super.getBaseEnergyPerTick() + tile.getRecipeEnergyPerTick();
    }
}
