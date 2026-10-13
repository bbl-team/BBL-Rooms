package com.benbenlaw.roomopolis.loader;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public record CustomTemplate(String id, String name, String ownerUuid, String ownerName, String path) {

    private static final Set<Identifier> KNOWN = ConcurrentHashMap.newKeySet();

    public static final StreamCodec<RegistryFriendlyByteBuf, CustomTemplate> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, CustomTemplate::id,
            ByteBufCodecs.STRING_UTF8, CustomTemplate::name,
            ByteBufCodecs.STRING_UTF8, CustomTemplate::ownerUuid,
            ByteBufCodecs.STRING_UTF8, CustomTemplate::ownerName,
            ByteBufCodecs.STRING_UTF8, CustomTemplate::path,
            CustomTemplate::new
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, List<CustomTemplate>> LIST_CODEC =
            ByteBufCodecs.collection(ArrayList::new, STREAM_CODEC);

    public Identifier structureId() {
        return Identifier.fromNamespaceAndPath("rooms", path);
    }

    public static CustomTemplate withLegacyPath(CustomTemplate template) {
        return template.path() != null ? template
                : new CustomTemplate(template.id(), template.name(), template.ownerUuid(), template.ownerName(), "custom/" + template.id());
    }

    public static boolean isCustomId(Identifier id) {
        return id != null && KNOWN.contains(id);
    }

    public static void markKnown(Identifier id) {
        KNOWN.add(id);
    }

    public static void forget(Identifier id) {
        KNOWN.remove(id);
    }

    public static void forgetAll() {
        KNOWN.clear();
    }

    public static String sanitize(String raw) {
        String cleaned = raw.toLowerCase().replaceAll("[^a-z0-9._-]+", "_").replaceAll("^_+|_+$", "");
        return cleaned.isEmpty() ? "template" : cleaned;
    }
}
