package dev.mekassembler.registry;

import dev.mekassembler.MekAssembler;
import dev.mekassembler.tile.TileEntityAssembler;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import mekanism.common.registration.impl.ContainerTypeDeferredRegister;
import mekanism.common.registration.impl.ContainerTypeRegistryObject;

public final class AssemblerContainerTypes {

    public static final ContainerTypeDeferredRegister CONTAINER_TYPES = new ContainerTypeDeferredRegister(MekAssembler.MODID);

    /**
     * One container for all three tiers (same tile class, same layout).
     * Mekanism's default player inventory sits at (8, 84). Our GUI is 200x265,
     * so the inventory is shifted by (12, 99) -> (20, 183).
     */
    public static final ContainerTypeRegistryObject<MekanismTileContainer<TileEntityAssembler>> ASSEMBLER =
            CONTAINER_TYPES.custom("assembler", TileEntityAssembler.class)
                    .offset(12, 99)
                    .build();

    private AssemblerContainerTypes() {}
}
