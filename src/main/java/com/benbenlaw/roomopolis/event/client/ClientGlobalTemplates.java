package com.benbenlaw.roomopolis.event.client;

import com.benbenlaw.roomopolis.loader.GlobalTemplate;
import com.benbenlaw.roomopolis.loader.TemplateData;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

public class ClientGlobalTemplates {

    private static List<GlobalTemplate> templates = new ArrayList<>();

    public static List<GlobalTemplate> all() {
        return templates;
    }

    public static void set(List<GlobalTemplate> updated) {
        templates = new ArrayList<>(updated);
        registerPreviews();
    }

    public static void registerPreviews() {
        var player = Minecraft.getInstance().player;
        if (player == null) return;

        for (GlobalTemplate template : templates) {
            TemplateData.clearPalette(player.getUUID(), template.previewKey());
            template.palette().forEach((from, to) ->
                    TemplateData.setPaletteMapping(player.getUUID(), template.previewKey(), from, to));
        }
    }
}
