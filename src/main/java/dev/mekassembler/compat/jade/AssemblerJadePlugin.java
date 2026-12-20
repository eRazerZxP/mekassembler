package dev.mekassembler.compat.jade;

import dev.mekassembler.tile.TileEntityAssembler;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * Jade integration (optional): Jade finds this class via the annotation; without Jade it is never loaded.
 * Mekanism already shows energy and tanks, we add the recipe, progress and usage.
 */
@WailaPlugin
public class AssemblerJadePlugin implements IWailaPlugin {

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(AssemblerJadeProvider.INSTANCE, TileEntityAssembler.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(AssemblerJadeProvider.INSTANCE, Block.class);
    }
}
