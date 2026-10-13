package com.benbenlaw.roomopolis.event.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;
import com.benbenlaw.roomopolis.renderer.GhostSubmitCollector;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

import java.util.ArrayList;
import java.util.List;

public class GhostBlockEntityRenderer {

    private static final int FULL_BRIGHT = 15728880;

    private record Ghost(BlockState state, BlockPos pos) {}

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final List<Ghost> pending = new ArrayList<>();
    private static boolean failed = false;

    public static void clear() {
        pending.clear();
    }

    public static boolean canRender(BlockState state) {
        return state.getBlock() instanceof EntityBlock;
    }

    public static void queue(BlockState state, BlockPos worldPos) {
        pending.add(new Ghost(state, worldPos.immutable()));
    }

    public static void submit(SubmitCustomGeometryEvent event) {

        if (pending.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            pending.clear();
            return;
        }

        BlockEntityRenderDispatcher dispatcher = mc.getBlockEntityRenderDispatcher();
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack poseStack = event.getPoseStack();
        float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);

        SubmitNodeCollector collector = new GhostSubmitCollector(event.getSubmitNodeCollector());

        for (Ghost ghost : pending) {
            try {
                renderGhost(mc, dispatcher, event, collector, poseStack, cam, partialTick, ghost);
            } catch (RuntimeException e) {
                if (!failed) {
                    LOGGER.warn("Could not render ghost block entity for {}", ghost.state(), e);
                    failed = true;
                }
            }
        }

        pending.clear();
    }

    private static void renderGhost(Minecraft mc, BlockEntityRenderDispatcher dispatcher, SubmitCustomGeometryEvent event,
                                    SubmitNodeCollector collector, PoseStack poseStack, Vec3 cam, float partialTick, Ghost ghost) {

        BlockEntity blockEntity = ((EntityBlock) ghost.state().getBlock()).newBlockEntity(ghost.pos(), ghost.state());
        if (blockEntity == null) return;

        blockEntity.setLevel(mc.level);

        BlockEntityRenderState renderState = dispatcher.tryExtractRenderState(blockEntity, partialTick, null, null);
        if (renderState == null) return;

        renderState.lightCoords = FULL_BRIGHT;

        poseStack.pushPose();
        poseStack.translate(ghost.pos().getX() - cam.x, ghost.pos().getY() - cam.y, ghost.pos().getZ() - cam.z);
        dispatcher.submit(renderState, poseStack, collector, event.getLevelRenderState().cameraRenderState);
        poseStack.popPose();
    }

    public static BlockEntity createBlockEntity(BlockState state, BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !canRender(state)) return null;

        BlockEntity blockEntity = ((EntityBlock) state.getBlock()).newBlockEntity(pos, state);
        if (blockEntity != null) blockEntity.setLevel(mc.level);
        return blockEntity;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static BlockEntityRenderState extractState(BlockEntity blockEntity, float partialTick) {
        BlockEntityRenderer renderer = Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(blockEntity);
        if (renderer == null) return null;

        BlockEntityRenderState state = renderer.createRenderState();
        renderer.extractRenderState(blockEntity, state, partialTick, Vec3.atCenterOf(blockEntity.getBlockPos()), null);
        state.lightCoords = FULL_BRIGHT;
        return state;
    }
}
