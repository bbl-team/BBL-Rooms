package com.benbenlaw.roomopolis.screen;

import com.benbenlaw.roomopolis.compoment.RoomsDataComponents;
import com.benbenlaw.roomopolis.loader.TemplateData;
import com.benbenlaw.roomopolis.loader.TemplateDefinition;
import com.benbenlaw.roomopolis.mixin.GuiGraphicsExtractorAccessor;
import com.benbenlaw.roomopolis.loader.SavedTemplates;
import com.benbenlaw.roomopolis.network.packet.SyncFullPalette;
import com.benbenlaw.roomopolis.network.packet.SyncPaletteSelection;
import com.benbenlaw.roomopolis.network.packet.SyncPlacerStack;
import com.benbenlaw.roomopolis.renderer.GuiRenderer;
import com.benbenlaw.roomopolis.renderer.GuiStructureRenderState;
import net.minecraft.client.gui.Font;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.List;
import java.util.Map;

public class PaletteScreen extends Screen {

    private static final int PALETTE_X = 92;
    private static final int PALETTE_Y = 17;
    private static final int RESULTS_X = 115;
    private static final int RESULTS_Y = 17;
    private static final int SLOT_SPACING = 16;
    private static final int SLOT_COLUMNS = 7;
    private static final int VISIBLE_ROWS = 7;
    private static final int SCROLL_AREA_HEIGHT = VISIBLE_ROWS * SLOT_SPACING;
    private static final int SCROLLBAR_WIDTH = 4;
    private static final int SCROLLBAR_TRACK_COLOR = PlacerUi.SCROLLBAR_TRACK_COLOR;
    private static final int SCROLLBAR_THUMB_COLOR = PlacerUi.SCROLLBAR_THUMB_COLOR;

    private final Identifier templateId;
    private final Screen parent;

    private final int imageWidth = 240;
    private final int imageHeight = 172;

    private final java.util.List<PlacerUi.FlatButton> buttons = new java.util.ArrayList<>();

    private static final int POPUP_WIDTH = 170;
    private static final int POPUP_HEIGHT = 80;

    private final java.util.List<PlacerUi.FlatButton> popupButtons = new java.util.ArrayList<>();
    private EditBox nameBox;
    private boolean popupOpen = false;
    private String popupText = "";

    private TemplateDefinition definition;
    private GuiRenderer renderer;

    private Block selectedSource;

    private int paletteScrollOffset = 0;
    private int resultsScrollOffset = 0;

    private String searchQuery = "";

    public PaletteScreen(Identifier id, Screen parent) {
        super(Component.literal("Palette Editor"));
        this.templateId = id;
        this.parent = parent;
    }

    private Map<Block, List<Block>> resolvedPalettes() {
        return TemplateData.getResolvedPalettes(templateId);
    }

    private List<Block> filteredReplacements() {
        if (selectedSource == null) return List.of();
        List<Block> replacements = resolvedPalettes().get(selectedSource);
        if (replacements == null) return List.of();
        if (searchQuery.isEmpty()) return replacements;
        return replacements.stream()
                .filter(block -> {
                    String id = BuiltInRegistries.BLOCK.getKey(block).toString();
                    String name = block.getName().getString().toLowerCase();
                    return id.contains(searchQuery) || name.contains(searchQuery);
                })
                .toList();
    }

    private int paletteColumnCount() {
        return (int) Math.ceil((double) resolvedPalettes().size() / SLOT_COLUMNS);
    }

    private int maxPaletteScroll() {
        return Math.max(0, paletteColumnCount() - 1);
    }

    private int maxResultsScroll() {
        if (selectedSource == null) return 0;
        List<Block> replacements = filteredReplacements();
        if (replacements.isEmpty()) return 0;
        int rowsWithout = (int) Math.ceil((double) replacements.size() / SLOT_COLUMNS);
        if (rowsWithout <= VISIBLE_ROWS) return 0;
        int rowsWith = (int) Math.ceil((double) replacements.size() / (SLOT_COLUMNS - 1));
        return Math.max(0, rowsWith - VISIBLE_ROWS);
    }

    private int visibleResultColumns() {
        return maxResultsScroll() > 0 ? SLOT_COLUMNS - 1 : SLOT_COLUMNS;
    }

    private void scrollPalette(int delta) {
        paletteScrollOffset = Math.clamp(paletteScrollOffset + delta, 0, maxPaletteScroll());
    }

    private void scrollResults(int delta) {
        resultsScrollOffset = Math.clamp(resultsScrollOffset + delta, 0, maxResultsScroll());
    }

    @Override
    protected void init() {
        this.definition = TemplateData.getTemplateDefinition(templateId);
        this.renderer = new GuiRenderer(Minecraft.getInstance().renderBuffers().bufferSource());

        paletteScrollOffset = 0;
        resultsScrollOffset = 0;

        int x = (width - imageWidth) / 2;
        int y = (height - imageHeight) / 2;

        buttons.clear();

        buttons.add(new PlacerUi.FlatButton(Component.literal("<"), PlacerUi.Style.GREY, this::onClose)
                .bounds(x + 8, y + 142, 22, 20));

        buttons.add(new PlacerUi.FlatButton(Component.translatable("tooltip.rooms.palette.reset"), PlacerUi.Style.GREY, () -> {
            TemplateData.clearPalette(Minecraft.getInstance().player.getUUID(), templateId);
            ClientPacketDistributor.sendToServer(new SyncFullPalette(templateId, Map.of()));
        }).bounds(x + 33, y + 142, 38, 20));

        buttons.add(new PlacerUi.FlatButton(Component.translatable("tooltip.rooms.palette.save"), PlacerUi.Style.BLUE, this::openSavePopup)
                .bounds(x + 74, y + 142, 38, 20));

        EditBox searchBox = new EditBox(Minecraft.getInstance().font, x + 115, y + 142, 60, 20, Component.literal("Search"));
        searchBox.setMaxLength(32);
        searchBox.setHint(Component.translatable("tooltip.rooms.palette.search").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        searchBox.setResponder(text -> {
            searchQuery = text.toLowerCase();
            resultsScrollOffset = 0;
        });
        addRenderableWidget(searchBox);

        buttons.add(new PlacerUi.FlatButton(Component.translatable("tooltip.rooms.apply"), PlacerUi.Style.GREEN, this::applyTemplate)
                .bounds(x + 178, y + 142, 54, 20));

        int popupX = (width - POPUP_WIDTH) / 2;
        int popupY = (height - POPUP_HEIGHT) / 2;

        nameBox = new EditBox(Minecraft.getInstance().font, popupX + 8, popupY + 26, POPUP_WIDTH - 16, 18, Component.literal("Name"));
        nameBox.setMaxLength(32);
        nameBox.setValue(popupText);
        nameBox.setResponder(text -> popupText = text);
        nameBox.visible = popupOpen;
        addWidget(nameBox);

        popupButtons.clear();
        popupButtons.add(new PlacerUi.FlatButton(Component.translatable("tooltip.rooms.cancel"), PlacerUi.Style.GREY, this::closePopup)
                .bounds(popupX + 8, popupY + POPUP_HEIGHT - 28, 74, 20));
        popupButtons.add(new PlacerUi.FlatButton(Component.translatable("tooltip.rooms.palette.save"), PlacerUi.Style.GREEN, this::confirmSave)
                .bounds(popupX + POPUP_WIDTH - 82, popupY + POPUP_HEIGHT - 28, 74, 20));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int guiX = (width - imageWidth) / 2;
        int guiY = (height - imageHeight) / 2;

        int delta = scrollY > 0 ? -1 : 1;

        boolean overPalette = mouseX >= guiX + PALETTE_X
                && mouseX < guiX + RESULTS_X
                && mouseY >= guiY + PALETTE_Y
                && mouseY < guiY + PALETTE_Y + SCROLL_AREA_HEIGHT;

        boolean overResults = mouseX >= guiX + RESULTS_X
                && mouseX < guiX + imageWidth
                && mouseY >= guiY + RESULTS_Y
                && mouseY < guiY + RESULTS_Y + SCROLL_AREA_HEIGHT;

        if (overPalette) {
            scrollPalette(delta);
            return true;
        } else if (overResults) {
            scrollResults(delta);
            return true;
        }

        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (popupOpen) {
            if (PlacerUi.clickAny(popupButtons, event.x(), event.y())) return true;
            if (nameBox.mouseClicked(event, doubleClick)) {
                setFocused(nameBox);
            }
            return true;
        }

        if (PlacerUi.clickAny(buttons, event.x(), event.y())) return true;

        Map<Block, List<Block>> palettes = resolvedPalettes();
        if (palettes.isEmpty()) return super.mouseClicked(event, doubleClick);

        int guiX = (width - imageWidth) / 2;
        int guiY = (height - imageHeight) / 2;

        int i = 0;
        for (Block source : palettes.keySet()) {
            int col = i / SLOT_COLUMNS;
            int row = i % SLOT_COLUMNS;

            int xPos = guiX + PALETTE_X + ((col - paletteScrollOffset) * SLOT_SPACING);
            int yPos = guiY + PALETTE_Y + (row * SLOT_SPACING);

            if (xPos >= guiX + PALETTE_X && xPos < guiX + RESULTS_X) {
                if (isInside(event.x(), event.y(), xPos, yPos)) {
                    selectedSource = source;
                    resultsScrollOffset = 0;
                    searchQuery = "";
                    return true;
                }
            }
            i++;
        }

        if (selectedSource != null) {
            List<Block> replacements = filteredReplacements();
            if (!replacements.isEmpty()) {
                int visibleCols = visibleResultColumns();

                int j = 0;
                for (Block target : replacements) {
                    int col = j % visibleCols;
                    int row = j / visibleCols;

                    if (col >= visibleCols) {
                        j++;
                        continue;
                    }

                    int rx = guiX + RESULTS_X + (col * SLOT_SPACING);
                    int ry = guiY + RESULTS_Y + ((row - resultsScrollOffset) * SLOT_SPACING);

                    if (ry >= guiY + RESULTS_Y && ry < guiY + RESULTS_Y + SCROLL_AREA_HEIGHT) {
                        if (isInside(event.x(), event.y(), rx, ry)) {
                            TemplateData.setPaletteMapping(Minecraft.getInstance().player.getUUID(), templateId, selectedSource, target);
                            ClientPacketDistributor.sendToServer(new SyncPaletteSelection(templateId, selectedSource, target));
                            return true;
                        }
                    }
                    j++;
                }
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    private boolean isInside(double mx, double my, int x, int y) {
        return mx >= x && mx <= x + 16 && my >= y && my <= y + 16;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);

        int x = (width - imageWidth) / 2;
        int y = (height - imageHeight) / 2;

        PlacerUi.panel(graphics, x, y, imageWidth, imageHeight);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        renderContent(graphics, popupOpen ? -1000 : mouseX, popupOpen ? -1000 : mouseY, delta);

        if (popupOpen) {
            renderPopup(graphics, mouseX, mouseY, delta);
        }
    }

    private void renderPopup(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {

        Font font = Minecraft.getInstance().font;
        int popupX = (width - POPUP_WIDTH) / 2;
        int popupY = (height - POPUP_HEIGHT) / 2;

        PlacerUi.dim(graphics, width, height);
        PlacerUi.panel(graphics, popupX, popupY, POPUP_WIDTH, POPUP_HEIGHT);

        graphics.text(font, Component.translatable("tooltip.rooms.palette.save_title"), popupX + 8, popupY + 8, PlacerUi.TITLE_COLOR, true);
        graphics.text(font, Component.translatable("tooltip.rooms.palette.name"), popupX + 8, popupY + 17, PlacerUi.MUTED_COLOR, false);

        nameBox.extractRenderState(graphics, mouseX, mouseY, delta);
        PlacerUi.renderAll(popupButtons, graphics, mouseX, mouseY);
    }

    private void renderContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        int x = (width - imageWidth) / 2;
        int y = (height - imageHeight) / 2;

        PlacerUi.renderAll(buttons, graphics, mouseX, mouseY);

        if (definition == null) return;

        if (resolvedPalettes().isEmpty()) {
            graphics.text(Minecraft.getInstance().font, Component.translatable("tooltip.rooms.palette.empty"),
                    x + 8, y + 24, PlacerUi.MUTED_COLOR, false);
            return;
        }

        drawStructurePreview(graphics, x, y);
        drawPaletteUI(graphics, x, y);
        drawScrollbars(graphics, x, y);
    }

    private void drawStructurePreview(GuiGraphicsExtractor graphics, int x, int y) {
        Font font = Minecraft.getInstance().font;
        graphics.text(font, PlacerUi.fit(font, Component.translatable("tooltip.rooms.palette_preview"), imageWidth - 16),
                x + 8, y + 6, PlacerUi.TITLE_COLOR, true);

        PlacerUi.box(graphics, x + 8, y + 18, 82, 82, PlacerUi.BOX_BORDER);

        float rotationTime = (System.currentTimeMillis() % 36000) / 10.0f;

        GuiStructureRenderState preview = GuiStructureRenderState.simpleGuiRenderState(
                null, rotationTime, x + 10, y + 20, x + 88, y + 98, 1.0f,
                definition.templateId(), templateId, definition.placement().rotation(), 50.0f);

        GuiRenderState state = ((GuiGraphicsExtractorAccessor) graphics).getGuiRenderState();
        if (state != null) {
            renderer.prepare(preview, state, Minecraft.getInstance().getWindow().getGuiScale());
        }
    }

    private void drawPaletteUI(GuiGraphicsExtractor graphics, int x, int y) {
        Map<Block, List<Block>> palettes = resolvedPalettes();

        int i = 0;
        for (Block source : palettes.keySet()) {
            int col = i / SLOT_COLUMNS;
            int row = i % SLOT_COLUMNS;

            int xPos = x + PALETTE_X + ((col - paletteScrollOffset) * SLOT_SPACING);
            int yPos = y + PALETTE_Y + (row * SLOT_SPACING);

            if (xPos >= x + PALETTE_X && xPos < x + RESULTS_X) {
                PlacerUi.box(graphics, xPos, yPos, 16, 16,
                        source.equals(selectedSource) ? PlacerUi.SELECTED_BORDER : PlacerUi.BOX_BORDER);
                graphics.fakeItem(new ItemStack(source), xPos, yPos);
            }
            i++;
        }

        if (selectedSource != null) {
            List<Block> list = filteredReplacements();
            int visibleCols = visibleResultColumns();

            int j = 0;
            for (Block target : list) {
                int col = j % visibleCols;
                int row = j / visibleCols;

                int rx = x + RESULTS_X + (col * SLOT_SPACING);
                int ry = y + RESULTS_Y + ((row - resultsScrollOffset) * SLOT_SPACING);

                if (ry >= y + RESULTS_Y && ry < y + RESULTS_Y + SCROLL_AREA_HEIGHT) {
                    PlacerUi.box(graphics, rx, ry, 16, 16, PlacerUi.BOX_BORDER);
                    graphics.fakeItem(new ItemStack(target), rx, ry);
                }
                j++;
            }
        }
    }

    private void drawScrollbars(GuiGraphicsExtractor graphics, int x, int y) {
        int paletteMax = maxPaletteScroll();
        if (paletteMax > 0) {
            int trackX = x + PALETTE_X;
            int trackY = y + PALETTE_Y + SCROLL_AREA_HEIGHT + 2;
            int trackW = RESULTS_X - PALETTE_X - 1;
            int trackH = SCROLLBAR_WIDTH;

            graphics.fill(trackX, trackY, trackX + trackW, trackY + trackH, SCROLLBAR_TRACK_COLOR);

            int thumbW = Math.max(4, trackW / (paletteMax + 1));
            int thumbX = trackX + (int) ((trackW - thumbW) * ((float) paletteScrollOffset / paletteMax));

            graphics.fill(thumbX, trackY, thumbX + thumbW, trackY + trackH, SCROLLBAR_THUMB_COLOR);
        }

        int resultsMax = maxResultsScroll();
        if (resultsMax > 0) {
            int trackX = x + imageWidth - 8;
            int trackY = y + RESULTS_Y;
            int trackW = SCROLLBAR_WIDTH;
            int trackH = SCROLL_AREA_HEIGHT;

            graphics.fill(trackX, trackY, trackX + trackW, trackY + trackH, SCROLLBAR_TRACK_COLOR);

            int thumbH = Math.max(4, trackH / (resultsMax + 1));
            int thumbY = trackY + (int) ((trackH - thumbH) * ((float) resultsScrollOffset / resultsMax));

            graphics.fill(trackX, thumbY, trackX + trackW, thumbY + thumbH, SCROLLBAR_THUMB_COLOR);
        }
    }

    @Override
    public void onClose() {
        if (renderer != null) renderer.close();
        Minecraft.getInstance().setScreen(parent);
    }

    private void openSavePopup() {

        var player = Minecraft.getInstance().player;
        if (player == null || definition == null) return;

        if (TemplateData.getActivePalette(player.getUUID(), templateId).isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.rooms.palette.nothing_to_save").withStyle(net.minecraft.ChatFormatting.RED));
            return;
        }

        String baseName = Component.translatable(definition.translatableName()).getString();
        popupText = SavedTemplates.defaultName(templateId, baseName);
        nameBox.setValue(popupText);
        nameBox.visible = true;
        popupOpen = true;
        setFocused(nameBox);
    }

    private void closePopup() {
        popupOpen = false;
        nameBox.visible = false;
        setFocused(null);
    }

    private void confirmSave() {

        var player = Minecraft.getInstance().player;
        if (player == null || definition == null) return;

        Map<Block, Block> active = new java.util.HashMap<>(TemplateData.getActivePalette(player.getUUID(), templateId));
        String name = popupText.trim();
        if (name.isEmpty()) {
            name = SavedTemplates.defaultName(templateId, Component.translatable(definition.translatableName()).getString());
        }

        SavedTemplates.Entry saved = SavedTemplates.add(templateId, name, active);
        player.sendOverlayMessage(Component.translatable("message.rooms.palette.saved", saved.name).withStyle(net.minecraft.ChatFormatting.GREEN));
        closePopup();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (popupOpen) {
            if (event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER) {
                confirmSave();
                return true;
            }
            if (event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
                closePopup();
                return true;
            }
            nameBox.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
        if (popupOpen) {
            return nameBox.charTyped(event);
        }
        return super.charTyped(event);
    }

    private void applyTemplate() {
        ItemStack stack = Minecraft.getInstance().player.getMainHandItem();
        stack.set(RoomsDataComponents.TEMPLATE_ID, templateId);
        ClientPacketDistributor.sendToServer(new SyncPlacerStack(stack));
        onClose();
    }
}