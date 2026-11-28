package com.cbcatfix.client.ponder;

import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

/** Client-only entry point for the fix's interactive tutorials. */
public final class LauncherPonderPlugin implements PonderPlugin {
    @Override public String getModId() { return "cbcatfix"; }

    @Override public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        var payloads = new java.util.ArrayList<ResourceLocation>();
        payloads.add(ResourceLocation.parse("cbcatfix:ha_flak_item"));
        payloads.add(ResourceLocation.parse("cbc_at:flak_rocket_item"));
        for (String rocket : java.util.List.of("medium_flak_rocket", "small_smoke_rocket", "big_cluster_rocket", "big_flak_rocket")) {
            for (String variant : java.util.List.of("", "_double_fuel", "_double_payload")) {
                payloads.add(ResourceLocation.parse("cbcatfix:" + rocket + variant));
            }
        }
        helper.forComponents(payloads.toArray(ResourceLocation[]::new))
            .addStoryBoard("small_launcher", RocketPayloadScenes::payloads);
        helper.forComponents(
            ResourceLocation.parse("cbc_at:steel_rocket_pod_breech"),
            ResourceLocation.parse("cbc_at:steel_rocket_pod_rail"))
            .addStoryBoard("small_launcher", SmallLauncherScenes::construction);
    }
}
