package dev.mekassembler;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Configuration (config/mekassembler-common.toml).
 * Energy is in Joules (Mekanism's unit). Upgrades, side configuration etc. are handled by Mekanism itself.
 */
public final class AssemblerConfig {

    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.LongValue ENERGY_USAGE;
    public static final ModConfigSpec.BooleanValue STRICT_INPUT_VALIDATION;
    public static final ModConfigSpec.IntValue START_DELAY;
    public static final Avaritia AVARITIA;
    private static final Map<AssemblerTier, TierConfig> TIERS = new EnumMap<>(AssemblerTier.class);

    public static final class TierConfig {
        public final ModConfigSpec.LongValue energyStorage;
        public final ModConfigSpec.IntValue fluidTankCapacity;
        public final ModConfigSpec.LongValue chemicalTankCapacity;
        public final ModConfigSpec.DoubleValue speedMultiplier;

        private TierConfig(ModConfigSpec.Builder b, AssemblerTier tier, long energy, int fluid, long chemical, double speed) {
            b.comment("Tier " + tier.level() + " (" + tier.getSerializedName() + ")").push(tier.getSerializedName());
            energyStorage = b.comment("Base energy storage in Joules (energy upgrades increase it like in Mekanism)")
                    .defineInRange("energyStorage", energy, 1_000L, Long.MAX_VALUE);
            fluidTankCapacity = b.comment("Capacity of each fluid tank in mB")
                    .defineInRange("fluidTankCapacity", fluid, 1_000, Integer.MAX_VALUE);
            chemicalTankCapacity = b.comment("Capacity of each chemical tank in mB")
                    .defineInRange("chemicalTankCapacity", chemical, 1_000L, Long.MAX_VALUE);
            speedMultiplier = b.comment("Speed: the recipe duration is divided by this value (before speed upgrades)")
                    .defineInRange("speedMultiplier", speed, 0.1, 100.0);
            b.pop();
        }
    }

    /** Automatic import of Avaritia extreme crafting recipes. */
    public static final class Avaritia {
        public final ModConfigSpec.BooleanValue skipIfOutputExists;
        public final ModConfigSpec.BooleanValue importSculkTable;
        public final ModConfigSpec.BooleanValue importNetherTable;
        public final ModConfigSpec.BooleanValue importEndTable;
        public final ModConfigSpec.BooleanValue importExtremeTable;
        public final ModConfigSpec.ConfigValue<List<? extends Number>> tierMapping;
        public final ModConfigSpec.IntValue tier2FromSlots;
        public final ModConfigSpec.IntValue tier3FromSlots;
        public final ModConfigSpec.ConfigValue<List<? extends Number>> duration;
        public final ModConfigSpec.ConfigValue<List<? extends Number>> energyPerTick;

        private Avaritia(ModConfigSpec.Builder b) {
            b.comment("Re:Avaritia integration. One switch per Avaritia crafting table:",
                    "  true  = the table's recipes are imported into the Assembler (shape ignored, identical ingredients counted together),",
                    "          the table itself can no longer be opened and its JEI page is hidden",
                    "  false = nothing is imported from this table, it keeps working as normal").push("avaritiaImport");
            skipIfOutputExists = b.comment("Skip an Avaritia recipe if an own Assembler recipe (datapack/KubeJS) for the same item already exists")
                    .define("skipIfOutputExists", true);
            importSculkTable = b.comment("Sculk Crafting Table (3x3): true = import its recipes and disable the table, false = leave it as it is")
                    .define("importSculkTable", true);
            importNetherTable = b.comment("Nether Crafting Table (5x5): true = import its recipes and disable the table, false = leave it as it is")
                    .define("importNetherTable", true);
            importEndTable = b.comment("End Crafting Table (7x7): true = import its recipes and disable the table, false = leave it as it is")
                    .define("importEndTable", true);
            importExtremeTable = b.comment("Extreme Crafting Table (9x9): true = import its recipes and disable the table, false = leave it as it is")
                    .define("importExtremeTable", true);
            tierMapping = b.comment("Avaritia table tier [1 = 3x3, 2 = 5x5, 3 = 7x7, 4 = 9x9] -> Assembler tier (1 = Basic, 2 = Advanced, 3 = Elite)")
                    .defineList("tierMapping", List.<Number>of(1, 1, 2, 3), () -> 1, o -> o instanceof Number n && n.intValue() >= 1 && n.intValue() <= 3);
            tier2FromSlots = b.comment("Only if a recipe reports no Avaritia tier: from this many grid slots on it becomes Advanced (5x5 = 25)")
                    .defineInRange("advancedFromSlots", 26, 1, 81);
            tier3FromSlots = b.comment("From this many grid slots on it becomes Elite (7x7 = 49)")
                    .defineInRange("eliteFromSlots", 50, 1, 81);
            duration = b.comment("Duration in ticks for [Basic, Advanced, Elite]")
                    .defineList("duration", List.<Number>of(200, 400, 800), () -> 200, o -> o instanceof Number n && n.intValue() > 0);
            energyPerTick = b.comment("Energy in Joules per tick for [Basic, Advanced, Elite]")
                    .defineList("energyPerTick", List.<Number>of(2_000, 10_000, 40_000), () -> 2_000, o -> o instanceof Number n && n.longValue() >= 0);
            b.pop();
        }

        /** Whether recipes of the given Avaritia table tier (1 = sculk ... 4 = extreme) are imported. */
        public boolean importsTable(int avaritiaTier) {
            return switch (avaritiaTier) {
                case 1 -> importSculkTable.get();
                case 2 -> importNetherTable.get();
                case 3 -> importEndTable.get();
                default -> importExtremeTable.get();
            };
        }

        /** Avaritia tier (1..4) -> Assembler tier (1..3) */
        public int mapTier(int avaritiaTier) {
            return Math.max(1, Math.min(3, pick(tierMapping.get(), avaritiaTier, 1).intValue()));
        }

        public int durationFor(int tier) {
            return pick(duration.get(), tier, 200).intValue();
        }

        public long energyFor(int tier) {
            return pick(energyPerTick.get(), tier, 2_000L).longValue();
        }

        private static Number pick(List<? extends Number> list, int tier, Number fallback) {
            if (list.isEmpty()) {
                return fallback;
            }
            return list.get(Math.min(Math.max(tier, 1), list.size()) - 1);
        }
    }

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Settings for the Mekanism Assembler").push("assembler");

        ENERGY_USAGE = b.comment("Base usage in Joules per tick, added to the recipe's energy_per_tick (all tiers)")
                .defineInRange("energyUsage", 0L, 0L, Long.MAX_VALUE);
        STRICT_INPUT_VALIDATION = b.comment("Only accept items/fluids/chemicals that appear in at least one recipe of the machine tier (recommended for AE2)")
                .define("strictInputValidation", true);
        START_DELAY = b.comment("Ticks to wait after items are inserted from outside before a recipe is searched (20 = 1 s).",
                        "Prevents a smaller recipe from starting while you are still filling the machine by hand.")
                .defineInRange("startDelay", 10, 0, 200);

        TIERS.put(AssemblerTier.BASIC, new TierConfig(b, AssemblerTier.BASIC, 10_000_000L, 32_000, 32_000L, 1.0));
        TIERS.put(AssemblerTier.ADVANCED, new TierConfig(b, AssemblerTier.ADVANCED, 40_000_000L, 64_000, 64_000L, 1.5));
        TIERS.put(AssemblerTier.ELITE, new TierConfig(b, AssemblerTier.ELITE, 160_000_000L, 128_000, 128_000L, 2.0));

        b.pop();
        AVARITIA = new Avaritia(b);
        SPEC = b.build();
    }

    public static TierConfig tier(AssemblerTier tier) {
        return TIERS.get(tier);
    }

    private AssemblerConfig() {}
}
