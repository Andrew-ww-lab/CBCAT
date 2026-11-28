package com.cbcatfix.client.ponder;

import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;

public final class RocketPayloadScenes {
    private RocketPayloadScenes() {}
    public static void payloads(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("rocket_payloads", "Choosing Rocket Payloads");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.overlay().showControls(util.vector().centerOf(2, 1, 2), net.createmod.catnip.math.Pointing.DOWN, 80)
            .withItem(com.cbcatfix.munitions.CbcatFixMunitions.SMALL_SMOKE_ROCKET_ITEM.get().getDefaultInstance());
        scene.overlay().showText(100).text("Small Smoke uses a heavy-autocannon smoke shell. Large FLAK uses a large FLAK shell and inherits its effect.")
            .pointAt(util.vector().centerOf(2, 1, 2));
        scene.idle(110);
        scene.overlay().showControls(util.vector().centerOf(2, 1, 2), net.createmod.catnip.math.Pointing.DOWN, 80)
            .withItem(com.cbcatfix.munitions.CbcatFixMunitions.BIG_CLUSTER_ROCKET_ITEM.get().getDefaultInstance());
        scene.overlay().showText(100).attachKeyFrame().text("Cluster rockets preserve the chosen cluster payload and its submunition fuzes. One payload releases 8 parts; two matching payloads release 16.")
            .pointAt(util.vector().centerOf(2, 1, 2));
        scene.idle(110);
        scene.overlay().showControls(util.vector().centerOf(2, 1, 2), net.createmod.catnip.math.Pointing.DOWN, 80)
            .withItem(com.cbcatfix.munitions.CbcatFixMunitions.HEAVY_FLAK_ITEM.get().getDefaultInstance());
        scene.overlay().showText(120).attachKeyFrame().text("Small FLAK uses the autocannon round’s burst. Medium and large FLAK release a forward cone of fragments. Medium FLAK uses the heavy-autocannon shell; double payload releases twice as many fragments.")
            .pointAt(util.vector().centerOf(2, 1, 2));
        scene.idle(130);
        scene.markAsFinished();
    }
}
