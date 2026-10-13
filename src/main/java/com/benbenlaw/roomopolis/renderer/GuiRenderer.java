package com.benbenlaw.roomopolis.renderer;

import com.benbenlaw.roomopolis.event.client.GhostBlockEntityRenderer;
import com.benbenlaw.roomopolis.item.FakeStructureTemplateManager;
import com.benbenlaw.roomopolis.item.TemplatePaletteCache;
import com.benbenlaw.roomopolis.item.TemplateSizeCache;
import com.benbenlaw.roomopolis.loader.TemplateData;
import com.benbenlaw.roomopolis.util.BlockStateUtil;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class GuiRenderer extends PictureInPictureRenderer<GuiStructureRenderState> {

    private final ModelBlockRenderer blockRenderer;

    // Unique texture label per renderer instance
    private final String textureLabel;

    public GuiRenderer(MultiBufferSource.BufferSource bufferSource) {
        super(bufferSource);

        this.textureLabel = "roomopolis_placer_" + System.identityHashCode(this);

        this.blockRenderer = new ModelBlockRenderer(
                Minecraft.getInstance().options.ambientOcclusion().get(),
                false,
                Minecraft.getInstance().getBlockColors()
        );
    }

    @Override
    public Class<GuiStructureRenderState> getRenderStateClass() {
        return GuiStructureRenderState.class;
    }

    private RenderKey lastKey = null;

    private record RenderKey(Identifier templateId, Identifier definitionId, float rotationTime, Rotation rotation,
                             int x0, int y0, int x1, int y1, float inViewScale, int paletteHash) {}

    private static RenderKey keyOf(GuiStructureRenderState state) {
        var player = Minecraft.getInstance().player;
        int paletteHash = player == null ? 0 : TemplateData.getActivePalette(player.getUUID(), state.definitionId()).hashCode();
        return new RenderKey(state.templateId(), state.definitionId(), state.rotationTime(), state.facingRotation(),
                state.x0(), state.y0(), state.x1(), state.y1(), state.inViewScale(), paletteHash);
    }

    @Override
    protected boolean textureIsReadyToBlit(GuiStructureRenderState state) {
        return lastKey != null && lastKey.equals(keyOf(state));
    }

    @Override
    protected void renderToTexture(GuiStructureRenderState state, PoseStack poseStack) {
        Minecraft mc = Minecraft.getInstance();

        if (mc.level == null || state.templateId() == null) {
            return;
        }

        Identifier id = state.templateId();
        Identifier definitionId = state.definitionId();

        Vec3i size = TemplateSizeCache.getTemplateSize(id);
        List<TemplatePaletteCache.BlockPosWithState> blocks =
                TemplatePaletteCache.getRenderPalette(id);

        if (blocks == null || size == null) {

            var template = FakeStructureTemplateManager.INSTANCE.templates.get(id);

            if (template != null) {

                TemplatePaletteCache.cacheTemplate(id, template);
                TemplateSizeCache.setTemplateSize(id, template.getSize());

                size = template.getSize();
                blocks = TemplatePaletteCache.getRenderPalette(id);
            }
        }

        if (size == null || blocks == null || blocks.isEmpty()) {
            return;
        }

        float maxDim = Math.max(
                size.getX(),
                Math.max(size.getY(), size.getZ())
        );

        float scale = state.inViewScale() / Math.max(1.0f, maxDim);

        Rotation rotation = state.facingRotation();
        StructurePlaceSettings rotationSettings = new StructurePlaceSettings().setRotation(rotation).setMirror(Mirror.NONE);

        boolean swapXZ = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        float centerX = (swapXZ ? size.getZ() : size.getX()) / 2.0f;
        float centerZ = (swapXZ ? size.getX() : size.getZ()) / 2.0f;

        poseStack.pushPose();
        poseStack.translate(0, 0, 100.0f);
        poseStack.scale(scale, scale, scale);
        poseStack.mulPose(Axis.XP.rotationDegrees(210f));
        poseStack.mulPose(Axis.YP.rotationDegrees(state.rotationTime() / 3));
        poseStack.translate(-centerX, -size.getY() / 2.0f, -centerZ);

        Map<Block, Block> activePalette = TemplateData.getActivePalette(mc.player.getUUID(), definitionId);
        Map<BlockPos, BlockState> structure = new HashMap<>(blocks.size() * 2);

        for (var blockEntry : blocks) {

            BlockPos rotatedPos = StructureTemplate.calculateRelativePosition(rotationSettings, blockEntry.pos());
            BlockState rotatedBaseState = blockEntry.state().rotate(mc.level, blockEntry.pos(), rotation);

            Block replacement = activePalette.get(rotatedBaseState.getBlock());
            BlockState finalState = (replacement != null)
                    ? BlockStateUtil.copyProperties(rotatedBaseState, replacement.defaultBlockState())
                    : rotatedBaseState;

            structure.put(rotatedPos, finalState);
        }

        List<Map.Entry<BlockPos, BlockState>> entityBlocks = new ArrayList<>();

        for (var entry : structure.entrySet()) {
            boolean hadQuads = this.renderBlock(mc.level, entry.getValue(), entry.getKey(), structure, poseStack);
            if (!hadQuads && GhostBlockEntityRenderer.canRender(entry.getValue())) {
                entityBlocks.add(entry);
            }
        }

        this.bufferSource.endBatch();
        this.renderBlockEntities(mc, entityBlocks, poseStack);

        poseStack.popPose();
        this.bufferSource.endBatch();
        this.lastKey = keyOf(state);
    }

    private void renderBlockEntities(Minecraft mc, List<Map.Entry<BlockPos, BlockState>> entityBlocks, PoseStack poseStack) {

        if (entityBlocks.isEmpty()) return;

        FeatureRenderDispatcher featureRenderDispatcher = mc.gameRenderer.getFeatureRenderDispatcher();
        BlockEntityRenderDispatcher dispatcher = mc.getBlockEntityRenderDispatcher();
        CameraRenderState camera = new CameraRenderState();
        float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);

        mc.gameRenderer.getLighting().setupFor(Lighting.Entry.ENTITY_IN_UI);

        for (var entry : entityBlocks) {
            try {
                BlockEntity blockEntity = GhostBlockEntityRenderer.createBlockEntity(entry.getValue(), entry.getKey());
                if (blockEntity == null) continue;

                BlockEntityRenderState renderState = GhostBlockEntityRenderer.extractState(blockEntity, partialTick);
                if (renderState == null) continue;

                poseStack.pushPose();
                poseStack.translate(entry.getKey().getX(), entry.getKey().getY(), entry.getKey().getZ());
                dispatcher.submit(renderState, poseStack, featureRenderDispatcher.getSubmitNodeStorage(), camera);
                poseStack.popPose();
            } catch (RuntimeException ignored) {
            }
        }

        featureRenderDispatcher.renderAllFeatures();
    }

    private boolean renderBlock(
            ClientLevel level,
            BlockState state,
            BlockPos pos,
            Map<BlockPos, BlockState> structure,
            PoseStack poseStack
    ) {

        poseStack.pushPose();

        poseStack.translate(
                pos.getX(),
                pos.getY(),
                pos.getZ()
        );

        BlockStateModel model =
                Minecraft.getInstance()
                        .getModelManager()
                        .getBlockStateModelSet()
                        .get(state);

        int lightCoords = 15728880;

        var renderType =
                model.hasMaterialFlag(
                        net.minecraft.client.resources.model.geometry.BakedQuad.FLAG_TRANSLUCENT
                )
                        ? Sheets.translucentBlockSheet()
                        : Sheets.cutoutBlockSheet();

        VertexConsumer buffer =
                this.bufferSource.getBuffer(renderType);

        int[] quadCount = {0};

        BlockQuadOutput output = (_, _, _, quad, instance) -> {

            quadCount[0]++;
            instance.setLightCoords(lightCoords);

            buffer.putBakedQuad(
                    poseStack.last(),
                    quad,
                    instance
            );
        };

        this.blockRenderer.tesselateBlock(
                output,
                0,
                0,
                0,
                new GhostRenderState(level, pos, state, structure),
                pos,
                state,
                model,
                0
        );

        poseStack.popPose();
        return quadCount[0] > 0 || state.isAir();
    }

    @Override
    protected float getTranslateY(int height, int guiScale) {
        return height / 2.0F;
    }

    @Override
    protected String getTextureLabel() {
        return this.textureLabel;
    }
}