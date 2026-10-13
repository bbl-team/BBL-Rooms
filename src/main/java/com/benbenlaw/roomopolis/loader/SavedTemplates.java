package com.benbenlaw.roomopolis.loader;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class SavedTemplates {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static class Entry {
        public String id;
        public String name;
        public String definition;
        public Map<String, String> palette = new LinkedHashMap<>();

        public Identifier definitionId() {
            return Identifier.parse(definition);
        }

        public Identifier previewKey() {
            return Identifier.fromNamespaceAndPath("rooms", "saved/" + id);
        }

        public Map<Block, Block> blocks() {
            Map<Block, Block> result = new LinkedHashMap<>();
            palette.forEach((from, to) -> {
                Block source = BuiltInRegistries.BLOCK.getValue(Identifier.parse(from));
                Block target = BuiltInRegistries.BLOCK.getValue(Identifier.parse(to));
                if (source != Blocks.AIR && target != Blocks.AIR) result.put(source, target);
            });
            return result;
        }
    }

    private static List<Entry> entries = null;

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("rooms_saved_templates.json");
    }

    public static List<Entry> all() {
        if (entries == null) load();
        return entries;
    }

    private static void load() {
        entries = new ArrayList<>();
        Path path = file();
        if (!Files.exists(path)) return;

        try (Reader reader = Files.newBufferedReader(path)) {
            List<Entry> loaded = GSON.fromJson(reader, new TypeToken<List<Entry>>() {}.getType());
            if (loaded != null) entries.addAll(loaded);
        } catch (Exception e) {
            LOGGER.error("Failed to read saved templates", e);
        }
    }

    private static void save() {
        try (Writer writer = Files.newBufferedWriter(file())) {
            GSON.toJson(all(), writer);
        } catch (IOException e) {
            LOGGER.error("Failed to write saved templates", e);
        }
    }

    public static String defaultName(Identifier definitionId, String baseName) {
        long sameBase = all().stream().filter(e -> e.definition.equals(definitionId.toString())).count();
        return baseName + " " + (sameBase + 1);
    }

    public static Entry add(Identifier definitionId, String name, Map<Block, Block> palette) {

        Entry entry = new Entry();
        entry.id = UUID.randomUUID().toString().substring(0, 8);
        entry.name = name;
        entry.definition = definitionId.toString();
        palette.forEach((from, to) -> entry.palette.put(
                BuiltInRegistries.BLOCK.getKey(from).toString(), BuiltInRegistries.BLOCK.getKey(to).toString()));

        all().add(entry);
        save();
        registerPreview(entry);
        return entry;
    }

    public static void remove(Entry entry) {
        all().remove(entry);
        var player = Minecraft.getInstance().player;
        if (player != null) TemplateData.clearPalette(player.getUUID(), entry.previewKey());
        save();
    }

    public static void registerPreview(Entry entry) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;

        TemplateData.clearPalette(player.getUUID(), entry.previewKey());
        entry.blocks().forEach((from, to) -> TemplateData.setPaletteMapping(player.getUUID(), entry.previewKey(), from, to));
    }

    public static void registerAllPreviews() {
        all().forEach(SavedTemplates::registerPreview);
    }
}
