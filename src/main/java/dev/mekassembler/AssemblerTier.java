package dev.mekassembler;

import net.minecraft.network.chat.Component;

/**
 * Machine tiers. A machine processes every recipe whose "tier" is <= its own level.
 */
public enum AssemblerTier {
    BASIC(1, "basic", 0xFF00AA00),
    ADVANCED(2, "advanced", 0xFFAA0000),
    ELITE(3, "elite", 0xFF00AAAA);

    private static final AssemblerTier[] VALUES = values();

    private final int level;
    private final String name;
    private final int color;

    AssemblerTier(int level, String name, int color) {
        this.level = level;
        this.name = name;
        this.color = color;
    }

    /** 1, 2 or 3 - matches the recipe field "tier". */
    public int level() {
        return level;
    }

    /** "basic", "advanced", "elite" */
    public String getSerializedName() {
        return name;
    }

    public int color() {
        return color;
    }

    public String blockName() {
        return name + "_assembler";
    }

    public Component displayName() {
        return Component.translatable("mekassembler.tier." + name);
    }

    public static AssemblerTier byLevel(int level) {
        for (AssemblerTier tier : VALUES) {
            if (tier.level == level) {
                return tier;
            }
        }
        return level <= 1 ? BASIC : ELITE;
    }

    // ---- values from the config ----

    public long energyStorage() {
        return AssemblerConfig.tier(this).energyStorage.get();
    }

    public int fluidTankCapacity() {
        return AssemblerConfig.tier(this).fluidTankCapacity.get();
    }

    public long chemicalTankCapacity() {
        return AssemblerConfig.tier(this).chemicalTankCapacity.get();
    }

    public double speedMultiplier() {
        return AssemblerConfig.tier(this).speedMultiplier.get();
    }
}
