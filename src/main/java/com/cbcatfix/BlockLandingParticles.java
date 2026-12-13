package com.cbcatfix;

import com.dsvv.cbcat.registry.BlockRegister;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.VanillaGameEvent;

@EventBusSubscriber(modid = CbcatFix.MOD_ID)
public final class BlockLandingParticles {
    @SubscribeEvent
    public static void onLanding(VanillaGameEvent event) {
        if (!event.getVanillaEvent().equals(GameEvent.HIT_GROUND)
            || !(event.getLevel() instanceof ServerLevel level)
            || !(event.getCause() instanceof LivingEntity entity)) return;
        // Vanilla already sends debris for falls above this entity's safe distance.
        if (entity.fallDistance < 0.5f || entity.fallDistance > entity.getAttributeValue(Attributes.SAFE_FALL_DISTANCE)) return;
        var state = event.getContext().affectedState();
        if (state == null) return;
        boolean addonBlock = CbcatFix.MOD_ID.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace());
        if (!addonBlock && !state.is(BlockRegister.STEEL_ROCKET_POD_BARREL.get())
            && !state.is(BlockRegister.STEEL_ROCKET_POD_BREECH.get())
            && !state.is(BlockRegister.CLUSTER_BLOCK.get())
            && !state.is(BlockRegister.CLUSTER_CARTRIDGE_BLOCK.get())
            && !state.is(BlockRegister.CLUSTER_CASELESS_BLOCK.get())) return;
        var pos = event.getEventPosition();
        var particle = new BlockParticleOption(ParticleTypes.BLOCK, state).setPos(entity.getOnPos());
        level.sendParticles(particle, pos.x, pos.y + 0.03, pos.z, 6, 0.12, 0.02, 0.12, 0.035);
    }

    private BlockLandingParticles() {}
}
