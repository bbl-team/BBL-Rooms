package com.benbenlaw.roomopolis.screen;

import com.benbenlaw.roomopolis.compoment.RoomsDataComponents;
import com.benbenlaw.roomopolis.event.client.ClientCustomTemplates;
import com.benbenlaw.roomopolis.event.client.ClientGlobalTemplates;
import com.benbenlaw.roomopolis.event.client.PlacerSelectionState;
import com.benbenlaw.roomopolis.loader.CustomTemplate;
import com.benbenlaw.roomopolis.event.client.TemplateSyncRequester;
import com.benbenlaw.roomopolis.loader.GlobalTemplate;
import com.benbenlaw.roomopolis.item.FakeStructureTemplateManager;
import com.benbenlaw.roomopolis.loader.SavedTemplates;
import com.benbenlaw.roomopolis.loader.TemplateData;
import com.benbenlaw.roomopolis.loader.TemplateDefinition;
import com.benbenlaw.roomopolis.mixin.GuiGraphicsExtractorAccessor;
import com.benbenlaw.roomopolis.network.packet.DeleteCustomTemplatePacket;
import com.benbenlaw.roomopolis.network.packet.DeleteGlobalTemplatePacket;
import com.benbenlaw.roomopolis.network.packet.SyncPlacerStack;
import com.benbenlaw.roomopolis.renderer.GuiRenderer;
import com.benbenlaw.roomopolis.renderer.GuiStructureRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PlacerScreen extends Screen {

    private static final int CARD_SIZE = 56;
    private static final int CARD_GAP = 6;
    private static final int NAME_HEIGHT = 11;
    private static final int BUTTON_HEIGHT = 14;
    private static final int CARD_WIDTH = CARD_SIZE;
    private static final int CARD_HEIGHT = CARD_SIZE + 2 + NAME_HEIGHT + 2 + BUTTON_HEIGHT;
    private static final int ROW_PITCH = CARD_HEIGHT + 4;
    private static final int COL_PITCH = CARD_WIDTH + CARD_GAP;
    private static final int DELETE_WIDTH = 16;

    private static final int PANEL_MARGIN = 10;
    private static final int TITLE_HEIGHT = 20;
    private static final int TAB_HEIGHT = 20;
    private static final int BOTTOM_HEIGHT = 20;
    private static final int SPACING = 6;
    private static final int SCREEN_PADDING = 20;
    private static final int CHROME_HEIGHT = PANEL_MARGIN * 2 + TITLE_HEIGHT + TAB_HEIGHT + BOTTOM_HEIGHT + SPACING * 2;
    private static final int PAGER_BUTTON_WIDTH = 24;
    private static final int COUNT_WIDTH = 52;
    private static final int BOTTOM_GAP = 4;

    private static final int LARGE_BLOCK_COUNT = 2000;
    private static final float STATIC_ANGLE = 405.0f;

    private static final int MIN_COLUMNS = 3;
    private static final int MAX_COLUMNS = 6;
    private static final int MAX_ROWS = 3;

    private enum Tab {
        BUILT_IN("tooltip.rooms.tab.built_in", PlacerUi.GREEN),
        MY_TEMPLATES("tooltip.rooms.tab.my", PlacerUi.BLUE),
        GLOBAL("tooltip.rooms.tab.global", 0xFFB8860B);

        final String key;
        final int accent;

        Tab(String key, int accent) {
            this.key = key;
            this.accent = accent;
        }
    }

    private record Entry(Identifier key, TemplateDefinition definition, Component name, SavedTemplates.Entry saved, GlobalTemplate global, CustomTemplate custom) {

        boolean isVariant() {
            return saved != null || global != null;
        }

        Identifier definitionId() {
            return saved != null ? saved.definitionId() : global != null ? global.definition() : key;
        }

        Map<Block, Block> palette() {
            return saved != null ? saved.blocks() : global != null ? global.palette() : Map.of();
        }

        PaletteVariant variant() {
            return isVariant() ? new PaletteVariant(name, key, palette(), saved) : null;
        }

        boolean deletable() {
            if (saved != null) return true;
            var player = Minecraft.getInstance().player;
            if (custom != null) return true;
            return global != null && player != null && global.authorUuid().equals(player.getUUID().toString());
        }
    }

    private record Card(Entry entry, int x, int y) {}

    private static final int POPUP_WIDTH = 190;
    private static final int POPUP_HEIGHT = 72;

    private static Tab activeTab = Tab.BUILT_IN;

    private Entry pendingDelete = null;
    private final List<PlacerUi.FlatButton> popupButtons = new ArrayList<>();

    private int columns;
    private int rows;
    private int panelX, panelY, panelWidth, panelHeight;
    private int tabsY, gridX, gridY, bottomY;

    private int page = 0;
    private String searchQuery = "";

    private final Map<Identifier, GuiRenderer> renderers = new HashMap<>();
    private final Map<Identifier, GuiStructureRenderState> staticStates = new HashMap<>();
    private final List<PlacerUi.FlatButton> buttons = new ArrayList<>();
    private PlacerUi.FlatButton prevButton;
    private PlacerUi.FlatButton nextButton;
    private PlacerUi.FlatButton createButton;

    public PlacerScreen(Component title) {
        super(title);
    }

    @Override
    protected void init() {
        super.init();

        TemplateSyncRequester.requestIfMissing();
        SavedTemplates.registerAllPreviews();
        ClientGlobalTemplates.registerPreviews();
        buttons.clear();

        int availableWidth = width - SCREEN_PADDING * 2 - PANEL_MARGIN * 2;
        int availableHeight = height - SCREEN_PADDING * 2 - CHROME_HEIGHT;

        columns = Mth.clamp((availableWidth + CARD_GAP) / COL_PITCH, MIN_COLUMNS, MAX_COLUMNS);
        rows = Mth.clamp((availableHeight + 4) / ROW_PITCH, 1, MAX_ROWS);

        panelWidth = columns * COL_PITCH - CARD_GAP + PANEL_MARGIN * 2;
        panelHeight = rows * ROW_PITCH - 4 + CHROME_HEIGHT;
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;

        tabsY = panelY + PANEL_MARGIN + TITLE_HEIGHT;
        gridX = panelX + PANEL_MARGIN;
        gridY = tabsY + TAB_HEIGHT + SPACING;
        bottomY = gridY + rows * ROW_PITCH - 4 + SPACING;

        int inner = panelWidth - PANEL_MARGIN * 2;
        int searchWidth = inner - PAGER_BUTTON_WIDTH * 2 - COUNT_WIDTH - BOTTOM_GAP * 3;

        prevButton = new PlacerUi.FlatButton(Component.literal("<"), PlacerUi.Style.GREY, () -> page = Math.max(0, page - 1))
                .bounds(gridX, bottomY, PAGER_BUTTON_WIDTH, BOTTOM_HEIGHT);
        buttons.add(prevButton);

        EditBox searchBox = new EditBox(Minecraft.getInstance().font, gridX + PAGER_BUTTON_WIDTH + BOTTOM_GAP, bottomY,
                searchWidth, BOTTOM_HEIGHT, Component.literal("Search"));
        searchBox.setTooltip(Tooltip.create(Component.translatable("tooltip.rooms.placer.search_bar")));
        searchBox.setValue(searchQuery);
        searchBox.setResponder(text -> {
            searchQuery = text.toLowerCase();
            page = 0;
        });
        addRenderableWidget(searchBox);

        nextButton = new PlacerUi.FlatButton(Component.literal(">"), PlacerUi.Style.GREY, () -> page = Math.min(maxPage(), page + 1))
                .bounds(gridX + inner - PAGER_BUTTON_WIDTH, bottomY, PAGER_BUTTON_WIDTH, BOTTOM_HEIGHT);
        buttons.add(nextButton);

        createButton = new PlacerUi.FlatButton(Component.translatable("tooltip.rooms.create.button"), PlacerUi.Style.GREEN, this::startCreate)
                .bounds(panelX + panelWidth - PANEL_MARGIN - 96, panelY + 6, 96, 18);

        int popupX = (width - POPUP_WIDTH) / 2;
        int popupY = (height - POPUP_HEIGHT) / 2;

        popupButtons.clear();
        popupButtons.add(new PlacerUi.FlatButton(Component.translatable("tooltip.rooms.cancel"), PlacerUi.Style.GREY, () -> pendingDelete = null)
                .bounds(popupX + 8, popupY + POPUP_HEIGHT - 28, 84, 20));
        popupButtons.add(new PlacerUi.FlatButton(Component.translatable("tooltip.rooms.placer.delete_confirm"), PlacerUi.Style.RED, this::confirmDelete)
                .bounds(popupX + POPUP_WIDTH - 92, popupY + POPUP_HEIGHT - 28, 84, 20));
    }

    private void confirmDelete() {
        if (pendingDelete == null) return;

        Entry entry = pendingDelete;
        pendingDelete = null;

        if (entry.saved() != null) {
            SavedTemplates.remove(entry.saved());
        } else if (entry.custom() != null) {
            ClientPacketDistributor.sendToServer(new DeleteCustomTemplatePacket(entry.custom().id()));
        } else if (entry.global() != null) {
            ClientPacketDistributor.sendToServer(new DeleteGlobalTemplatePacket(entry.global().id()));
        }

        staticStates.remove(entry.key());
        var renderer = renderers.remove(entry.key());
        if (renderer != null) renderer.close();
    }

    private void startCreate() {
        PlacerSelectionState.start();

        var player = Minecraft.getInstance().player;
        if (player != null) {
            player.sendOverlayMessage(Component.translatable("message.rooms.create.start").withStyle(net.minecraft.ChatFormatting.AQUA));
        }

        onClose();
    }

    private void setTab(Tab tab) {
        if (tab == activeTab) return;
        activeTab = tab;
        page = 0;
    }

    private int tabWidth() {
        return (panelWidth - PANEL_MARGIN * 2) / Tab.values().length;
    }

    private int pageSize() {
        return columns * rows;
    }

    private int maxPage() {
        return Math.max(0, (getEntries().size() - 1) / pageSize());
    }

    private List<Card> visibleCards() {

        List<Entry> all = getEntries();
        page = Math.min(page, Math.max(0, (all.size() - 1) / pageSize()));

        List<Card> cards = new ArrayList<>();
        int start = page * pageSize();

        for (int i = 0; i < pageSize() && start + i < all.size(); i++) {
            int col = i % columns;
            int row = i / columns;
            cards.add(new Card(all.get(start + i), gridX + col * COL_PITCH, gridY + row * ROW_PITCH));
        }
        return cards;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        PlacerUi.panel(graphics, panelX, panelY, panelWidth, panelHeight);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int realMouseX, int realMouseY, float delta) {

        boolean popup = pendingDelete != null;
        int mouseX = popup ? -1000 : realMouseX;
        int mouseY = popup ? -1000 : realMouseY;

        super.extractRenderState(graphics, mouseX, mouseY, delta);

        Font font = Minecraft.getInstance().font;

        graphics.text(font, Component.translatable("item.rooms.placer"), panelX + PANEL_MARGIN, panelY + 8, 0xFFFFFFFF, true);

        renderTabs(graphics, font);

        if (activeTab == Tab.MY_TEMPLATES) {
            createButton.render(graphics, mouseX, mouseY);
        }

        Identifier heldId = heldTemplateId();
        float rotationTime = (System.currentTimeMillis() % 36000) / 10.0f;
        int guiScale = Minecraft.getInstance().getWindow().getGuiScale();

        Card hoveredCard = null;
        boolean deleteHovered = false;

        for (Card card : visibleCards()) {

            Entry entry = card.entry();
            boolean selected = isSelected(entry, heldId);
            boolean previewHovered = PlacerUi.inside(mouseX, mouseY, card.x(), card.y(), CARD_SIZE, CARD_SIZE);
            boolean buttonHovered = PlacerUi.inside(mouseX, mouseY, card.x(), buttonY(card), selectWidth(entry), BUTTON_HEIGHT);

            if (previewHovered || buttonHovered) hoveredCard = card;

            int border = selected ? PlacerUi.SELECTED_BORDER : (previewHovered ? PlacerUi.BOX_HOVER_BORDER : PlacerUi.BOX_BORDER);
            PlacerUi.box(graphics, card.x(), card.y(), CARD_SIZE, CARD_SIZE, border);
            if (selected) {
                graphics.outline(card.x() + 1, card.y() + 1, CARD_SIZE - 2, CARD_SIZE - 2, PlacerUi.SELECTED_BORDER);
            }

            renderPreview(graphics, card, rotationTime, guiScale, previewHovered);

            graphics.centeredText(font, PlacerUi.fit(font, entry.name(), CARD_WIDTH), card.x() + CARD_WIDTH / 2, card.y() + CARD_SIZE + 4, 0xFFFFFFFF);

            int by = buttonY(card);
            int selectWidth = selectWidth(entry);
            boolean selectHovered = PlacerUi.inside(mouseX, mouseY, card.x(), by, selectWidth, BUTTON_HEIGHT);
            int fill = selectHovered ? PlacerUi.GREEN_HOVER : PlacerUi.GREEN;
            graphics.fill(card.x(), by, card.x() + selectWidth, by + BUTTON_HEIGHT, fill);
            graphics.outline(card.x(), by, selectWidth, BUTTON_HEIGHT, PlacerUi.GREEN_BORDER);
            graphics.centeredText(font, Component.translatable(selected ? "tooltip.rooms.placer.selected" : "tooltip.rooms.placer.select"),
                    card.x() + selectWidth / 2, by + 3, 0xFFFFFFFF);

            if (entry.deletable()) {
                int dx = deleteX(card);
                boolean hovered = PlacerUi.inside(mouseX, mouseY, dx, by, DELETE_WIDTH, BUTTON_HEIGHT);
                graphics.fill(dx, by, dx + DELETE_WIDTH, by + BUTTON_HEIGHT, hovered ? 0xFFB83838 : 0xFF8C2A2A);
                graphics.outline(dx, by, DELETE_WIDTH, BUTTON_HEIGHT, 0xFF4A1414);
                graphics.centeredText(font, Component.literal("x"), dx + DELETE_WIDTH / 2, by + 3, 0xFFFFFFFF);
                deleteHovered |= hovered;
            }
        }

        List<Entry> all = getEntries();
        if (all.isEmpty()) {
            graphics.centeredText(font, emptyMessage(), panelX + panelWidth / 2, gridY + 20, PlacerUi.MUTED_COLOR);
        }

        prevButton.active = page > 0;
        nextButton.active = page < maxPage();
        PlacerUi.renderAll(buttons, graphics, mouseX, mouseY);

        int countX = gridX + PAGER_BUTTON_WIDTH + BOTTOM_GAP + searchWidth() + BOTTOM_GAP;
        graphics.centeredText(font, Component.translatable("tooltip.rooms.placer.page", page + 1, maxPage() + 1, all.size()),
                countX + COUNT_WIDTH / 2, bottomY + 6, PlacerUi.MUTED_COLOR);

        if (deleteHovered) {
            graphics.setTooltipForNextFrame(font, Component.translatable("tooltip.rooms.placer.delete"), mouseX, mouseY);
        } else if (hoveredCard != null) {
            Component tip = hoveredCard.entry().global() != null
                    ? hoveredCard.entry().name().copy().append(Component.literal("  - " + hoveredCard.entry().global().authorName()).withStyle(net.minecraft.ChatFormatting.GRAY))
                    : hoveredCard.entry().name();
            graphics.setTooltipForNextFrame(font, tip, mouseX, mouseY);
        }

        if (popup) {
            renderDeletePopup(graphics, font, realMouseX, realMouseY);
        }
    }

    private void renderDeletePopup(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY) {

        int popupX = (width - POPUP_WIDTH) / 2;
        int popupY = (height - POPUP_HEIGHT) / 2;

        PlacerUi.dim(graphics, width, height);
        PlacerUi.panel(graphics, popupX, popupY, POPUP_WIDTH, POPUP_HEIGHT);

        graphics.text(font, Component.translatable("tooltip.rooms.placer.delete_title"), popupX + 8, popupY + 8, PlacerUi.DANGER_TEXT, true);
        graphics.text(font, PlacerUi.fit(font, Component.translatable("tooltip.rooms.placer.delete_question", pendingDelete.name().getString()), POPUP_WIDTH - 16),
                popupX + 8, popupY + 24, 0xFFFFFFFF, false);

        PlacerUi.renderAll(popupButtons, graphics, mouseX, mouseY);
    }

    private int searchWidth() {
        return panelWidth - PANEL_MARGIN * 2 - PAGER_BUTTON_WIDTH * 2 - COUNT_WIDTH - BOTTOM_GAP * 3;
    }

    private void renderTabs(GuiGraphicsExtractor graphics, Font font) {

        int tabWidth = tabWidth();
        int x = gridX;

        for (Tab tab : Tab.values()) {
            boolean active = tab == activeTab;

            graphics.fill(x, tabsY, x + tabWidth, tabsY + TAB_HEIGHT, active ? PlacerUi.BOX_BACKGROUND : 0xFF181818);
            graphics.outline(x, tabsY, tabWidth, TAB_HEIGHT, PlacerUi.PANEL_BORDER);
            if (active) {
                graphics.fill(x, tabsY + TAB_HEIGHT - 2, x + tabWidth, tabsY + TAB_HEIGHT, tab.accent);
            }
            graphics.centeredText(font, PlacerUi.fit(font, Component.translatable(tab.key), tabWidth - 4),
                    x + tabWidth / 2, tabsY + 6, active ? 0xFFFFFFFF : PlacerUi.MUTED_COLOR);

            x += tabWidth;
        }
    }

    private Component emptyMessage() {
        return switch (activeTab) {
            case BUILT_IN -> Component.translatable("tooltip.rooms.placer.no_results");
            case MY_TEMPLATES -> Component.translatable(searchQuery.isEmpty() ? "tooltip.rooms.placer.no_saved" : "tooltip.rooms.placer.no_results");
            case GLOBAL -> Component.translatable("tooltip.rooms.placer.no_global");
        };
    }

    private boolean isSelected(Entry entry, Identifier heldId) {

        if (!entry.isVariant()) return entry.key().equals(heldId);

        var player = Minecraft.getInstance().player;
        if (player == null || heldId == null || !entry.definitionId().equals(heldId)) return false;

        return TemplateData.getActivePalette(player.getUUID(), heldId).equals(entry.palette());
    }

    private void renderPreview(GuiGraphicsExtractor graphics, Card card, float rotationTime, int guiScale, boolean hovered) {

        Font font = Minecraft.getInstance().font;
        Entry entry = card.entry();
        TemplateDefinition data = entry.definition();
        Identifier structureId = data.templateId();
        StructureTemplate template = FakeStructureTemplateManager.INSTANCE.templates.get(structureId);

        int cx = card.x() + CARD_SIZE / 2;

        if (template == null) {
            graphics.centeredText(font, Component.translatable("tooltips.key.loading_size"), cx, card.y() + CARD_SIZE / 2 - 4, PlacerUi.MUTED_COLOR);
            return;
        }

        if (!data.restrictions().showInPlacer()) {
            graphics.centeredText(font, Component.translatable("tooltip.rooms.placer.hidden"), cx, card.y() + CARD_SIZE / 2 - 4, PlacerUi.MUTED_COLOR);
            return;
        }

        boolean large = template.palettes.getFirst().blocks().size() > LARGE_BLOCK_COUNT;

        GuiStructureRenderState state;
        if (hovered) {
            state = GuiStructureRenderState.simpleGuiRenderState(
                    template.getSize(), rotationTime,
                    card.x() + 2, card.y() + 2, card.x() + CARD_SIZE - 2, card.y() + CARD_SIZE - 2,
                    1.0f, structureId, entry.key(), data.placement().rotation(), 38.0f
            );
        } else {
            state = staticStates.get(entry.key());
            if (state == null || state.x0() != card.x() + 2 || state.y0() != card.y() + 2) {
                state = GuiStructureRenderState.simpleGuiRenderState(
                        template.getSize(), STATIC_ANGLE,
                        card.x() + 2, card.y() + 2, card.x() + CARD_SIZE - 2, card.y() + CARD_SIZE - 2,
                        1.0f, structureId, entry.key(), data.placement().rotation(), 38.0f
                );
                staticStates.put(entry.key(), state);
            }
        }

        GuiRenderState stateObject = ((GuiGraphicsExtractorAccessor) graphics).getGuiRenderState();
        GuiRenderer renderer = renderers.computeIfAbsent(
                entry.key(), key -> new GuiRenderer(Minecraft.getInstance().renderBuffers().bufferSource())
        );
        renderer.prepare(state, stateObject, guiScale);

        if (large) {
            graphics.text(font, Component.translatable("tooltip.rooms.placer.large"), card.x() + 4, card.y() + 4, PlacerUi.MUTED_COLOR, true);
        }
    }

    private static int buttonY(Card card) {
        return card.y() + CARD_SIZE + 2 + NAME_HEIGHT + 2;
    }

    private static int selectWidth(Entry entry) {
        return entry.deletable() ? CARD_WIDTH - DELETE_WIDTH - 2 : CARD_WIDTH;
    }

    private static int deleteX(Card card) {
        return card.x() + CARD_WIDTH - DELETE_WIDTH;
    }

    private static Identifier heldTemplateId() {
        if (Minecraft.getInstance().player == null) return null;
        return Minecraft.getInstance().player.getMainHandItem().get(RoomsDataComponents.TEMPLATE_ID);
    }

    @Override
    public void onClose() {
        if (pendingDelete != null) {
            pendingDelete = null;
            return;
        }

        super.onClose();
        for (GuiRenderer renderer : renderers.values()) {
            renderer.close();
        }
        renderers.clear();
        staticStates.clear();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {

        if (pendingDelete != null) {
            PlacerUi.clickAny(popupButtons, event.x(), event.y());
            return true;
        }

        if (super.mouseClicked(event, doubleClick)) return true;
        if (PlacerUi.clickAny(buttons, event.x(), event.y())) return true;
        if (activeTab == Tab.MY_TEMPLATES && createButton.click(event.x(), event.y())) return true;

        if (event.y() >= tabsY && event.y() < tabsY + TAB_HEIGHT && event.x() >= gridX) {
            int index = (int) ((event.x() - gridX) / tabWidth());
            if (index >= 0 && index < Tab.values().length) {
                setTab(Tab.values()[index]);
                return true;
            }
        }

        for (Card card : visibleCards()) {

            Entry entry = card.entry();

            if (entry.deletable() && PlacerUi.inside(event.x(), event.y(), deleteX(card), buttonY(card), DELETE_WIDTH, BUTTON_HEIGHT)) {
                pendingDelete = entry;
                return true;
            }

            if (PlacerUi.inside(event.x(), event.y(), card.x(), card.y(), CARD_SIZE, CARD_SIZE)) {
                Minecraft.getInstance().setScreen(new TemplateScreen(entry.definitionId(), this, entry.variant()));
                return true;
            }

            if (PlacerUi.inside(event.x(), event.y(), card.x(), buttonY(card), selectWidth(entry), BUTTON_HEIGHT)) {
                if (entry.isVariant()) {
                    entry.variant().apply(entry.definitionId());
                    selectTemplate(entry.definitionId());
                } else {
                    selectTemplate(entry.key());
                }
                return true;
            }
        }

        return false;
    }

    private void selectTemplate(Identifier definitionId) {

        var player = Minecraft.getInstance().player;
        if (player == null) return;

        ItemStack stack = player.getMainHandItem();
        stack.set(RoomsDataComponents.TEMPLATE_ID, definitionId);
        ClientPacketDistributor.sendToServer(new SyncPlacerStack(stack));
        onClose();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            page = Mth.clamp(page + (scrollY > 0 ? -1 : 1), 0, maxPage());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private List<Entry> getEntries() {

        List<Entry> entries = new ArrayList<>();

        switch (activeTab) {
            case BUILT_IN -> TemplateData.getAllTemplates().entrySet().stream()
                    .filter(e -> !CustomTemplate.isCustomId(e.getKey()))
                    .sorted(Comparator.comparingInt(e -> e.getValue().restrictions().placerPosition()))
                    .forEach(e -> entries.add(new Entry(e.getKey(), e.getValue(), Component.translatable(e.getValue().translatableName()), null, null, null)));

            case MY_TEMPLATES -> {
                for (CustomTemplate custom : ClientCustomTemplates.mine()) {
                    TemplateDefinition definition = TemplateData.getTemplateDefinition(custom.structureId());
                    if (definition != null) {
                        entries.add(new Entry(custom.structureId(), definition, Component.literal(custom.name()), null, null, custom));
                    }
                }

                for (SavedTemplates.Entry saved : SavedTemplates.all()) {
                    TemplateDefinition definition = TemplateData.getTemplateDefinition(saved.definitionId());
                    if (definition != null) {
                        entries.add(new Entry(saved.previewKey(), definition, Component.literal(saved.name), saved, null, null));
                    }
                }
            }

            case GLOBAL -> {
                for (GlobalTemplate global : ClientGlobalTemplates.all()) {
                    TemplateDefinition definition = TemplateData.getTemplateDefinition(global.definition());
                    if (definition != null) {
                        entries.add(new Entry(global.previewKey(), definition, Component.literal(global.name()), null, global, null));
                    }
                }
            }
        }

        if (searchQuery.isEmpty()) return entries;
        return entries.stream().filter(e -> e.name().getString().toLowerCase().contains(searchQuery)).toList();
    }
}
