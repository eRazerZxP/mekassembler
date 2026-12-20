package dev.mekassembler.registry;

import dev.mekassembler.MekAssembler;
import dev.mekassembler.tile.TileEntityAssembler;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.registration.impl.TileEntityTypeDeferredRegister;
import mekanism.common.registration.impl.TileEntityTypeRegistryObject;
import mekanism.common.tile.base.TileEntityMekanism;

/**
 * mekBuilder registers the item, fluid, chemical and energy capabilities (incl. FE)
 * according to the side configuration automatically - so Mekanism pipes, AE2 and
 * Applied Mekanistics work without further code.
 */
public final class AssemblerTileEntityTypes {

    public static final TileEntityTypeDeferredRegister TILE_ENTITY_TYPES = new TileEntityTypeDeferredRegister(MekAssembler.MODID);

    public static final TileEntityTypeRegistryObject<TileEntityAssembler> BASIC_ASSEMBLER = TILE_ENTITY_TYPES
            .mekBuilder(AssemblerBlocks.BASIC_ASSEMBLER, (pos, state) -> new TileEntityAssembler(AssemblerBlocks.BASIC_ASSEMBLER, pos, state))
            .clientTicker(TileEntityMekanism::tickClient)
            .serverTicker(TileEntityMekanism::tickServer)
            .withSimple(Capabilities.CONFIG_CARD)
            .build();

    public static final TileEntityTypeRegistryObject<TileEntityAssembler> ADVANCED_ASSEMBLER = TILE_ENTITY_TYPES
            .mekBuilder(AssemblerBlocks.ADVANCED_ASSEMBLER, (pos, state) -> new TileEntityAssembler(AssemblerBlocks.ADVANCED_ASSEMBLER, pos, state))
            .clientTicker(TileEntityMekanism::tickClient)
            .serverTicker(TileEntityMekanism::tickServer)
            .withSimple(Capabilities.CONFIG_CARD)
            .build();

    public static final TileEntityTypeRegistryObject<TileEntityAssembler> ELITE_ASSEMBLER = TILE_ENTITY_TYPES
            .mekBuilder(AssemblerBlocks.ELITE_ASSEMBLER, (pos, state) -> new TileEntityAssembler(AssemblerBlocks.ELITE_ASSEMBLER, pos, state))
            .clientTicker(TileEntityMekanism::tickClient)
            .serverTicker(TileEntityMekanism::tickServer)
            .withSimple(Capabilities.CONFIG_CARD)
            .build();

    private AssemblerTileEntityTypes() {}
}
