package com.benbenlaw.roomopolis.event.client;

import com.benbenlaw.Roomopolis;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

public class PlacerKeys {

    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Roomopolis.identifier("placer"));

    public static final KeyMapping NUDGE_FORWARD = key("nudge_forward", GLFW.GLFW_KEY_UP);
    public static final KeyMapping NUDGE_BACK = key("nudge_back", GLFW.GLFW_KEY_DOWN);
    public static final KeyMapping NUDGE_LEFT = key("nudge_left", GLFW.GLFW_KEY_LEFT);
    public static final KeyMapping NUDGE_RIGHT = key("nudge_right", GLFW.GLFW_KEY_RIGHT);
    public static final KeyMapping NUDGE_UP = key("nudge_up", GLFW.GLFW_KEY_PAGE_UP);
    public static final KeyMapping NUDGE_DOWN = key("nudge_down", GLFW.GLFW_KEY_PAGE_DOWN);
    public static final KeyMapping ROTATE_CLOCKWISE = key("rotate_clockwise", GLFW.GLFW_KEY_R);
    public static final KeyMapping ROTATE_COUNTER_CLOCKWISE = key("rotate_counter_clockwise", GLFW.GLFW_KEY_T);
    public static final KeyMapping RESET = key("reset", GLFW.GLFW_KEY_BACKSPACE);

    public static final KeyMapping[] ALL = {
            NUDGE_FORWARD, NUDGE_BACK, NUDGE_LEFT, NUDGE_RIGHT, NUDGE_UP, NUDGE_DOWN,
            ROTATE_CLOCKWISE, ROTATE_COUNTER_CLOCKWISE, RESET
    };

    private static KeyMapping key(String name, int defaultKey) {
        return new KeyMapping("key.rooms.placer." + name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, defaultKey, CATEGORY);
    }
}
