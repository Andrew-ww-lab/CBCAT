package com.cbcatfix.rocket;

import com.cbcatfix.balance.BalanceDefaults;

/** One assembled session owns readiness; the entity only transports client snapshots. */
public interface LauncherReadiness {
    int cbcatfix$armingTicksRemaining();
    int cbcatfix$remaining(net.minecraft.core.BlockPos lane, int slot);
    void cbcatfix$startSlot(net.minecraft.core.BlockPos lane, int slot);
    default int cbcatfix$armedSlot(net.minecraft.core.BlockPos lane, MountedRocketStorage storage) {
        for (int i = 0; i < storage.cbcatfix$slotCount(); i++)
            if (!storage.cbcatfix$rocketInSlot(i).isEmpty() && cbcatfix$remaining(lane, i) == 0) return i;
        return -1;
    }
    void cbcatfix$receiveArmingSnapshot(net.minecraft.nbt.CompoundTag snapshot, long now);
    boolean cbcatfix$hasRockets();

    static int duration(RocketBalance.Tier tier) {
        return switch (tier) {
            case SMALL -> BalanceDefaults.SMALL_ARMING_TICKS;
            case MEDIUM -> BalanceDefaults.MEDIUM_ARMING_TICKS;
            case BIG -> BalanceDefaults.BIG_ARMING_TICKS;
        };
    }

    interface Sync {
        void cbcatfix$syncArming(net.minecraft.nbt.CompoundTag snapshot);
    }
}
