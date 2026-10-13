package com.benbenlaw.roomopolis.event.client;

import com.benbenlaw.roomopolis.loader.CustomTemplate;
import com.benbenlaw.roomopolis.loader.TemplateData;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

public class ClientCustomTemplates {

    private static List<CustomTemplate> templates = new ArrayList<>();

    public static List<CustomTemplate> all() {
        return templates;
    }

    public static List<CustomTemplate> mine() {
        var player = Minecraft.getInstance().player;
        if (player == null) return List.of();

        String uuid = player.getUUID().toString();
        return templates.stream().filter(t -> t.ownerUuid().equals(uuid)).toList();
    }

    public static CustomTemplate find(net.minecraft.resources.Identifier structureId) {
        return templates.stream().filter(t -> t.structureId().equals(structureId)).findFirst().orElse(null);
    }

    public static void set(List<CustomTemplate> updated) {

        for (CustomTemplate old : templates) {
            if (updated.stream().noneMatch(t -> t.id().equals(old.id()))) {
                TemplateData.clearActiveTemplate(old.structureId());
                CustomTemplate.forget(old.structureId());
            }
        }

        updated.forEach(t -> CustomTemplate.markKnown(t.structureId()));

        templates = new ArrayList<>(updated);
    }
}
