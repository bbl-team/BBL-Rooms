package com.benbenlaw.roomopolis.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.List;

public class PlacerUi {

    public static final int PANEL_BACKGROUND = 0xFF1E1E1E;
    public static final int PANEL_BORDER = 0xFF444444;
    public static final int BOX_BACKGROUND = 0xFF2B2B2B;
    public static final int BOX_BORDER = 0xFF555555;
    public static final int BOX_HOVER_BORDER = 0xFF999999;
    public static final int SELECTED_BORDER = 0xFF00E5FF;

    public static final int TITLE_COLOR = 0xFFFFD700;
    public static final int ACCENT_COLOR = 0xFF00E5FF;
    public static final int MUTED_COLOR = 0xFF999999;
    public static final int BUY_COLOR_TEXT = 0xFF4CAF50;
    public static final int DANGER_TEXT = 0xFFFF5555;

    public static final int SCROLLBAR_TRACK_COLOR = 0xFF141414;
    public static final int SCROLLBAR_THUMB_COLOR = 0xFF777777;

    public static final int GREEN = 0xFF3A8F3A;
    public static final int GREEN_HOVER = 0xFF4CAF50;
    public static final int GREEN_BORDER = 0xFF1F5C1F;
    public static final int BLUE = 0xFF2E5F8F;
    public static final int BLUE_HOVER = 0xFF3D7AB5;
    public static final int BLUE_BORDER = 0xFF1A3A57;
    public static final int GREY = 0xFF3A3A3A;
    public static final int GREY_HOVER = 0xFF4E4E4E;
    public static final int GREY_BORDER = 0xFF222222;
    public static final int DISABLED = 0xFF4A2E2E;
    public static final int DISABLED_BORDER = 0xFF6B3B3B;

    public static void panel(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, PANEL_BACKGROUND);
        graphics.outline(x, y, width, height, PANEL_BORDER);
    }

    public static void dim(GuiGraphicsExtractor graphics, int width, int height) {
        graphics.fill(0, 0, width, height, 0xAA000000);
    }

    public static void box(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int borderColor) {
        graphics.fill(x, y, x + width, y + height, BOX_BACKGROUND);
        graphics.outline(x, y, width, height, borderColor);
    }

    public static void scrollbar(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int offset, int maxOffset) {
        if (maxOffset <= 0) return;
        graphics.fill(x, y, x + width, y + height, SCROLLBAR_TRACK_COLOR);
        int thumb = Math.max(10, height / (maxOffset + 1));
        int thumbY = y + (height - thumb) * offset / maxOffset;
        graphics.fill(x, thumbY, x + width, thumbY + thumb, SCROLLBAR_THUMB_COLOR);
    }

    public static Component fit(Font font, Component text, int maxWidth) {
        String raw = text.getString();
        if (font.width(raw) <= maxWidth) return text;

        String ellipsis = "...";
        while (raw.length() > 1 && font.width(raw + ellipsis) > maxWidth) {
            raw = raw.substring(0, raw.length() - 1);
        }
        return Component.literal(raw + ellipsis);
    }

    public static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    public enum Style {
        GREEN(PlacerUi.GREEN, PlacerUi.GREEN_HOVER, PlacerUi.GREEN_BORDER),
        BLUE(PlacerUi.BLUE, PlacerUi.BLUE_HOVER, PlacerUi.BLUE_BORDER),
        GREY(PlacerUi.GREY, PlacerUi.GREY_HOVER, PlacerUi.GREY_BORDER),
        RED(0xFF8C2A2A, 0xFFB83838, 0xFF4A1414);

        final int color;
        final int hover;
        final int border;

        Style(int color, int hover, int border) {
            this.color = color;
            this.hover = hover;
            this.border = border;
        }
    }

    public static class FlatButton {

        private final Runnable action;
        private Style style;
        private Component label;
        private int x, y, width, height;
        public boolean active = true;

        public FlatButton(Component label, Style style, Runnable action) {
            this.label = label;
            this.style = style;
            this.action = action;
        }

        public FlatButton bounds(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            return this;
        }

        public FlatButton style(Style style) {
            this.style = style;
            return this;
        }

        public FlatButton label(Component label) {
            this.label = label;
            return this;
        }

        public boolean contains(double mouseX, double mouseY) {
            return inside(mouseX, mouseY, x, y, width, height);
        }

        public void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
            boolean hovered = active && contains(mouseX, mouseY);
            int fill = !active ? DISABLED : (hovered ? style.hover : style.color);
            int border = !active ? DISABLED_BORDER : style.border;

            graphics.fill(x, y, x + width, y + height, fill);
            graphics.outline(x, y, width, height, border);
            graphics.centeredText(Minecraft.getInstance().font, label, x + width / 2, y + (height - 8) / 2 + 1,
                    active ? 0xFFFFFFFF : 0xFFAA8888);
        }

        public boolean click(double mouseX, double mouseY) {
            if (!active || !contains(mouseX, mouseY)) return false;
            action.run();
            return true;
        }
    }

    public static boolean clickAny(List<FlatButton> buttons, double mouseX, double mouseY) {
        for (FlatButton button : buttons) {
            if (button.click(mouseX, mouseY)) return true;
        }
        return false;
    }

    public static void renderAll(List<FlatButton> buttons, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        for (FlatButton button : buttons) {
            button.render(graphics, mouseX, mouseY);
        }
    }
}
