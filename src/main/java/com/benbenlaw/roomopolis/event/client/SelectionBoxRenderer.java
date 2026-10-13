package com.benbenlaw.roomopolis.event.client;

import com.benbenlaw.roomopolis.item.PlacerItem;
import com.benbenlaw.roomopolis.loader.CustomTemplateStore;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public class SelectionBoxRenderer {

    private static final double BLOCK_REACH = 24.0;
    private static final double AIR_DISTANCE = 6.0;

    private static final int CORNER_COLOR = 0xFFFFD700;
    private static final int BOX_COLOR = 0xFF00E5FF;
    private static final int TOO_LARGE_COLOR = 0xFFFF5555;

    public static BlockPos lookedAtBlock() {

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return null;

        HitResult hit = mc.player.pick(BLOCK_REACH, mc.getDeltaTracker().getGameTimeDeltaPartialTick(false), false);
        if (hit instanceof BlockHitResult blockHit && blockHit.getType() == HitResult.Type.BLOCK) {
            return blockHit.getBlockPos();
        }

        Vec3 point = mc.player.getEyePosition().add(mc.player.getLookAngle().scale(AIR_DISTANCE));
        return BlockPos.containing(point);
    }

    public static void render(RenderLevelStageEvent event) {

        if (!PlacerSelectionState.isActive()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.player.getMainHandItem().getItem() instanceof PlacerItem)) return;

        BlockPos first = PlacerSelectionState.first();
        if (first == null) {
            BlockPos looked = lookedAtBlock();
            if (looked != null) drawBox(event, looked, looked, CORNER_COLOR);
            return;
        }

        BlockPos other = PlacerSelectionState.second() != null ? PlacerSelectionState.second() : lookedAtBlock();

        drawBox(event, first, first, CORNER_COLOR);

        if (other != null) {
            Vec3i size = PlacerSelectionState.size(first, other);
            boolean tooLarge = size.getX() > CustomTemplateStore.MAX_SIDE || size.getY() > CustomTemplateStore.MAX_SIDE
                    || size.getZ() > CustomTemplateStore.MAX_SIDE
                    || (long) size.getX() * size.getY() * size.getZ() > CustomTemplateStore.MAX_VOLUME;

            drawBox(event, first, other, tooLarge ? TOO_LARGE_COLOR : BOX_COLOR);
            drawBox(event, other, other, CORNER_COLOR);
        }
    }

    private static void drawBox(RenderLevelStageEvent event, BlockPos a, BlockPos b, int color) {

        Minecraft mc = Minecraft.getInstance();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();

        AABB box = new AABB(
                Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()) + 1, Math.max(a.getY(), b.getY()) + 1, Math.max(a.getZ(), b.getZ()) + 1
        ).inflate(0.005);

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        VertexConsumer lines = bufferSource.getBuffer(RenderTypes.lines());

        ShapeRenderer.renderShape(poseStack, lines, Shapes.create(box), -cam.x, -cam.y, -cam.z, color, 3.0f);
        bufferSource.endBatch(RenderTypes.lines());
    }
}
