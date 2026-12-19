package com.cbcatfix.rocket;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Shared by the interaction ray, client outlines and control band on every rocket size. */
public record RocketAttachmentZones(Vec3 center, Direction facing, RocketBalance.Tier tier, double width) {
    public enum Part { FUZE, MODULE, BODY }

    // Distances from the nose toward the tail, in blocks. The fuze protrudes one pixel.
    private static final double TIP = -1.0 / 16;
    private static final double JOINT = 3.0 / 16;
    private static final double MODULE_END = 9.0 / 16;

    public static double moduleOffset(RocketBalance.Tier tier) {
        return RocketGeometry.bodyLength(tier) * 0.5 - (JOINT + MODULE_END) * 0.5;
    }

    public Part at(Vec3 point) {
        var offset = point.subtract(center);
        double axial = offset.get(facing.getAxis()) * facing.getAxisDirection().getStep();
        double depth = RocketGeometry.bodyLength(tier) * 0.5 - axial;
        if (depth < TIP || depth >= MODULE_END) return Part.BODY;
        // A rail or an empty slot near a rocket must never accept a component on its behalf.
        double radius = width * 0.5 + 1.0e-6;
        var cross = offset.with(facing.getAxis(), 0);
        if (Math.abs(cross.x) > radius || Math.abs(cross.y) > radius || Math.abs(cross.z) > radius) {
            return Part.BODY;
        }
        return depth < JOINT ? Part.FUZE : Part.MODULE;
    }

    public AABB fuze() {
        double offset = RocketGeometry.bodyLength(tier) * 0.5 - (TIP + JOINT) * 0.5;
        return box(offset, (JOINT - TIP) * 0.5, width * 0.5);
    }

    public AABB module() {
        // The band projects slightly beyond the skin. Only expand the transverse axes.
        return box(moduleOffset(tier), (MODULE_END - JOINT) * 0.5, width * 0.5 + 1.0 / 128);
    }

    private AABB box(double offset, double halfLength, double radius) {
        var point = center.relative(facing, offset);
        var axis = facing.getAxis();
        return new AABB(point, point).inflate(
            axis == Direction.Axis.X ? halfLength : radius,
            axis == Direction.Axis.Y ? halfLength : radius,
            axis == Direction.Axis.Z ? halfLength : radius);
    }
}
