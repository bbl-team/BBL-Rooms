package com.benbenlaw.roomopolis.screen;

import com.benbenlaw.roomopolis.compoment.RoomsDataComponents;
import com.benbenlaw.roomopolis.loader.TemplateData;
import com.benbenlaw.roomopolis.loader.TemplateDefinition;
import com.benbenlaw.roomopolis.mixin.GuiGraphicsExtractorAccessor;
import com.benbenlaw.roomopolis.event.client.ClientGlobalTemplates;
import com.benbenlaw.roomopolis.loader.CustomTemplate;
import com.benbenlaw.roomopolis.event.client.ClientCustomTemplates;
import com.benbenlaw.roomopolis.loader.GlobalTemplate;
import com.benbenlaw.roomopolis.network.packet.DeleteGlobalTemplatePacket;
import com.benbenlaw.roomopolis.network.packet.ShareTemplatePacket;
import com.benbenlaw.roomopolis.network.packet.SyncPlacerStack;
import com.benbenlaw.roomopolis.renderer.GuiRenderer;
import com.benbenlaw.roomopolis.renderer.GuiStructureRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;

public class TemplateScreen extends Screen {

    private static final int PANEL_WIDTH = 290;
    private static final int PANEL_HEIGHT = 176;
    private static final int MARGIN = 10;
    private static final int PREVIEW_SIZE = 96;
    private static final int BUTTON_HEIGHT = 20;

    private final Identifier templateId;
    private final Screen parent;
    private final PaletteVariant variant;

    private GuiRenderer renderer;
    private TemplateDefinition definition;
    private int panelX, panelY;

    private final List<PlacerUi.FlatButton> buttons = new ArrayList<>();
    private PlacerUi.FlatButton shareButton;

    public TemplateScreen(Identifier templateId, Screen parent) {
        this(templateId, parent, null);
    }

    public TemplateScreen(Identifier templateId, Screen parent, PaletteVariant variant) {
        super(Component.literal("Template Config"));
        this.templateId = templateId;
        this.parent = parent;
        this.variant = variant;
    }

    @Override
    protected void init() {

        if (renderer != null) renderer.close();
        renderer = new GuiRenderer(Minecraft.getInstance().renderBuffers().bufferSource());

        definition = TemplateData.getTemplateDefinition(templateId);

        panelX = (width - PANEL_WIDTH) / 2;
        panelY = (height - PANEL_HEIGHT) / 2;

        buttons.clear();

        int buttonY = panelY + PANEL_HEIGHT - MARGIN - BUTTON_HEIGHT;
        int x = panelX + MARGIN;

        buttons.add(new PlacerUi.FlatButton(Component.literal("<"), PlacerUi.Style.GREY, this::goBack)
                .bounds(x, buttonY, 24, BUTTON_HEIGHT));
        x += 24 + 4;

        buttons.add(new PlacerUi.FlatButton(Component.translatable("tooltip.rooms.blocklist"), PlacerUi.Style.BLUE,
                () -> Minecraft.getInstance().setScreen(new BlockListScreen(templateId, this)))
                .bounds(x, buttonY, 62, BUTTON_HEIGHT));
        x += 62 + 4;

        if (definition != null && definition.restrictions().showInPlacer() && !CustomTemplate.isCustomId(templateId)) {
            buttons.add(new PlacerUi.FlatButton(Component.translatable("tooltip.rooms.palette"), PlacerUi.Style.BLUE,
                    () -> Minecraft.getInstance().setScreen(new PaletteScreen(templateId, this)))
                    .bounds(x, buttonY, 56, BUTTON_HEIGHT));
            x += 56 + 4;
        }

        if (shareSource() != null) {
            shareButton = new PlacerUi.FlatButton(Component.translatable("tooltip.rooms.share"), PlacerUi.Style.BLUE, this::toggleShare)
                    .bounds(x, buttonY, 50, BUTTON_HEIGHT);
            buttons.add(shareButton);
        }

        buttons.add(new PlacerUi.FlatButton(Component.translatable("tooltip.rooms.apply"), PlacerUi.Style.GREEN, this::applyTemplate)
                .bounds(panelX + PANEL_WIDTH - MARGIN - 56, buttonY, 56, BUTTON_HEIGHT));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        PlacerUi.panel(graphics, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {

        super.extractRenderState(graphics, mouseX, mouseY, delta);

        if (definition == null) return;

        Font font = Minecraft.getInstance().font;

        graphics.text(font, variant != null ? variant.name() : Component.translatable(definition.translatableName()), panelX + MARGIN, panelY + 8, 0xFFFFFFFF, true);

        int previewX = panelX + MARGIN;
        int previewY = panelY + MARGIN + 14;
        PlacerUi.box(graphics, previewX, previewY, PREVIEW_SIZE, PREVIEW_SIZE, PlacerUi.BOX_BORDER);

        if (definition.restrictions().showInPlacer()) {

            float rotationTime = (System.currentTimeMillis() % 36000) / 10.0f;

            GuiStructureRenderState previewState = GuiStructureRenderState.simpleGuiRenderState(
                    null, rotationTime,
                    previewX + 2, previewY + 2, previewX + PREVIEW_SIZE - 2, previewY + PREVIEW_SIZE - 2,
                    1.0f, definition.templateId(), variant != null ? variant.previewKey() : templateId, definition.placement().rotation(), 70.0f
            );

            GuiRenderState stateObject = ((GuiGraphicsExtractorAccessor) graphics).getGuiRenderState();
            renderer.prepare(previewState, stateObject, Minecraft.getInstance().getWindow().getGuiScale());
        } else {
            graphics.centeredText(font, Component.translatable("tooltip.rooms.placer.hidden"),
                    previewX + PREVIEW_SIZE / 2, previewY + PREVIEW_SIZE / 2 - 4, PlacerUi.MUTED_COLOR);
        }

        int textX = previewX + PREVIEW_SIZE + MARGIN;
        int textWidth = panelX + PANEL_WIDTH - MARGIN - textX;
        int y = previewY;

        graphics.text(font, Component.translatable("tooltip.rooms.template.settings"), textX, y, PlacerUi.TITLE_COLOR, true);
        y += 14;

        for (TemplateRestrictionLines.Line line : TemplateRestrictionLines.build(definition, null, null, null)) {
            graphics.text(font, PlacerUi.fit(font, line.text(), textWidth), textX, y, 0xFFDDDDDD, false);
            y += 11;
        }

        if (shareButton != null) {
            boolean shared = findSharedEntry() != null;
            shareButton.label(Component.translatable(shared ? "tooltip.rooms.unshare" : "tooltip.rooms.share"));
            shareButton.style(shared ? PlacerUi.Style.RED : PlacerUi.Style.BLUE);
        }

        PlacerUi.renderAll(buttons, graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (PlacerUi.clickAny(buttons, event.x(), event.y())) return true;
        return super.mouseClicked(event, doubleClick);
    }

    private void applyTemplate() {

        var player = Minecraft.getInstance().player;
        if (player == null) return;

        if (variant != null) variant.apply(templateId);

        ItemStack stack = player.getMainHandItem();
        stack.set(RoomsDataComponents.TEMPLATE_ID, templateId);

        ClientPacketDistributor.sendToServer(new SyncPlacerStack(stack));

        closeAll();
    }

    private record ShareSource(String name, Identifier definition, java.util.Map<net.minecraft.world.level.block.Block, net.minecraft.world.level.block.Block> palette) {}

    private ShareSource shareSource() {

        if (variant != null && variant.shareable() != null) {
            var saved = variant.shareable();
            return new ShareSource(saved.name, saved.definitionId(), saved.blocks());
        }

        var player = Minecraft.getInstance().player;
        if (variant == null && player != null && CustomTemplate.isCustomId(templateId)) {
            CustomTemplate custom = ClientCustomTemplates.find(templateId);
            if (custom != null && custom.ownerUuid().equals(player.getUUID().toString())) {
                return new ShareSource(custom.name(), templateId, java.util.Map.of());
            }
        }

        return null;
    }

    private GlobalTemplate findSharedEntry() {

        var player = Minecraft.getInstance().player;
        ShareSource source = shareSource();
        if (player == null || source == null) return null;

        for (GlobalTemplate global : ClientGlobalTemplates.all()) {
            if (global.authorUuid().equals(player.getUUID().toString())
                    && global.definition().equals(source.definition())
                    && global.palette().equals(source.palette())) {
                return global;
            }
        }
        return null;
    }

    private void toggleShare() {

        GlobalTemplate shared = findSharedEntry();
        if (shared != null) {
            ClientPacketDistributor.sendToServer(new DeleteGlobalTemplatePacket(shared.id()));
            return;
        }

        ShareSource source = shareSource();
        if (source != null) {
            ClientPacketDistributor.sendToServer(new ShareTemplatePacket(source.name(), source.definition(), new java.util.HashMap<>(source.palette())));
        }
    }

    private void goBack() {
        if (renderer != null) renderer.close();
        renderer = null;
        Minecraft.getInstance().setScreen(parent);
    }

    private void closeAll() {
        if (renderer != null) renderer.close();
        renderer = null;
        if (parent instanceof PlacerScreen placerScreen) {
            placerScreen.onClose();
        }
        Minecraft.getInstance().setScreen(null);
    }

    @Override
    public void onClose() {
        goBack();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
