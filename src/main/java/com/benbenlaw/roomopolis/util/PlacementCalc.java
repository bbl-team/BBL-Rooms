package com.benbenlaw.roomopolis.util;

import com.benbenlaw.roomopolis.loader.TemplateDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

public class PlacementCalc {

    public static final int MAX_NUDGE = 32;

    public record Result(BlockPos origin, Rotation rotation, StructurePlaceSettings settings) {}

    public static Rotation stepsToRotation(int steps) {
        return switch (Math.floorMod(steps, 4)) {
            case 1 -> Rotation.CLOCKWISE_90;
            case 2 -> Rotation.CLOCKWISE_180;
            case 3 -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    public static Result compute(TemplateDefinition definition, Vec3i size, BlockPos clickedPos, Direction face,
                                 Direction playerHorizontal, int rotationSteps, BlockPos nudge) {

        Rotation baseRotation = DirectionUtil.getRotationFromDirection(face);
        BlockPos anchor = clickedPos;

        if (face == Direction.UP) {
            anchor = clickedPos.above(3);
            baseRotation = DirectionUtil.getRotationFromDirection(playerHorizontal.getOpposite());
        }

        Rotation rotation = DirectionUtil.combineRotation(baseRotation, definition.placement().rotation());
        rotation = DirectionUtil.combineRotation(rotation, stepsToRotation(rotationSteps));

        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setRotation(rotation)
                .setMirror(Mirror.NONE)
                .setIgnoreEntities(false);

        BlockPos centerOffset = new BlockPos(-size.getX() / 2, -size.getY() / 2, -size.getZ() / 2);
        BlockPos adjusted = StructureTemplate.calculateRelativePosition(settings, centerOffset);
        int forward = Math.max(size.getX() / 2, 1) + 1 + definition.placement().frontAdjustment();

        BlockPos origin = anchor.relative(face.getOpposite(), forward)
                .offset(adjusted)
                .above(definition.placement().heightAdjustment())
                .offset(nudge);

        return new Result(origin, rotation, settings);
    }

    public static BlockPos clampNudge(BlockPos nudge) {
        return new BlockPos(
                Math.clamp(nudge.getX(), -MAX_NUDGE, MAX_NUDGE),
                Math.clamp(nudge.getY(), -MAX_NUDGE, MAX_NUDGE),
                Math.clamp(nudge.getZ(), -MAX_NUDGE, MAX_NUDGE)
        );
    }
}
