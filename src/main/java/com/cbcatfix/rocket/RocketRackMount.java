package com.cbcatfix.rocket;

import java.util.ArrayList;
import java.util.Locale;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Side occupied by the base when looking along the rack. Old saves have no anchor. */
public enum RocketRackMount implements StringRepresentable {
    FREE, BOTTOM, LEFT, TOP, RIGHT;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static RocketRackMount forSupport(Direction facing, Direction support) {
        for (var mount : values()) {
            if (mount != FREE && mount.support(facing) == support) return mount;
        }
        throw new IllegalArgumentException("Rack direction must be parallel to the clicked face");
    }

    public Direction support(Direction facing) {
        // A north-facing model rotated up by Minecraft has its bottom against the north wall.
        Direction bottom = switch (facing) {
            case UP -> Direction.NORTH;
            case DOWN -> Direction.SOUTH;
            default -> Direction.DOWN;
        };
        Direction right = facing.getAxis().isVertical() ? Direction.EAST : facing.getClockWise();
        return switch (this) {
            case FREE, BOTTOM -> bottom;
            case TOP -> bottom.getOpposite();
            case LEFT -> right.getOpposite();
            case RIGHT -> right;
        };
    }

    /** Convert model pixels to block-relative coordinates, with the front at local Z = 0. */
    private Vec3 point(Direction facing, double x, double y, double z) {
        Vec3 front = Vec3.atLowerCornerOf(facing.getNormal());
        Vec3 out = Vec3.atLowerCornerOf(support(facing).getOpposite().getNormal());
        Vec3 right = front.cross(out);
        return new Vec3(0.5, 0.5, 0.5).add(right.scale((x - 8) / 16))
            .add(out.scale((y - 8) / 16)).add(front.scale((8 - z) / 16));
    }

    Vec3i right(Direction facing) {
        return support(facing).getNormal().cross(facing.getNormal());
    }

    private static double slotPitch(int capacity) {
        return 15.0 / capacity;
    }

    static int slotAtOffset(double offset, int capacity) {
        return Math.clamp((int) Math.floor(offset * 16 / slotPitch(capacity) + capacity * 0.5), 0, capacity - 1);
    }

    private static double slotX(int slot, int capacity) {
        return 0.5 + (slot + 0.5) * slotPitch(capacity);
    }

    Vec3 slotCenter(Direction facing, int slot, int capacity, int length) {
        return point(facing, slotX(slot, capacity), 8, 8).relative(facing, (length - 1) * 0.5);
    }

    // Match the rail, tie and clamp cuboids in gradle/rocket-models.gradle in local model pixels.
    VoxelShape shape(Direction facing, RocketBalance.Tier tier, int capacity, boolean end, int occupied) {
        var parts = new ArrayList<VoxelShape>();
        parts.add(box(facing, 1, 0, 0, 5, 2, 16));
        parts.add(box(facing, 11, 0, 0, 15, 2, 16));
        double tieY = tier == RocketBalance.Tier.BIG ? 3 : 4;
        for (int z = 3; z <= 11; z += 8) {
            parts.add(box(facing, 5, 0, z, 11, 2, z + 2));
            parts.add(box(facing, 7, 2, z, 9, tieY, z + 2));
            parts.add(box(facing, 1, tieY, z, 15, tieY + 1, z + 2));
        }

        double half = switch (tier) { case SMALL -> 1; case MEDIUM -> 1.75; case BIG -> 2; };
        double top = switch (tier) { case SMALL -> 6.5; case MEDIUM -> 5.75; case BIG -> 4.75; };
        double raised = top + (tier == RocketBalance.Tier.SMALL ? 0.375 : 0.125);
        double radius = RocketGeometry.stackBodyWidth(tier) * 8;
        for (int slot = 0; slot < capacity; slot++) {
            double x = slotX(slot, capacity);
            parts.add(box(facing, x - half, tieY + 1, 0, x + half, top, 16));
            if (end) {
                parts.add(box(facing, x - half * 0.7, top, 6, x + half * 0.7, raised, 10));
                if (slot == 0 || slot == capacity - 1) {
                    parts.add(box(facing, x - half, tieY + 0.5, 0, x + half, tieY + 1, 1.5));
                }
            }
            if ((occupied & (1 << slot)) != 0) {
                parts.add(box(facing, x - radius, 8 - radius, 0, x + radius, 8 + radius, 16));
            }
        }
        return Shapes.or(Shapes.empty(), parts.toArray(VoxelShape[]::new));
    }

    private VoxelShape box(Direction facing, double x0, double y0, double z0, double x1, double y1, double z1) {
        return Shapes.create(new AABB(point(facing, x0, y0, z0), point(facing, x1, y1, z1)));
    }
}
