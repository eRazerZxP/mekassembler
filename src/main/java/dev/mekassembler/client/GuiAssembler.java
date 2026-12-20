package dev.mekassembler.client;

import dev.mekassembler.network.SelectRecipePayload;
import dev.mekassembler.recipe.AssemblerRecipe;
import dev.mekassembler.tile.TileEntityAssembler;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import mekanism.client.gui.element.GuiInnerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.crafting.RecipeHolder;
import mekanism.client.gui.GuiConfigurableTile;
import mekanism.client.gui.element.bar.GuiVerticalPowerBar;
import mekanism.client.gui.element.gauge.GaugeType;
import mekanism.client.gui.element.gauge.GuiChemicalGauge;
import mekanism.client.gui.element.gauge.GuiFluidGauge;
import mekanism.client.gui.element.progress.GuiProgress;
import mekanism.client.gui.element.progress.ProgressType;
import mekanism.client.gui.element.tab.GuiEnergyTab;
import mekanism.common.inventory.container.slot.ContainerSlotType;
import mekanism.common.inventory.container.slot.InventoryContainerSlot;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import mekanism.common.item.ItemGaugeDropper;
import dev.mekassembler.network.TankClickPayload;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import mekanism.common.tile.component.config.DataType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Mekanism GUI (200 x 265):
 * <pre>
 *  [F1][F2]  [C1][C2]   ====>   [Item]   [F][C] |
 *  [ 9 x 4 input slots, plain grey             ]
 *  [ selection bar (possible results)          ]
 *  [ player inventory                          ]
 * </pre>
 * Tabs (upgrades, redstone, security, side config, transporter, energy) come from Mekanism.
 */
public class GuiAssembler extends GuiConfigurableTile<TileEntityAssembler, MekanismTileContainer<TileEntityAssembler>> {

    public static final int GAUGE_Y = 17;
    public static final int FLUID_X = 7, CHEMICAL_X = 47;
    public static final int PROGRESS_X = 88, PROGRESS_Y = 37;
    public static final int FLUID_OUT_X = 150, CHEMICAL_OUT_X = 168, POWER_X = 189;
    private static final GaugeType GAUGE = GaugeType.SMALL_MED; // 18 x 48, less bulky than STANDARD
    private static final int GAUGE_H = 48;

    public GuiAssembler(MekanismTileContainer<TileEntityAssembler> container, Inventory inv, Component title) {
        super(container, inv, title);
        dynamicSlots = true;
        imageWidth = 200;
        imageHeight = 265;
        inventoryLabelX = 20;
        inventoryLabelY = imageHeight - 94;
        titleLabelY = 5;
    }

    @Override
    protected void addGuiElements() {
        super.addGuiElements();
        addRenderableWidget(new GuiEnergyTab(this, tile.getEnergyContainer(), tile::getActive));

        // inputs: 2 fluids (side by side), 2 chemicals
        for (int i = 0; i < TileEntityAssembler.FLUID_INPUTS; i++) {
            final int index = i;
            addRenderableWidget(new GuiFluidGauge(() -> tile.getFluidInput(index), () -> tile.getFluidTanks(null),
                    GAUGE, this, FLUID_X + i * 18, GAUGE_Y));
        }
        for (int i = 0; i < TileEntityAssembler.CHEMICAL_INPUTS; i++) {
            final int index = i;
            addRenderableWidget(new GuiChemicalGauge(() -> tile.getChemicalInput(index), () -> tile.getChemicalTanks(null),
                    GAUGE, this, CHEMICAL_X + i * 18, GAUGE_Y));
        }

        addRenderableWidget(new GuiProgress(tile::getScaledProgress, ProgressType.RIGHT, this, PROGRESS_X, PROGRESS_Y));

        // outputs: item slot (from the tile), fluid, chemical
        addRenderableWidget(new GuiFluidGauge(tile::getFluidOutput, () -> tile.getFluidTanks(null),
                GAUGE, this, FLUID_OUT_X, GAUGE_Y));
        addRenderableWidget(new GuiChemicalGauge(tile::getChemicalOutput, () -> tile.getChemicalTanks(null),
                GAUGE, this, CHEMICAL_OUT_X, GAUGE_Y));

        addRenderableWidget(new GuiVerticalPowerBar(this, tile.getEnergyContainer(), POWER_X, GAUGE_Y, 46));

        // selection bar: possible results for the current contents
        addRenderableWidget(new GuiInnerScreen(this, SELECT_X, SELECT_Y, SELECT_W, SELECT_H));
    }

    // ------------------------------------------------------------------ selection bar

    public static final int SELECT_X = 19, SELECT_Y = 147, SELECT_W = 164, SELECT_H = 20;
    private static final int ICONS = 9;
    private List<RecipeHolder<AssemblerRecipe>> candidates = List.of();
    private long candidatesTick = -1;
    private int scroll;

    private List<RecipeHolder<AssemblerRecipe>> candidates() {
        long now = tile.getLevel() == null ? 0 : tile.getLevel().getGameTime();
        if (now != candidatesTick && (candidatesTick < 0 || now - candidatesTick >= 5 || now < candidatesTick)) {
            candidatesTick = now;
            candidates = tile.candidates();
            scroll = Math.max(0, Math.min(scroll, candidates.size() - ICONS));
        }
        return candidates;
    }

    /** Index in candidates under the mouse (relative to the GUI), -1 = none */
    private int candidateAt(double x, double y) {
        if (y < SELECT_Y + 2 || y >= SELECT_Y + 18 || x < SELECT_X + 2) {
            return -1;
        }
        int i = (int) ((x - SELECT_X - 2) / 18);
        if (i >= ICONS) {
            return -1;
        }
        int index = scroll + i;
        return index < candidates().size() ? index : -1;
    }

    private void drawSelection(GuiGraphics g, int mouseX, int mouseY) {
        List<RecipeHolder<AssemblerRecipe>> list = candidates();
        ResourceLocation selected = tile.getSelectedRecipe();
        if (list.isEmpty()) {
            if (tile.getInputStacks().stream().anyMatch(s -> !s.isEmpty())) {
                g.drawString(font, Component.translatable("mekassembler.gui.no_recipe"), SELECT_X + 5, SELECT_Y + 6, 0xFFFF5555, false);
            }
            return;
        }
        boolean selectedValid = selected != null && list.stream().anyMatch(h -> h.id().equals(selected));
        if (list.size() > 1 && !selectedValid) {
            // several options, nothing chosen -> yellow frame as a hint
            int c = 0xFFFFCC33;
            g.fill(SELECT_X, SELECT_Y, SELECT_X + SELECT_W, SELECT_Y + 1, c);
            g.fill(SELECT_X, SELECT_Y + SELECT_H - 1, SELECT_X + SELECT_W, SELECT_Y + SELECT_H, c);
            g.fill(SELECT_X, SELECT_Y, SELECT_X + 1, SELECT_Y + SELECT_H, c);
            g.fill(SELECT_X + SELECT_W - 1, SELECT_Y, SELECT_X + SELECT_W, SELECT_Y + SELECT_H, c);
        }
        for (int i = 0; i < ICONS && scroll + i < list.size(); i++) {
            RecipeHolder<AssemblerRecipe> holder = list.get(scroll + i);
            int x = SELECT_X + 3 + i * 18, y = SELECT_Y + 2;
            boolean active = holder.id().equals(selected) || (list.size() == 1);
            if (active) {
                g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF3CFE9A);
                g.fill(x, y, x + 16, y + 16, 0xFF2B2B2B);
            }
            ItemStack out = holder.value().itemOutput();
            if (!out.isEmpty()) {
                g.renderItem(out, x, y);
                g.renderItemDecorations(font, out, x, y);
            }
        }
        if (list.size() > ICONS) {
            g.drawString(font, (scroll + 1) + "-" + Math.min(list.size(), scroll + ICONS) + "/" + list.size(),
                    SELECT_X + SELECT_W + 2, SELECT_Y + 6, 0xFF404040, false);
        }
    }

    private void drawSelectionTooltip(GuiGraphics g, int relX, int relY) {
        int index = candidateAt(relX, relY);
        if (index < 0) {
            if (relX >= SELECT_X && relX < SELECT_X + SELECT_W && relY >= SELECT_Y && relY < SELECT_Y + SELECT_H && candidates().size() > 1) {
                g.renderComponentTooltip(font, List.of(Component.translatable("mekassembler.gui.choose")), relX, relY);
            }
            return;
        }
        RecipeHolder<AssemblerRecipe> holder = candidates().get(index);
        List<Component> lines = new ArrayList<>();
        ItemStack out = holder.value().itemOutput();
        lines.add(out.isEmpty() ? Component.literal(holder.id().toString()) : out.getHoverName());
        lines.add(holder.id().equals(tile.getSelectedRecipe()) ? Component.translatable("mekassembler.gui.deselect") : Component.translatable("mekassembler.gui.select"));
        g.renderComponentTooltip(font, lines, relX, relY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        double x = mouseX - leftPos, y = mouseY - topPos;
        if (candidates().size() > ICONS && x >= SELECT_X && x < SELECT_X + SELECT_W && y >= SELECT_Y && y < SELECT_Y + SELECT_H) {
            scroll = Math.max(0, Math.min(candidates().size() - ICONS, scroll - (int) Math.signum(scrollY)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /**
     * Always draw input slots plain grey (Mekanism would otherwise color them red per side config).
     * The output slot keeps its Mekanism color.
     */
    @Nullable
    @Override
    protected DataType findDataType(InventoryContainerSlot slot) {
        if (slot.getSlotType() == ContainerSlotType.INPUT) {
            return null;
        }
        return super.findDataType(slot);
    }

    /**
     * Clicking a tank while holding a container (bucket, Mekanism tank, fluid/gas item) on the cursor:
     * input tank left = empty the container into it, right = take it back; output tank = fill the container.
     * Mekanism's gauge dropper keeps working as usual.
     */
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int index = button == 0 ? candidateAt(mouseX - leftPos, mouseY - topPos) : -1;
        if (index >= 0) {
            ResourceLocation id = candidates().get(index).id();
            boolean deselect = id.equals(tile.getSelectedRecipe());
            PacketDistributor.sendToServer(new SelectRecipePayload(deselect ? Optional.empty() : Optional.of(id)));
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            return true;
        }
        ItemStack carried = menu.getCarried();
        if (!carried.isEmpty() && !(carried.getItem() instanceof ItemGaugeDropper) && (button == 0 || button == 1)) {
            int tank = tankAt(mouseX - leftPos, mouseY - topPos);
            if (tank >= 0) {
                PacketDistributor.sendToServer(new TankClickPayload(tank, button == 1));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** 0/1 fluid input, 2/3 chemical input, 4 fluid output, 5 chemical output, -1 = no tank */
    private static int tankAt(double x, double y) {
        if (y < GAUGE_Y || y >= GAUGE_Y + GAUGE_H) {
            return -1;
        }
        for (int i = 0; i < TileEntityAssembler.FLUID_INPUTS; i++) {
            if (inside(x, FLUID_X + i * 18)) return i;
        }
        for (int i = 0; i < TileEntityAssembler.CHEMICAL_INPUTS; i++) {
            if (inside(x, CHEMICAL_X + i * 18)) return 2 + i;
        }
        if (inside(x, FLUID_OUT_X)) return 4;
        if (inside(x, CHEMICAL_OUT_X)) return 5;
        return -1;
    }

    private static boolean inside(double x, int gaugeX) {
        return x >= gaugeX && x < gaugeX + 18;
    }

    @Override
    protected void drawForegroundText(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY) {
        renderTitleText(guiGraphics);
        renderInventoryText(guiGraphics);
        drawSelection(guiGraphics, mouseX - leftPos, mouseY - topPos);
        super.drawForegroundText(guiGraphics, mouseX, mouseY);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0, 0, 300);
        drawSelectionTooltip(guiGraphics, mouseX - leftPos, mouseY - topPos);
        guiGraphics.pose().popPose();
    }
}
