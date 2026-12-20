package dev.mekassembler.compat.avaritia;

import dev.mekassembler.AssemblerConfig;
import dev.mekassembler.MekAssembler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Avaritia's crafting tables whose recipes are imported (config importSculkTable ... importExtremeTable = true)
 * can no longer be opened; placing blocks against them still works. The JEI plugin hides their JEI pages.
 */
@EventBusSubscriber(modid = MekAssembler.MODID)
public final class AvaritiaTables {

    private static final String NAMESPACE = "avaritia";
    /** Table name prefix -> Avaritia tier (1 = 3x3 ... 4 = 9x9). */
    private static final String[] TABLES = {"sculk", "nether", "end", "extreme"};

    private AvaritiaTables() {}

    /** Avaritia tier of a crafting table block, 0 if the block is no Avaritia crafting table. */
    public static int tableTier(Block block) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
        if (!NAMESPACE.equals(id.getNamespace())) {
            return 0;
        }
        for (int i = 0; i < TABLES.length; i++) {
            if (id.getPath().equals(TABLES[i] + "_crafting_table")) {
                return i + 1;
            }
        }
        return 0;
    }

    /** Avaritia tier of a JEI recipe category (e.g. avaritia:extreme_craft), 0 if it is no crafting table category. */
    public static int categoryTier(ResourceLocation uid) {
        if (!NAMESPACE.equals(uid.getNamespace()) || !uid.getPath().contains("craft") || uid.getPath().contains("smith")) {
            return 0;
        }
        for (int i = 0; i < TABLES.length; i++) {
            if (uid.getPath().startsWith(TABLES[i] + "_")) {
                return i + 1;
            }
        }
        return 0;
    }

    /** true if this table's recipes are imported, so the table itself is switched off. */
    public static boolean isReplaced(int tier) {
        return tier > 0 && AssemblerConfig.SPEC.isLoaded() && AssemblerConfig.AVARITIA.importsTable(tier);
    }

    @SubscribeEvent
    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        if (!isReplaced(tableTier(event.getLevel().getBlockState(event.getPos()).getBlock()))) {
            return;
        }
        // don't use the block, but still allow using the held item (e.g. placing blocks against it)
        event.setUseBlock(TriState.FALSE);
        if (!event.getLevel().isClientSide() && event.getHand() == InteractionHand.MAIN_HAND && !event.getEntity().isShiftKeyDown()) {
            event.getEntity().displayClientMessage(
                    Component.translatable("mekassembler.avaritia.table_disabled").withStyle(ChatFormatting.YELLOW), true);
        }
    }
}
