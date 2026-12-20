package dev.mekassembler.registry;

import dev.mekassembler.AssemblerTier;
import dev.mekassembler.MekAssembler;
import dev.mekassembler.tile.TileEntityAssembler;
import java.util.EnumMap;
import java.util.Map;
import mekanism.common.attachments.component.AttachedEjector;
import mekanism.common.attachments.component.AttachedSideConfig;
import mekanism.common.attachments.component.AttachedSideConfig.LightConfigInfo;
import mekanism.common.attachments.containers.ContainerType;
import mekanism.common.attachments.containers.chemical.ChemicalTanksBuilder;
import mekanism.common.attachments.containers.fluid.FluidTanksBuilder;
import mekanism.common.attachments.containers.item.ItemSlotsBuilder;
import mekanism.common.block.prefab.BlockTile.BlockTileModel;
import mekanism.common.content.blocktype.Machine;
import mekanism.common.item.block.ItemBlockTooltip;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.registration.impl.BlockDeferredRegister;
import mekanism.common.registration.impl.BlockRegistryObject;
import mekanism.common.registries.MekanismDataComponents;
import net.minecraft.core.Holder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.MapColor;

public final class AssemblerBlocks {

    public static final BlockDeferredRegister BLOCKS = new BlockDeferredRegister(MekAssembler.MODID);

    /**
     * Default side configuration when placed (like Mekanism machines):
     * items, fluids, chemicals: output on the right, input everywhere else. Energy: input everywhere.
     */
    public static final AttachedSideConfig ASSEMBLER_SIDE_CONFIG;

    static {
        Map<TransmissionType, LightConfigInfo> config = new EnumMap<>(TransmissionType.class);
        config.put(TransmissionType.ITEM, LightConfigInfo.OUT_NO_EJECT);
        config.put(TransmissionType.FLUID, LightConfigInfo.OUT_NO_EJECT);
        config.put(TransmissionType.CHEMICAL, LightConfigInfo.OUT_NO_EJECT);
        config.put(TransmissionType.ENERGY, LightConfigInfo.INPUT_ONLY);
        ASSEMBLER_SIDE_CONFIG = new AttachedSideConfig(config);
    }

    public static final BlockRegistryObject<BlockTileModel<TileEntityAssembler, Machine<TileEntityAssembler>>, ItemBlockTooltip<BlockTileModel<TileEntityAssembler, Machine<TileEntityAssembler>>>>
            BASIC_ASSEMBLER = register(AssemblerTier.BASIC, AssemblerBlockTypes.BASIC_ASSEMBLER, MapColor.COLOR_GRAY);

    public static final BlockRegistryObject<BlockTileModel<TileEntityAssembler, Machine<TileEntityAssembler>>, ItemBlockTooltip<BlockTileModel<TileEntityAssembler, Machine<TileEntityAssembler>>>>
            ADVANCED_ASSEMBLER = register(AssemblerTier.ADVANCED, AssemblerBlockTypes.ADVANCED_ASSEMBLER, MapColor.COLOR_RED);

    public static final BlockRegistryObject<BlockTileModel<TileEntityAssembler, Machine<TileEntityAssembler>>, ItemBlockTooltip<BlockTileModel<TileEntityAssembler, Machine<TileEntityAssembler>>>>
            ELITE_ASSEMBLER = register(AssemblerTier.ELITE, AssemblerBlockTypes.ELITE_ASSEMBLER, MapColor.COLOR_CYAN);

    private static BlockRegistryObject<BlockTileModel<TileEntityAssembler, Machine<TileEntityAssembler>>, ItemBlockTooltip<BlockTileModel<TileEntityAssembler, Machine<TileEntityAssembler>>>>
    register(AssemblerTier tier, Machine<TileEntityAssembler> type, MapColor color) {
        return BLOCKS.register(tier.blockName(),
                () -> new BlockTileModel<>(type, properties -> properties.mapColor(color)),
                (block, properties) -> new ItemBlockTooltip<>(block, true, properties
                        .component(MekanismDataComponents.EJECTOR, AttachedEjector.DEFAULT)
                        .component(MekanismDataComponents.SIDE_CONFIG, ASSEMBLER_SIDE_CONFIG)
                )
        ).forItemHolder(holder -> holder
                // Order and count must match TileEntityAssembler exactly,
                // so contents/energy are kept in the item when the block is broken (like Mekanism)
                .addAttachmentOnlyContainers(ContainerType.FLUID, () -> FluidTanksBuilder.builder()
                        .addBasic(tier::fluidTankCapacity)
                        .addBasic(tier::fluidTankCapacity)
                        .addBasic(tier::fluidTankCapacity)
                        .build()
                ).addAttachmentOnlyContainers(ContainerType.CHEMICAL, () -> ChemicalTanksBuilder.builder()
                        .addBasic(tier::chemicalTankCapacity)
                        .addBasic(tier::chemicalTankCapacity)
                        .addBasic(tier::chemicalTankCapacity)
                        .build()
                ).addAttachmentOnlyContainers(ContainerType.ITEM, () -> ItemSlotsBuilder.builder()
                        .addInput(TileEntityAssembler.INPUT_SLOTS)
                        .addOutput()
                        .addBasic(1) // catalyst
                        .build()
                )
        );
    }

    /** Returns the tier of an Assembler block (needed in the tile constructor). */
    public static AssemblerTier tierOf(Holder<Block> block) {
        Block value = block.value();
        if (value == ADVANCED_ASSEMBLER.get()) {
            return AssemblerTier.ADVANCED;
        }
        if (value == ELITE_ASSEMBLER.get()) {
            return AssemblerTier.ELITE;
        }
        return AssemblerTier.BASIC;
    }

    private AssemblerBlocks() {}
}
