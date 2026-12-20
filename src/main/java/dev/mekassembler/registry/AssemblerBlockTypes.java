package dev.mekassembler.registry;

import dev.mekassembler.AssemblerConfig;
import dev.mekassembler.AssemblerTier;
import dev.mekassembler.tile.TileEntityAssembler;
import java.util.function.Supplier;
import mekanism.api.text.ILangEntry;
import mekanism.common.block.attribute.AttributeParticleFX;
import mekanism.common.content.blocktype.Machine;
import mekanism.common.content.blocktype.Machine.MachineBuilder;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.registration.impl.TileEntityTypeRegistryObject;

/**
 * Block types via Mekanism's machine builder. Machine provides automatically:
 * facing, active state + light, security, redstone control, comparator
 * and the standard upgrades (speed, energy, muffling). Mekanism's working particles are removed.
 */
public final class AssemblerBlockTypes {

    public static final Machine<TileEntityAssembler> BASIC_ASSEMBLER = create(AssemblerTier.BASIC,
            () -> AssemblerTileEntityTypes.BASIC_ASSEMBLER, AssemblerLang.DESCRIPTION_BASIC_ASSEMBLER);
    public static final Machine<TileEntityAssembler> ADVANCED_ASSEMBLER = create(AssemblerTier.ADVANCED,
            () -> AssemblerTileEntityTypes.ADVANCED_ASSEMBLER, AssemblerLang.DESCRIPTION_ADVANCED_ASSEMBLER);
    public static final Machine<TileEntityAssembler> ELITE_ASSEMBLER = create(AssemblerTier.ELITE,
            () -> AssemblerTileEntityTypes.ELITE_ASSEMBLER, AssemblerLang.DESCRIPTION_ELITE_ASSEMBLER);

    private static Machine<TileEntityAssembler> create(AssemblerTier tier, Supplier<TileEntityTypeRegistryObject<TileEntityAssembler>> tileType,
                                                       ILangEntry description) {
        return MachineBuilder.createMachine(tileType, description)
                .withGui(() -> AssemblerContainerTypes.ASSEMBLER)
                .withEnergyConfig(AssemblerConfig.ENERGY_USAGE::get, tier::energyStorage)
                .withSideConfig(TransmissionType.ITEM, TransmissionType.FLUID, TransmissionType.CHEMICAL, TransmissionType.ENERGY)
                // no smoke/redstone particles while working (Mekanism machines add them by default)
                .without(AttributeParticleFX.class)
                .build();
    }

    private AssemblerBlockTypes() {}
}
