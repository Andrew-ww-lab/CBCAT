package com.cbcatfix.munitions;

import net.neoforged.neoforge.common.ModConfigSpec;

import static com.cbcatfix.config.CbcatFixConfig.*;

/** Shared by gun rounds and rockets. Charge count never changes the caliber. */
public enum FlakCaliber {
    SMALL(SMALL_FLAK_FRAGMENT_COUNT, SMALL_FLAK_MAX_DISTANCE, SMALL_FLAK_DAMAGE, SMALL_FLAK_BLOCK_POWER, SMALL_FLAK_ENTITY_POWER),
    MEDIUM(HEAVY_FLAK_FRAGMENT_COUNT, MEDIUM_FLAK_MAX_DISTANCE, MEDIUM_FLAK_DAMAGE, MEDIUM_FLAK_BLOCK_POWER, HEAVY_FLAK_ENTITY_POWER),
    LARGE(FLAK_FRAGMENT_COUNT, LARGE_FLAK_MAX_DISTANCE, LARGE_FLAK_DAMAGE, LARGE_FLAK_BLOCK_POWER, FLAK_ENTITY_POWER);

    static final int MAX_FRAGMENTS = 1024;
    private final ModConfigSpec.IntValue count;
    private final ModConfigSpec.DoubleValue range, damage, blockPower, entityPower;

    FlakCaliber(ModConfigSpec.IntValue count, ModConfigSpec.DoubleValue range, ModConfigSpec.DoubleValue damage,
                ModConfigSpec.DoubleValue blockPower, ModConfigSpec.DoubleValue entityPower) {
        this.count = count;
        this.range = range;
        this.damage = damage;
        this.blockPower = blockPower;
        this.entityPower = entityPower;
    }

    public int fragments(int charges) {
        return Math.min(MAX_FRAGMENTS, value(count) * Math.clamp(charges, 1, 3));
    }

    public double range() { return value(range); }
    public double damage() { return value(damage); }
    float blockPower() { return value(blockPower).floatValue(); }
    float entityPower() { return value(entityPower).floatValue(); }
}
