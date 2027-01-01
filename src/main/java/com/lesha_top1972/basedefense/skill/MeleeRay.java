package com.lesha_top1972.basedefense.skill;

import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** Conservative broad phase. Exact block clipping and hit points still use vanilla raycasts. */
final class MeleeRay {
    private MeleeRay() {}

    static boolean mayHit(Vec3d from, Vec3d to, Box box) {
        // Allow for vanilla face tolerance and rounding at the world border.
        final double pad = 1e-5;
        if (Math.max(from.x, to.x) < box.minX - pad || Math.min(from.x, to.x) > box.maxX + pad
                || Math.max(from.z, to.z) < box.minZ - pad || Math.min(from.z, to.z) > box.maxZ + pad
                || Math.max(from.y, to.y) < box.minY - pad || Math.min(from.y, to.y) > box.maxY + pad)
            return false;
        // Project the box onto the horizontal normal of this swing ray.
        double dx = to.x - from.x, dz = to.z - from.z;
        double x = (box.minX - from.x) + (box.maxX - from.x);
        double z = (box.minZ - from.z) + (box.maxZ - from.z);
        double radius = Math.abs(dz) * (box.maxX - box.minX + 2 * pad)
                + Math.abs(dx) * (box.maxZ - box.minZ + 2 * pad);
        return Math.abs(x * dz - z * dx) <= radius;
    }
}
