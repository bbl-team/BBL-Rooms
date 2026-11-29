package com.benbenlaw.roomopolis.util;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * How a template overlaps what is already in the world, so builds can be stacked onto each other.
 *
 * @param kept    world positions that are left as they are, and so cost nothing
 * @param blocked true if a different block is in the way
 */
public record BuildOverlap(Set<BlockPos> kept, boolean blocked) {

    public static BuildOverlap find(Level level, List<StructureTemplate.StructureBlockInfo> blocks, PlacementCalc.Result placement,
                                    Map<Block, Block> palette, boolean overrideExistingBlocks) {

        Set<BlockPos> kept = new HashSet<>();
        boolean blocked = false;

        for (StructureTemplate.StructureBlockInfo info : blocks) {

            BlockPos worldPos = StructureTemplate.calculateRelativePosition(placement.settings(), info.pos()).offset(placement.origin());
            BlockState existing = level.getBlockState(worldPos);
            boolean occupied = !existing.isAir() && !existing.canBeReplaced();

            if (info.state().isAir()) {
                // Empty space in a template only clears existing builds if the template is allowed to override them
                if (occupied && !overrideExistingBlocks) kept.add(worldPos);
                continue;
            }

            Block original = info.state().getBlock();

            if (existing.is(palette.getOrDefault(original, original))) {
                kept.add(worldPos);
            } else if (occupied && !overrideExistingBlocks) {
                blocked = true;
            }
        }

        return new BuildOverlap(kept, blocked);
    }
}
