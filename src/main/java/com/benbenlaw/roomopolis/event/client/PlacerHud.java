package com.benbenlaw.roomopolis.event.client;

import com.benbenlaw.roomopolis.compoment.RoomsDataComponents;
import com.benbenlaw.roomopolis.item.PlacerItem;
import com.benbenlaw.roomopolis.loader.TemplateData;
import com.benbenlaw.roomopolis.loader.TemplateDefinition;
import com.benbenlaw.roomopolis.screen.PlacerUi;
import com.benbenlaw.roomopolis.supply.NetworkSupplies;
import com.benbenlaw.roomopolis.screen.TemplateRestrictionLines;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.List;

public class PlacerHud {

    private static final int PADDING = 6;
    private static final int LINE_HEIGHT = 11;
    private static final int MARGIN = 8;
    private static final float SCALE = 0.5f;

    private record Line(Component text, int color) {}

    private record BlockRow(Block block, int needed, long have) {
        long missing() {
            return Math.max(0, needed - have);
        }
    }

    private static final int ROW_HEIGHT = 18;
    private static final int MAX_ROWS = 14;
    private static final long REFRESH_MS = 500;

    private static Identifier cachedId = null;
    private static List<Map.Entry<Block, Integer>> cachedRequired = List.of();
    private static List<BlockRow> rows = List.of();
    private static long lastRefresh = 0;
    private static long lastRequest = 0;

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.screen != null) return;

        ItemStack held = mc.player.getMainHandItem();
        if (!(held.getItem() instanceof PlacerItem)) return;

        if (PlacerSelectionState.isActive()) {
            drawPanel(graphics, mc, selectionLines(mc));
            return;
        }

        Identifier id = held.get(RoomsDataComponents.TEMPLATE_ID);
        if (id == null) return;

        TemplateDefinition definition = TemplateData.getTemplateDefinition(id);
        if (definition == null) return;

        List<Line> lines = new ArrayList<>();
        lines.add(new Line(Component.translatable(definition.translatableName()), PlacerUi.TITLE_COLOR));

        var network = NetworkSupplies.linked(held);
        if (network != null) {
            lines.add(new Line(Component.translatable("hud.rooms.network.linked", network.displayName()), PlacerUi.BUY_COLOR_TEXT));
        }

        if (PlacerAnchorState.isAnchored()) {

            BlockPos nudge = PlacerAnchorState.nudge();
            int degrees = PlacerAnchorState.rotationSteps() * 90;

            lines.add(new Line(Component.translatable("hud.rooms.placer.anchored"), PlacerUi.ACCENT_COLOR));
            lines.add(new Line(Component.translatable("hud.rooms.placer.offset", nudge.getX(), nudge.getY(), nudge.getZ()), 0xFFFFFFFF));
            lines.add(new Line(Component.translatable("hud.rooms.placer.rotation", degrees), 0xFFFFFFFF));
            lines.add(new Line(Component.empty(), 0));
            lines.add(new Line(hint(PlacerKeys.NUDGE_FORWARD, PlacerKeys.NUDGE_BACK, PlacerKeys.NUDGE_LEFT, PlacerKeys.NUDGE_RIGHT, "hud.rooms.placer.hint_nudge"), PlacerUi.MUTED_COLOR));
            lines.add(new Line(hint(PlacerKeys.NUDGE_UP, PlacerKeys.NUDGE_DOWN, "hud.rooms.placer.hint_vertical"), PlacerUi.MUTED_COLOR));
            lines.add(new Line(hint(PlacerKeys.ROTATE_COUNTER_CLOCKWISE, PlacerKeys.ROTATE_CLOCKWISE, "hud.rooms.placer.hint_rotate"), PlacerUi.MUTED_COLOR));
            lines.add(new Line(hint(PlacerKeys.RESET, "hud.rooms.placer.hint_reset"), PlacerUi.MUTED_COLOR));
            lines.add(new Line(Component.translatable("hud.rooms.placer.hint_place"), PlacerUi.BUY_COLOR_TEXT));
            lines.add(new Line(Component.translatable("hud.rooms.placer.hint_cancel"), PlacerUi.DANGER_TEXT));

        } else {
            lines.add(new Line(Component.translatable("hud.rooms.placer.hint_anchor"), PlacerUi.MUTED_COLOR));
            lines.add(new Line(Component.translatable("hud.rooms.placer.hint_open"), PlacerUi.MUTED_COLOR));
        }

        BlockPos targetPos = null;
        Direction targetFace = null;
        if (PlacerAnchorState.isAnchored()) {
            targetPos = PlacerAnchorState.clickedPos();
            targetFace = PlacerAnchorState.face();
        } else if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            targetPos = hit.getBlockPos();
            targetFace = hit.getDirection();
        }
        BlockState targetState = targetPos != null ? mc.level.getBlockState(targetPos) : null;

        lines.add(new Line(Component.empty(), 0));
        lines.add(new Line(Component.translatable("hud.rooms.placer.restrictions"), PlacerUi.TITLE_COLOR));

        boolean anyViolated = false;
        for (TemplateRestrictionLines.Line restriction : TemplateRestrictionLines.build(definition, targetPos, targetFace, targetState)) {
            anyViolated |= restriction.violated();
            lines.add(new Line(Component.literal(restriction.violated() ? "x " : "- ").append(restriction.text()),
                    restriction.violated() ? PlacerUi.DANGER_TEXT : 0xFFDDDDDD));
        }

        if (anyViolated) {
            lines.add(new Line(Component.translatable("hud.rooms.placer.cannot_place_here"), PlacerUi.DANGER_TEXT));
        }

        drawPanel(graphics, mc, lines);
        renderBlockList(graphics, mc, held, id, definition);
    }

    private static void refreshRows(Minecraft mc, ItemStack held, Identifier id, TemplateDefinition definition) {

        long now = System.currentTimeMillis();
        boolean idChanged = !id.equals(cachedId);

        if (!idChanged && now - lastRefresh < REFRESH_MS) return;
        lastRefresh = now;

        cachedId = id;
        cachedRequired = new ArrayList<>(((PlacerItem) held.getItem())
                .getRequiredBlocks(mc.player, mc.level, definition, id).entrySet());

        if (NetworkSupplies.linked(held) != null && (idChanged || now - lastRequest > 1000)) {
            lastRequest = now;
            ClientNetworkCounts.request(id);
        }

        Map<Block, Integer> inventory = new HashMap<>();
        for (ItemStack stack : mc.player.getInventory().getNonEquipmentItems()) {
            if (stack.getItem() instanceof BlockItem blockItem) {
                inventory.merge(blockItem.getBlock(), stack.getCount(), Integer::sum);
            }
        }

        List<BlockRow> updated = new ArrayList<>();
        for (Map.Entry<Block, Integer> entry : cachedRequired) {
            long have = inventory.getOrDefault(entry.getKey(), 0) + ClientNetworkCounts.get(entry.getKey());
            updated.add(new BlockRow(entry.getKey(), entry.getValue(), have));
        }

        updated.sort(Comparator.comparingLong((BlockRow row) -> -row.missing()).thenComparing(row -> row.block().getName().getString()));
        rows = updated;
    }

    private static void renderBlockList(GuiGraphicsExtractor graphics, Minecraft mc, ItemStack held, Identifier id, TemplateDefinition definition) {

        if (mc.player.isCreative() || !definition.restrictions().blocksRequired()) return;

        refreshRows(mc, held, id, definition);
        if (rows.isEmpty()) return;

        Font font = mc.font;
        int missingTotal = (int) rows.stream().filter(r -> r.missing() > 0).count();

        List<BlockRow> shown = rows.size() > MAX_ROWS ? rows.subList(0, MAX_ROWS) : rows;
        int hidden = rows.size() - shown.size();

        Component title = Component.translatable("hud.rooms.blocks.title");
        Component summary = missingTotal == 0
                ? Component.translatable("hud.rooms.blocks.all_present")
                : Component.translatable("hud.rooms.blocks.missing", missingTotal);

        int nameWidth = 0;
        int countWidth = 0;
        for (BlockRow row : shown) {
            nameWidth = Math.max(nameWidth, font.width(row.block().getName()));
            countWidth = Math.max(countWidth, font.width(row.have() + "/" + row.needed()));
        }

        int width = Math.max(Math.max(font.width(title), font.width(summary)), 20 + nameWidth + 8 + countWidth) + PADDING * 2;
        int height = PADDING * 2 + 24 + shown.size() * ROW_HEIGHT + (hidden > 0 ? LINE_HEIGHT : 0);

        int x = MARGIN;
        int y = (mc.getWindow().getGuiScaledHeight() - Math.round(height * SCALE)) / 2;

        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(SCALE, SCALE);

        graphics.fill(0, 0, width, height, PlacerUi.PANEL_BACKGROUND);
        graphics.outline(0, 0, width, height, PlacerUi.PANEL_BORDER);

        graphics.text(font, title, PADDING, PADDING, PlacerUi.TITLE_COLOR, true);
        graphics.text(font, summary, PADDING, PADDING + 11, missingTotal == 0 ? PlacerUi.BUY_COLOR_TEXT : PlacerUi.DANGER_TEXT, true);

        int rowY = PADDING + 24;
        for (BlockRow row : shown) {
            boolean ok = row.missing() == 0;

            graphics.fakeItem(new ItemStack(row.block()), PADDING, rowY);
            graphics.text(font, row.block().getName(), PADDING + 20, rowY + 5, ok ? 0xFFFFFFFF : PlacerUi.DANGER_TEXT, true);

            String count = row.have() + "/" + row.needed();
            graphics.text(font, count, width - PADDING - font.width(count), rowY + 5, ok ? PlacerUi.BUY_COLOR_TEXT : PlacerUi.DANGER_TEXT, true);

            rowY += ROW_HEIGHT;
        }

        if (hidden > 0) {
            graphics.text(font, Component.translatable("hud.rooms.blocks.more", hidden), PADDING, rowY + 2, PlacerUi.MUTED_COLOR, true);
        }

        graphics.pose().popMatrix();
    }

    private static List<Line> selectionLines(Minecraft mc) {

        List<Line> lines = new ArrayList<>();
        BlockPos first = PlacerSelectionState.first();

        lines.add(new Line(Component.translatable("hud.rooms.create.title"), PlacerUi.TITLE_COLOR));
        lines.add(new Line(Component.translatable(first == null ? "hud.rooms.create.pick_first" : "hud.rooms.create.pick_second"), PlacerUi.ACCENT_COLOR));

        if (first != null) {
            lines.add(new Line(Component.translatable("hud.rooms.create.corner", 1, first.getX(), first.getY(), first.getZ()), 0xFFFFFFFF));

            BlockPos other = com.benbenlaw.roomopolis.event.client.SelectionBoxRenderer.lookedAtBlock();
            if (other != null) {
                var size = PlacerSelectionState.size(first, other);
                lines.add(new Line(Component.translatable("hud.rooms.create.size", size.getX(), size.getY(), size.getZ()), 0xFFFFFFFF));
            }
        }

        lines.add(new Line(Component.empty(), 0));
        lines.add(new Line(Component.translatable("hud.rooms.create.hint_pick"), PlacerUi.BUY_COLOR_TEXT));
        lines.add(new Line(Component.translatable("hud.rooms.placer.hint_cancel"), PlacerUi.DANGER_TEXT));
        return lines;
    }

    private static void drawPanel(GuiGraphicsExtractor graphics, Minecraft mc, List<Line> lines) {

        Font font = mc.font;
        int width = 0;
        for (Line line : lines) {
            width = Math.max(width, font.width(line.text()));
        }
        width += PADDING * 2;
        int height = lines.size() * LINE_HEIGHT + PADDING * 2 - 2;

        int x = mc.getWindow().getGuiScaledWidth() - Math.round(width * SCALE) - MARGIN;
        int y = (mc.getWindow().getGuiScaledHeight() - Math.round(height * SCALE)) / 2;

        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(SCALE, SCALE);

        graphics.fill(0, 0, width, height, PlacerUi.PANEL_BACKGROUND);
        graphics.outline(0, 0, width, height, PlacerUi.PANEL_BORDER);

        int textY = PADDING;
        for (Line line : lines) {
            graphics.text(font, line.text(), PADDING, textY, line.color(), true);
            textY += LINE_HEIGHT;
        }

        graphics.pose().popMatrix();
    }

    private static Component hint(KeyMapping first, String key) {
        return Component.translatable(key, first.getTranslatedKeyMessage());
    }

    private static Component hint(KeyMapping first, KeyMapping second, String key) {
        return Component.translatable(key, first.getTranslatedKeyMessage(), second.getTranslatedKeyMessage());
    }

    private static Component hint(KeyMapping first, KeyMapping second, KeyMapping third, KeyMapping fourth, String key) {
        return Component.translatable(key, first.getTranslatedKeyMessage(), second.getTranslatedKeyMessage(),
                third.getTranslatedKeyMessage(), fourth.getTranslatedKeyMessage());
    }
}
