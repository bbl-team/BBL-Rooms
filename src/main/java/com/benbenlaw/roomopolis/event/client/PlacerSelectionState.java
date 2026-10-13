package com.benbenlaw.roomopolis.event.client;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;

public class PlacerSelectionState {

    private static boolean active = false;
    private static BlockPos first = null;
    private static BlockPos second = null;

    public static boolean isActive() {
        return active;
    }

    public static BlockPos first() {
        return first;
    }

    public static BlockPos second() {
        return second;
    }

    public static void start() {
        active = true;
        first = null;
        second = null;
    }

    public static void cancel() {
        active = false;
        first = null;
        second = null;
    }

    public static boolean setCorner(BlockPos pos) {
        if (first == null) {
            first = pos;
            return false;
        }
        second = pos;
        return true;
    }

    public static Vec3i size(BlockPos a, BlockPos b) {
        return new Vec3i(
                Math.abs(a.getX() - b.getX()) + 1,
                Math.abs(a.getY() - b.getY()) + 1,
                Math.abs(a.getZ() - b.getZ()) + 1
        );
    }
}
