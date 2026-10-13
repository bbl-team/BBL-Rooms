package com.benbenlaw.roomopolis.screen;

import com.benbenlaw.roomopolis.event.client.ClientCustomTemplates;
import com.benbenlaw.roomopolis.event.client.PlacerSelectionState;
import com.benbenlaw.roomopolis.loader.CustomTemplateStore;
import com.benbenlaw.roomopolis.network.packet.CreateTemplatePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;

public class CreateTemplateScreen extends Screen {

    private static final int WIDTH = 200;
    private static final int HEIGHT = 108;

    private final BlockPos cornerA;
    private final BlockPos cornerB;
    private final Vec3i size;
    private final boolean tooLarge;

    private EditBox nameBox;
    private int panelX, panelY;
    private final List<PlacerUi.FlatButton> buttons = new ArrayList<>();

    public CreateTemplateScreen(BlockPos cornerA, BlockPos cornerB) {
        super(Component.translatable("tooltip.rooms.create.title"));
        this.cornerA = cornerA;
        this.cornerB = cornerB;
        this.size = PlacerSelectionState.size(cornerA, cornerB);
        this.tooLarge = size.getX() > CustomTemplateStore.MAX_SIDE || size.getY() > CustomTemplateStore.MAX_SIDE
                || size.getZ() > CustomTemplateStore.MAX_SIDE
                || (long) size.getX() * size.getY() * size.getZ() > CustomTemplateStore.MAX_VOLUME;
    }

    @Override
    protected void init() {

        panelX = (width - WIDTH) / 2;
        panelY = (height - HEIGHT) / 2;

        String previous = nameBox != null ? nameBox.getValue()
                : Component.translatable("tooltip.rooms.create.default_name").getString() + " " + (ClientCustomTemplates.mine().size() + 1);

        nameBox = new EditBox(Minecraft.getInstance().font, panelX + 8, panelY + 44, WIDTH - 16, 18, Component.literal("Name"));
        nameBox.setMaxLength(CustomTemplateStore.MAX_NAME_LENGTH);
        nameBox.setValue(previous);
        addRenderableWidget(nameBox);
        setFocused(nameBox);

        buttons.clear();
        buttons.add(new PlacerUi.FlatButton(Component.translatable("tooltip.rooms.cancel"), PlacerUi.Style.GREY, this::cancel)
                .bounds(panelX + 8, panelY + HEIGHT - 28, 84, 20));

        PlacerUi.FlatButton create = new PlacerUi.FlatButton(Component.translatable("tooltip.rooms.create.confirm"), PlacerUi.Style.GREEN, this::confirm)
                .bounds(panelX + WIDTH - 92, panelY + HEIGHT - 28, 84, 20);
        create.active = !tooLarge;
        buttons.add(create);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        PlacerUi.panel(graphics, panelX, panelY, WIDTH, HEIGHT);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        Font font = Minecraft.getInstance().font;

        graphics.text(font, Component.translatable("tooltip.rooms.create.title"), panelX + 8, panelY + 8, PlacerUi.TITLE_COLOR, true);

        Component sizeText = Component.translatable("tooltip.rooms.create.size", size.getX(), size.getY(), size.getZ());
        graphics.text(font, sizeText, panelX + 8, panelY + 20, tooLarge ? PlacerUi.DANGER_TEXT : 0xFFDDDDDD, false);

        if (tooLarge) {
            graphics.text(font, PlacerUi.fit(font, Component.translatable("tooltip.rooms.create.too_large", CustomTemplateStore.MAX_SIDE), WIDTH - 16),
                    panelX + 8, panelY + 30, PlacerUi.DANGER_TEXT, false);
        } else {
            graphics.text(font, Component.translatable("tooltip.rooms.palette.name"), panelX + 8, panelY + 33, PlacerUi.MUTED_COLOR, false);
        }

        PlacerUi.renderAll(buttons, graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (PlacerUi.clickAny(buttons, event.x(), event.y())) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if ((event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER) && !tooLarge) {
            confirm();
            return true;
        }
        return super.keyPressed(event);
    }

    private void confirm() {
        ClientPacketDistributor.sendToServer(new CreateTemplatePacket(cornerA, cornerB, nameBox.getValue()));
        PlacerSelectionState.cancel();
        Minecraft.getInstance().setScreen(null);
    }

    private void cancel() {
        PlacerSelectionState.cancel();
        Minecraft.getInstance().setScreen(null);
    }

    @Override
    public void onClose() {
        cancel();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
