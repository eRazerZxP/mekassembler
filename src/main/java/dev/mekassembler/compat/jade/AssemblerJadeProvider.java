package dev.mekassembler.compat.jade;

import dev.mekassembler.MekAssembler;
import dev.mekassembler.recipe.AssemblerRecipe;
import dev.mekassembler.recipe.RecipeCache;
import dev.mekassembler.tile.TileEntityAssembler;
import java.text.NumberFormat;
import java.util.Locale;
import mekanism.common.util.UnitDisplayUtils.EnergyUnit;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * The server sends recipe ID, progress and usage; the client resolves the ID via its recipe list
 * (which also contains the imported Avaritia recipes).
 */
public enum AssemblerJadeProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    INSTANCE;

    private static final ResourceLocation UID = MekAssembler.rl("assembler");
    private static final String RECIPE = "Recipe", PROGRESS = "Progress", REQUIRED = "Required", USAGE = "Usage",
            WAITING = "WaitingForChoice", SELECTED = "Selected";

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    // ---------------------------------------------------------------- Server

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (!(accessor.getBlockEntity() instanceof TileEntityAssembler tile)) {
            return;
        }
        RecipeHolder<AssemblerRecipe> current = tile.getCurrentRecipe();
        if (current != null) {
            data.putString(RECIPE, current.id().toString());
            data.putInt(PROGRESS, tile.getOperatingTicks());
            data.putInt(REQUIRED, tile.getTicksRequired());
            data.putLong(USAGE, tile.getEnergyUsage());
            data.putBoolean(SELECTED, current.id().equals(tile.getSelectedRecipe()));
        } else if (tile.candidates().size() > 1) {
            data.putBoolean(WAITING, true);
        }
    }

    // ---------------------------------------------------------------- Client

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        if (!(accessor.getBlockEntity() instanceof TileEntityAssembler)) {
            return;
        }
        CompoundTag data = accessor.getServerData();
        if (data.getBoolean(WAITING)) {
            tooltip.add(Component.translatable("mekassembler.jade.choose").withStyle(ChatFormatting.YELLOW));
            return;
        }
        if (!data.contains(RECIPE)) {
            tooltip.add(Component.translatable("mekassembler.jade.idle").withStyle(ChatFormatting.GRAY));
            return;
        }
        ResourceLocation id = ResourceLocation.tryParse(data.getString(RECIPE));
        RecipeHolder<AssemblerRecipe> holder = id == null ? null : RecipeCache.get(accessor.getLevel()).recipes().stream()
                .filter(h -> h.id().equals(id)).findFirst().orElse(null);
        if (holder != null) {
            ItemStack out = holder.value().itemOutput();
            Component name = out.isEmpty() ? Component.literal(id.toString())
                    : Component.literal(out.getCount() + "x ").append(out.getHoverName());
            Component line = Component.translatable("mekassembler.jade.crafting", name);
            if (data.getBoolean(SELECTED)) {
                line = line.copy().append(Component.translatable("mekassembler.jade.selected").withStyle(ChatFormatting.GREEN));
            }
            tooltip.add(line);
        }
        int progress = data.getInt(PROGRESS), required = Math.max(1, data.getInt(REQUIRED));
        tooltip.add(Component.translatable("mekassembler.jade.progress",
                (int) (100L * progress / required),
                String.format(Locale.ROOT, "%.1f", progress / 20.0),
                String.format(Locale.ROOT, "%.1f", required / 20.0)));
        NumberFormat nf = NumberFormat.getIntegerInstance();
        tooltip.add(Component.translatable("mekassembler.jade.usage",
                nf.format(EnergyUnit.FORGE_ENERGY.convertToDouble(data.getLong(USAGE)))));
    }
}
