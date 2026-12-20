package dev.mekassembler.compat.avaritia;

import dev.mekassembler.AssemblerConfig;
import dev.mekassembler.MekAssembler;
import dev.mekassembler.recipe.AvaritiaImport;
import java.util.List;
import java.util.regex.Pattern;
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
 * Config "disableAvaritiaTables": Avaritia's crafting tables can no longer be opened
 * (placing blocks against them still works). The JEI plugin hides their JEI pages.
 */
@EventBusSubscriber(modid = MekAssembler.MODID)
public final class AvaritiaTables {

    private AvaritiaTables() {}

    public static boolean isEnabled() {
        return AssemblerConfig.SPEC.isLoaded() && AssemblerConfig.AVARITIA.disableTables.get();
    }

    public static boolean isDisabledTable(Block block) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
        return matchesAny(id, AssemblerConfig.AVARITIA.tableBlocks.get());
    }

    public static boolean matchesAny(ResourceLocation id, List<? extends String> globs) {
        String s = id.toString();
        for (String g : globs) {
            if (!g.isBlank()) {
                Pattern p = AvaritiaImport.glob(g);
                if (p.matcher(s).matches()) {
                    return true;
                }
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        if (!isEnabled() || !isDisabledTable(event.getLevel().getBlockState(event.getPos()).getBlock())) {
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
