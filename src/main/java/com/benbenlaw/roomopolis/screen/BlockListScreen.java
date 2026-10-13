package com.benbenlaw.roomopolis.screen;

import com.benbenlaw.roomopolis.event.client.ClientNetworkCounts;
import com.benbenlaw.roomopolis.item.PlacerItem;
import com.benbenlaw.roomopolis.loader.TemplateData;
import com.benbenlaw.roomopolis.loader.TemplateDefinition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BlockListScreen extends Screen {

    private static final int PANEL_WIDTH = 230;
    private static final int PANEL_HEIGHT = 176;
    private static final int MARGIN = 10;
    private static final int ROW_HEIGHT = 18;
    private static final int ROWS_PER_PAGE = 6;
    private static final int BUTTON_HEIGHT = 20;

    private final Identifier templateId;
    private final Screen parent;

    private int panelX, panelY;
    private int currentPage = 0;
    private int requestTimer = 0;

    private final List<PlacerUi.FlatButton> buttons = new ArrayList<>();
    private PlacerUi.FlatButton prevButton;
    private PlacerUi.FlatButton nextButton;

    public BlockListScreen(Identifier templateId, Screen parent) {
        super(Component.literal("Template Config"));
        this.templateId = templateId;
        this.parent = parent;
    }

    @Override
    protected void init() {

        panelX = (width - PANEL_WIDTH) / 2;
        panelY = (height - PANEL_HEIGHT) / 2;

        buttons.clear();

        int buttonY = panelY + PANEL_HEIGHT - MARGIN - BUTTON_HEIGHT;

        buttons.add(new PlacerUi.FlatButton(Component.literal("<"), PlacerUi.Style.GREY, this::onClose)
                .bounds(panelX + MARGIN, buttonY, 24, BUTTON_HEIGHT));

        prevButton = new PlacerUi.FlatButton(Component.translatable("tooltip.rooms.placer.prev"), PlacerUi.Style.GREY,
                () -> currentPage = Math.max(0, currentPage - 1))
                .bounds(panelX + PANEL_WIDTH - MARGIN - 124, buttonY, 60, BUTTON_HEIGHT);
        nextButton = new PlacerUi.FlatButton(Component.translatable("tooltip.rooms.placer.next"), PlacerUi.Style.GREY,
                () -> currentPage = Math.min(maxPage(), currentPage + 1))
                .bounds(panelX + PANEL_WIDTH - MARGIN - 60, buttonY, 60, BUTTON_HEIGHT);

        buttons.add(prevButton);
        buttons.add(nextButton);

        ClientNetworkCounts.request(templateId);
    }

    @Override
    public void tick() {
        super.tick();
        if (++requestTimer >= 20) {
            requestTimer = 0;
            ClientNetworkCounts.request(templateId);
        }
    }

    private List<Map.Entry<Block, Integer>> requiredBlocks() {

        TemplateDefinition definition = TemplateData.getTemplateDefinition(templateId);
        Player player = Minecraft.getInstance().player;

        if (definition == null || player == null || !definition.restrictions().blocksRequired()) return List.of();
        if (!(player.getMainHandItem().getItem() instanceof PlacerItem placerItem)) return List.of();

        return new ArrayList<>(placerItem.getRequiredBlocks(player, player.level(), definition, templateId).entrySet());
    }

    private int maxPage() {
        return Math.max(0, (requiredBlocks().size() - 1) / ROWS_PER_PAGE);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        PlacerUi.panel(graphics, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        Font font = Minecraft.getInstance().font;
        Player player = Minecraft.getInstance().player;
        TemplateDefinition definition = TemplateData.getTemplateDefinition(templateId);

        if (definition == null || player == null) return;

        graphics.text(font, Component.translatable("tooltip.rooms.blocklist"), panelX + MARGIN, panelY + 8, PlacerUi.TITLE_COLOR, true);

        if (!definition.restrictions().blocksRequired()) {
            graphics.text(font, Component.translatable("tooltip.rooms.blocklist_not_required"),
                    panelX + MARGIN, panelY + MARGIN + 22, PlacerUi.MUTED_COLOR, false);
            prevButton.active = false;
            nextButton.active = false;
            PlacerUi.renderAll(buttons, graphics, mouseX, mouseY);
            return;
        }

        if (!ClientNetworkCounts.network().isEmpty()) {
            Component status = Component.translatable(ClientNetworkCounts.isOnline() ? "hud.rooms.network.linked" : "hud.rooms.network.offline",
                    ClientNetworkCounts.network());
            int statusColor = ClientNetworkCounts.isOnline() ? PlacerUi.BUY_COLOR_TEXT : PlacerUi.DANGER_TEXT;
            graphics.text(font, status, panelX + PANEL_WIDTH - MARGIN - font.width(status), panelY + 8, statusColor, true);
        }

        Map<Block, Integer> playerBlocks = new HashMap<>();
        for (ItemStack itemStack : player.getInventory().getNonEquipmentItems()) {
            if (itemStack.getItem() instanceof BlockItem blockItem) {
                playerBlocks.merge(blockItem.getBlock(), itemStack.getCount(), Integer::sum);
            }
        }

        List<Map.Entry<Block, Integer>> required = requiredBlocks();
        currentPage = Mth.clamp(currentPage, 0, maxPage());

        int start = currentPage * ROWS_PER_PAGE;
        int end = Math.min(start + ROWS_PER_PAGE, required.size());

        int rowX = panelX + MARGIN;
        int rowWidth = PANEL_WIDTH - MARGIN * 2;
        int y = panelY + MARGIN + 18;

        for (int i = start; i < end; i++) {

            Map.Entry<Block, Integer> entry = required.get(i);
            int needed = entry.getValue();
            long has = playerBlocks.getOrDefault(entry.getKey(), 0) + ClientNetworkCounts.get(entry.getKey());
            boolean ok = has >= needed;

            PlacerUi.box(graphics, rowX, y, rowWidth, ROW_HEIGHT - 2, ok ? PlacerUi.BOX_BORDER : PlacerUi.DISABLED_BORDER);
            graphics.fakeItem(new ItemStack(entry.getKey()), rowX + 1, y);

            Component count = Component.literal(has + " / " + needed);
            int countWidth = font.width(count);
            graphics.text(font, PlacerUi.fit(font, entry.getKey().getName(), rowWidth - 24 - countWidth - 6),
                    rowX + 20, y + 4, 0xFFFFFFFF, false);
            graphics.text(font, count, rowX + rowWidth - countWidth - 4, y + 4,
                    ok ? PlacerUi.BUY_COLOR_TEXT : PlacerUi.DANGER_TEXT, false);

            y += ROW_HEIGHT;
        }

        prevButton.active = currentPage > 0;
        nextButton.active = currentPage < maxPage();
        PlacerUi.renderAll(buttons, graphics, mouseX, mouseY);

        graphics.centeredText(font, Component.literal((currentPage + 1) + "/" + (maxPage() + 1)),
                panelX + MARGIN + 24 + (PANEL_WIDTH - MARGIN * 2 - 24 - 124) / 2 + 12,
                panelY + PANEL_HEIGHT - MARGIN - BUTTON_HEIGHT + 6, PlacerUi.MUTED_COLOR);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (PlacerUi.clickAny(buttons, event.x(), event.y())) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            currentPage = Mth.clamp(currentPage + (scrollY > 0 ? -1 : 1), 0, maxPage());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
