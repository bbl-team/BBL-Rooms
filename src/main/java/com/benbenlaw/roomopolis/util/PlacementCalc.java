package com.benbenlaw.roomopolis.util;

import com.benbenlaw.roomopolis.loader.TemplateDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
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

    /** The first position above the ground, treating replaceable blocks such as grass and snow as empty space. */
    private static BlockPos aboveGround(BlockGetter level, BlockPos clickedPos) {
        BlockPos ground = clickedPos;

        while (true) {
            BlockState state = level.getBlockState(ground);
            if (state.isAir() || !state.is(BlockTags.REPLACEABLE)) return ground.above();
            ground = ground.below();
        }
    }

    public static Result compute(BlockGetter level, TemplateDefinition definition, Vec3i size, BlockPos clickedPos, Direction face,
                                 Direction playerHorizontal, int rotationSteps, BlockPos nudge) {

        boolean onGround = face == Direction.UP;
        Rotation baseRotation = DirectionUtil.getRotationFromDirection(onGround ? playerHorizontal.getOpposite() : face);

        Rotation rotation = DirectionUtil.combineRotation(baseRotation, definition.placement().rotation());
        rotation = DirectionUtil.combineRotation(rotation, stepsToRotation(rotationSteps));

        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setRotation(rotation)
                .setMirror(Mirror.NONE)
                .setIgnoreEntities(false);

        // On top of a block the structure's bottom layer rests on it, otherwise it is centred out from the clicked face
        int verticalOffset = onGround ? 0 : -size.getY() / 2;
        BlockPos centerOffset = new BlockPos(-size.getX() / 2, verticalOffset, -size.getZ() / 2);
        BlockPos adjusted = StructureTemplate.calculateRelativePosition(settings, centerOffset);
        int forward = Math.max(size.getX() / 2, 1) + 1 + definition.placement().frontAdjustment();

        BlockPos anchor = onGround ? aboveGround(level, clickedPos) : clickedPos.relative(face.getOpposite(), forward);

        BlockPos origin = anchor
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
