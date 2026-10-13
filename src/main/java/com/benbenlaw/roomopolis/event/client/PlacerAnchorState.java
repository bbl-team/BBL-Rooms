package com.benbenlaw.roomopolis.event.client;

import com.benbenlaw.roomopolis.network.packet.PlaceTemplatePacket;
import com.benbenlaw.roomopolis.util.PlacementCalc;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;

public class PlacerAnchorState {

    private static boolean anchored = false;
    private static Identifier definitionId = null;
    private static BlockPos clickedPos = BlockPos.ZERO;
    private static Direction face = Direction.NORTH;
    private static Direction horizontal = Direction.NORTH;
    private static int rotationSteps = 0;
    private static BlockPos nudge = BlockPos.ZERO;

    public static boolean isAnchored() {
        return anchored;
    }

    public static Identifier definitionId() {
        return definitionId;
    }

    public static BlockPos clickedPos() {
        return clickedPos;
    }

    public static Direction face() {
        return face;
    }

    public static Direction horizontal() {
        return horizontal;
    }

    public static int rotationSteps() {
        return rotationSteps;
    }

    public static BlockPos nudge() {
        return nudge;
    }

    public static void anchor(Identifier definition, BlockPos pos, Direction clickedFace, Direction playerHorizontal) {
        anchored = true;
        definitionId = definition;
        clickedPos = pos;
        face = clickedFace;
        horizontal = playerHorizontal;
        rotationSteps = 0;
        nudge = BlockPos.ZERO;
    }

    public static void clear() {
        anchored = false;
        definitionId = null;
        rotationSteps = 0;
        nudge = BlockPos.ZERO;
    }

    public static void nudge(Direction direction) {
        nudge = PlacementCalc.clampNudge(nudge.relative(direction));
    }

    public static void resetAdjustments() {
        rotationSteps = 0;
        nudge = BlockPos.ZERO;
    }

    public static void rotate(int steps) {
        rotationSteps = Math.floorMod(rotationSteps + steps, 4);
    }

    public static PlaceTemplatePacket toPacket() {
        return new PlaceTemplatePacket(clickedPos, face, horizontal, rotationSteps, nudge);
    }
}
