package dev.mekassembler.compat.jei;

import com.mojang.serialization.Codec;
import dev.mekassembler.AssemblerTier;
import dev.mekassembler.recipe.AssemblerRecipe;
import dev.mekassembler.recipe.ChemicalIngredient;
import dev.mekassembler.registry.AssemblerBlocks;
import java.text.NumberFormat;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import mekanism.client.SpecialColors;
import mekanism.client.gui.element.GuiInnerScreen;
import mekanism.client.gui.element.bar.GuiBar.IBarInfoHandler;
import mekanism.client.gui.element.bar.GuiVerticalPowerBar;
import mekanism.client.gui.element.gauge.GaugeOverlay;
import mekanism.client.gui.element.gauge.GaugeType;
import mekanism.client.gui.element.gauge.GuiChemicalGauge;
import mekanism.client.gui.element.gauge.GuiFluidGauge;
import mekanism.client.gui.element.gauge.GuiGauge;
import mekanism.client.gui.element.progress.ProgressType;
import mekanism.client.gui.element.slot.GuiSlot;
import mekanism.client.gui.element.slot.SlotType;
import mekanism.client.recipe_viewer.jei.BaseRecipeCategory;
import mekanism.client.recipe_viewer.jei.ChemicalStackRenderer;
import mekanism.client.recipe_viewer.jei.MekanismJEI;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.util.UnitDisplayUtils.EnergyUnit;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.ICodecHelper;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

/**
 * Recipe page built from Mekanism's own GUI elements (the same classes Mekanism uses for its
 * JEI pages): GuiSlot, GuiFluidGauge, GuiChemicalGauge, GuiProgress, GuiVerticalPowerBar
 * and GuiInnerScreen. This makes the page look exactly like Mekanism's machines in JEI.
 * <pre>
 *  [9 x 4 item slots]   [F][F]     [Cat]       [F]  |
 *                       [  ][  ]   ====>  [Out]  [  ]  |  energy
 *                       [G][G]                  [G]  |  bar
 *  [ Basic              2.0 s (40 t)                 20 FE/t ]   <- Mekanism screen
 * </pre>
 */
public class AssemblerJeiCategory extends BaseRecipeCategory<RecipeHolder<AssemblerRecipe>> {

    // ---- layout (GUI pixels, 0/0 = top left corner of the recipe area) ----
    private static final int GRID_X = 0, GRID_Y = 0;                       // 9 x 4 = 162 x 72
    private static final int GAUGE_IN_X = GRID_X + 9 * 18 + 4;             // 166
    private static final int GAUGE_ROW1_Y = 4, GAUGE_ROW2_Y = 38;          // small gauges 18 x 30
    private static final int ARROW_X = GAUGE_IN_X + 2 * 18 + 1 + 5;        // 208
    private static final int ARROW_Y = 32;
    private static final int OUT_ITEM_X = ARROW_X + 32 + 4;                // 244
    private static final int OUT_ITEM_Y = 27;
    private static final int GAUGE_OUT_X = OUT_ITEM_X + 18 + 4;            // 266
    private static final int POWER_X = GAUGE_OUT_X + 18 + 4;               // 288
    private static final int WIDTH = POWER_X + 6;                          // 294
    private static final int SCREEN_Y = 76, SCREEN_H = 13;
    private static final int HEIGHT = SCREEN_Y + SCREEN_H;                 // 89

    private final IGuiHelper guiHelper;
    private final GuiSlot[] inputSlots = new GuiSlot[36];
    private final GuiSlot catalystSlot;
    private final GuiSlot outputSlot;
    private final GuiGauge<?>[] fluidInputs = new GuiGauge<?>[2];
    private final GuiGauge<?>[] chemicalInputs = new GuiGauge<?>[2];
    private final GuiGauge<?> fluidOutput;
    private final GuiGauge<?> chemicalOutput;

    /** Energy bar: always full, the tooltip shows the usage of the recipe currently drawn. */
    private AssemblerRecipe current;

    public AssemblerJeiCategory(IGuiHelper helper) {
        super(helper, AssemblerJeiPlugin.TYPE, Component.translatable("mekassembler.jei.title"),
                helper.createDrawableItemStack(new ItemStack(AssemblerBlocks.ELITE_ASSEMBLER.asItem())), 0, 0, WIDTH, HEIGHT);
        this.guiHelper = helper;

        // 36 input slots, all visible (empty ones too) - like a chest
        for (int i = 0; i < 36; i++) {
            // addSlot expects tile coordinates (+1 border)
            inputSlots[i] = addSlot(SlotType.NORMAL, GRID_X + (i % 9) * 18 + 1, GRID_Y + (i / 9) * 18 + 1);
        }

        // input tanks: fluids on top, gases below (red = input, like Mekanism's side config)
        GaugeType in = GaugeType.SMALL.with(DataType.INPUT);
        for (int i = 0; i < 2; i++) {
            fluidInputs[i] = addElement(GuiFluidGauge.getDummy(in, this, GAUGE_IN_X + i * 19, GAUGE_ROW1_Y));
            chemicalInputs[i] = addElement(GuiChemicalGauge.getDummy(in, this, GAUGE_IN_X + i * 19, GAUGE_ROW2_Y));
        }

        // catalyst above the progress arrow
        catalystSlot = addSlot(SlotType.NORMAL, ARROW_X + 8, ARROW_Y - 21);
        addSimpleProgress(ProgressType.RIGHT, ARROW_X, ARROW_Y);

        // outputs: blue item slot, blue tanks
        outputSlot = addSlot(SlotType.OUTPUT, OUT_ITEM_X + 1, OUT_ITEM_Y + 1);
        GaugeType out = GaugeType.SMALL.with(DataType.OUTPUT);
        fluidOutput = addElement(GuiFluidGauge.getDummy(out, this, GAUGE_OUT_X, GAUGE_ROW1_Y));
        chemicalOutput = addElement(GuiChemicalGauge.getDummy(out, this, GAUGE_OUT_X, GAUGE_ROW2_Y));

        // energy bar over the full height of the grid
        addElement(new GuiVerticalPowerBar(this, new IBarInfoHandler() {
            @Override
            public Component getTooltip() {
                return current == null ? null : energyText(current);
            }

            @Override
            public double getLevel() {
                return 1;
            }
        }, POWER_X, 0, 70));

        // Mekanism screen for tier / duration / energy
        addElement(new GuiInnerScreen(this, 0, SCREEN_Y, WIDTH, SCREEN_H));
    }

    @Override
    public ResourceLocation getRegistryName(RecipeHolder<AssemblerRecipe> holder) {
        return holder.id();
    }

    @Override
    public Codec<RecipeHolder<AssemblerRecipe>> getCodec(ICodecHelper codecHelper, IRecipeManager recipeManager) {
        return codecHelper.getRecipeHolderCodec();
    }

    // ------------------------------------------------------------------ Slots

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<AssemblerRecipe> holder, IFocusGroup focuses) {
        AssemblerRecipe recipe = holder.value();

        // shared scale, so tank fill levels are comparable
        long scale = 1;
        for (SizedFluidIngredient f : recipe.fluidInputs()) scale = Math.max(scale, f.amount());
        for (ChemicalIngredient c : recipe.chemicalInputs()) scale = Math.max(scale, c.amount());
        scale = Math.max(scale, recipe.fluidOutput().getAmount());
        scale = Math.max(scale, recipe.chemicalOutput().getAmount());

        List<SizedIngredient> items = recipe.itemInputs();
        for (int i = 0; i < items.size() && i < inputSlots.length; i++) {
            initItem(builder, RecipeIngredientRole.INPUT, inputSlots[i], Arrays.asList(items.get(i).getItems()));
        }

        List<SizedFluidIngredient> fluids = recipe.fluidInputs();
        for (int i = 0; i < fluids.size() && i < 2; i++) {
            fluid(builder, RecipeIngredientRole.INPUT, fluidInputs[i], scale)
                    .addIngredients(NeoForgeTypes.FLUID_STACK, Arrays.asList(fluids.get(i).getFluids()));
        }
        List<ChemicalIngredient> chems = recipe.chemicalInputs();
        for (int i = 0; i < chems.size() && i < 2; i++) {
            chemical(builder, RecipeIngredientRole.INPUT, chemicalInputs[i], scale)
                    .addIngredients(MekanismJEI.TYPE_CHEMICAL, chems.get(i).getDisplayStacks());
        }

        if (recipe.hasCatalyst()) {
            builder.addSlot(RecipeIngredientRole.CATALYST, catalystSlot.getX() + 1, catalystSlot.getY() + 1)
                    .addIngredients(recipe.catalyst());
        }

        if (!recipe.itemOutput().isEmpty()) {
            initItem(builder, RecipeIngredientRole.OUTPUT, outputSlot, List.of(recipe.itemOutput()));
        }
        if (!recipe.fluidOutput().isEmpty()) {
            fluid(builder, RecipeIngredientRole.OUTPUT, fluidOutput, scale)
                    .addIngredient(NeoForgeTypes.FLUID_STACK, recipe.fluidOutput());
        }
        if (!recipe.chemicalOutput().isEmpty()) {
            chemical(builder, RecipeIngredientRole.OUTPUT, chemicalOutput, scale)
                    .addIngredient(MekanismJEI.TYPE_CHEMICAL, recipe.chemicalOutput());
        }
    }

    private IRecipeSlotBuilder fluid(IRecipeLayoutBuilder builder, RecipeIngredientRole role, GuiGauge<?> gauge, long scale) {
        return builder.addSlot(role, gauge.getX() + 1, gauge.getY() + 1)
                .setFluidRenderer(scale, false, gauge.getWidth() - 2, gauge.getHeight() - 2)
                .setOverlay(overlay(gauge), 0, 0);
    }

    private IRecipeSlotBuilder chemical(IRecipeLayoutBuilder builder, RecipeIngredientRole role, GuiGauge<?> gauge, long scale) {
        return builder.addSlot(role, gauge.getX() + 1, gauge.getY() + 1)
                .setCustomRenderer(MekanismJEI.TYPE_CHEMICAL, new ChemicalStackRenderer(scale, gauge.getWidth() - 2, gauge.getHeight() - 2))
                .setOverlay(overlay(gauge), 0, 0);
    }

    /** Tank scale marks drawn over the fill (like in Mekanism's own categories). */
    private IDrawable overlay(GuiGauge<?> gauge) {
        GaugeOverlay o = gauge.getGaugeOverlay();
        return guiHelper.drawableBuilder(o.getBarOverlay(), 0, 0, o.getWidth(), o.getHeight())
                .setTextureSize(o.getWidth(), o.getHeight())
                .build();
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void renderElements(RecipeHolder<AssemblerRecipe> holder, IRecipeSlotsView slotsView, GuiGraphics g, int x, int y) {
        AssemblerRecipe recipe = holder.value();
        current = recipe;
        super.renderElements(holder, slotsView, g, x, y);

        // empty tanks get their scale marks here (filled ones via the JEI overlay)
        for (int i = 0; i < 2; i++) {
            if (i >= recipe.fluidInputs().size()) fluidInputs[i].drawBarOverlay(g);
            if (i >= recipe.chemicalInputs().size()) chemicalInputs[i].drawBarOverlay(g);
        }
        if (recipe.fluidOutput().isEmpty()) fluidOutput.drawBarOverlay(g);
        if (recipe.chemicalOutput().isEmpty()) chemicalOutput.drawBarOverlay(g);

        // text on the Mekanism screen: tier left, duration center, energy right
        Font font = Minecraft.getInstance().font;
        int color = SpecialColors.TEXT_SCREEN.argb();
        int textY = SCREEN_Y + 3;
        AssemblerTier tier = AssemblerTier.byLevel(recipe.tier());
        g.drawString(font, tier.displayName(), 4, textY, screenColor(tier), false);
        Component time = timeText(recipe);
        g.drawString(font, time, (WIDTH - font.width(time)) / 2, textY, color, false);
        Component energy = energyText(recipe);
        g.drawString(font, energy, WIDTH - 4 - font.width(energy), textY, color, false);
    }

    /** Brighter tier colors, readable on the dark Mekanism screen. */
    private static int screenColor(AssemblerTier tier) {
        return switch (tier) {
            case BASIC -> 0xFF55FF55;
            case ADVANCED -> 0xFFFF5555;
            case ELITE -> 0xFF55FFFF;
        };
    }

    private static Component timeText(AssemblerRecipe recipe) {
        return Component.translatable("mekassembler.jei.time",
                String.format(Locale.ROOT, "%.1f", recipe.duration() / 20.0), fmt(recipe.duration()));
    }

    private static Component energyText(AssemblerRecipe recipe) {
        return Component.translatable("mekassembler.jei.energy", fmt(toFE(recipe.energyPerTick())));
    }

    /** Joules -> FE using Mekanism's configured conversion (default 2.5 J = 1 FE). */
    private static double toFE(long joules) {
        return EnergyUnit.FORGE_ENERGY.convertToDouble(joules);
    }

    private static String fmt(double value) {
        NumberFormat nf = NumberFormat.getNumberInstance();
        nf.setMaximumFractionDigits(value < 100 ? 1 : 0);
        return nf.format(value);
    }
}
