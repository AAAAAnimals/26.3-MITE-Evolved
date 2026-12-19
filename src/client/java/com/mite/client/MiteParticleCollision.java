package com.mite.client;

import java.util.List;
import net.minecraft.world.phys.AABB;

/** R196 nn:990-1033. One scalar clip per axis. The caller retains the Y, X, Z sequence. */
final class MiteParticleCollision {
    private MiteParticleCollision() { }

    @FunctionalInterface
    interface ResultFactory<T> { T create(AABB box, double delta); }

    static <T> T clip(AABB moving, List<AABB> obstacles, int axis, double delta, float extent,
                      ResultFactory<T> result) {
        double lo = axis == 0 ? moving.minX : axis == 1 ? moving.minY : moving.minZ;
        double hi = axis == 0 ? moving.maxX : axis == 1 ? moving.maxY : moving.maxZ;
        double positive = Double.NaN, negative = Double.NaN;
        for (AABB box : obstacles) {
            if (axis != 0 && (!(moving.maxX > box.minX) || !(moving.minX < box.maxX))) continue;
            if (axis != 1 && (!(moving.maxY > box.minY) || !(moving.minY < box.maxY))) continue;
            if (axis != 2 && (!(moving.maxZ > box.minZ) || !(moving.minZ < box.maxZ))) continue;
            double min = axis == 0 ? box.minX : axis == 1 ? box.minY : box.minZ;
            double max = axis == 0 ? box.maxX : axis == 1 ? box.maxY : box.maxZ;
            if (delta > 0.0 && hi <= min) {
                if (Double.isNaN(positive) || positive > min) positive = min;
                double gap = min - hi;
                if (gap < delta) delta = gap;
            }
            if (delta < 0.0 && lo >= max) {
                if (Double.isNaN(negative) || negative < max) negative = max;
                double gap = max - lo;
                if (gap > delta) delta = gap;
            }
        }
        if (!Double.isNaN(positive)) { hi = positive; lo = positive - extent; }
        else if (!Double.isNaN(negative)) { lo = negative; hi = negative + extent; }
        else { lo += delta; hi += delta; }
        return result.create(new AABB(axis == 0 ? lo : moving.minX, axis == 1 ? lo : moving.minY,
                axis == 2 ? lo : moving.minZ, axis == 0 ? hi : moving.maxX,
                axis == 1 ? hi : moving.maxY, axis == 2 ? hi : moving.maxZ), delta);
    }
}
