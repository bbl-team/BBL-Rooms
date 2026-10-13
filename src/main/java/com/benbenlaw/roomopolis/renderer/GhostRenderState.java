package com.benbenlaw.roomopolis.renderer;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;

public record GhostRenderState(ClientLevel realLevel, BlockPos pos, BlockState state, Map<BlockPos, BlockState> structure) implements DelegatingBlockRenderFakeLevel {

    @Override
    public BlockState getBlockState(BlockPos queried) {
        if (queried.equals(pos)) return state;
        BlockState neighbour = structure.get(queried);
        return neighbour != null ? neighbour : Blocks.AIR.defaultBlockState();
    }
}
