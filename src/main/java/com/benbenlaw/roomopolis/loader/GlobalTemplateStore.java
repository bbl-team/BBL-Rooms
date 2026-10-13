package com.benbenlaw.roomopolis.loader;

import com.benbenlaw.roomopolis.network.packet.GlobalTemplatesPacket;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.network.PacketDistributor;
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

public class GlobalTemplateStore {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final int MAX_ENTRIES = 200;
    public static final int MAX_PALETTE_SIZE = 256;
    public static final int MAX_NAME_LENGTH = 32;

    private static class Stored {
        String id;
        String name;
        String definition;
        Map<String, String> palette = new LinkedHashMap<>();
        String authorName;
        String authorUuid;
    }

    public enum Result { OK, INVALID, DUPLICATE, FULL }

    private static Path loadedPath = null;
    private static final List<GlobalTemplate> entries = new ArrayList<>();

    private static Path path(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("rooms_global_templates.json");
    }

    private static void ensureLoaded(MinecraftServer server) {
        Path path = path(server);
        if (path.equals(loadedPath)) return;

        loadedPath = path;
        entries.clear();

        if (!Files.exists(path)) return;

        try (Reader reader = Files.newBufferedReader(path)) {
            List<Stored> stored = GSON.fromJson(reader, new TypeToken<List<Stored>>() {}.getType());
            if (stored == null) return;

            for (Stored s : stored) {
                Map<Block, Block> palette = new LinkedHashMap<>();
                s.palette.forEach((from, to) -> {
                    Block source = BuiltInRegistries.BLOCK.getValue(Identifier.parse(from));
                    Block target = BuiltInRegistries.BLOCK.getValue(Identifier.parse(to));
                    if (source != Blocks.AIR && target != Blocks.AIR) palette.put(source, target);
                });
                entries.add(new GlobalTemplate(s.id, s.name, Identifier.parse(s.definition), palette, s.authorName, s.authorUuid));
            }
        } catch (Exception e) {
            LOGGER.error("Failed to read global templates", e);
        }
    }

    private static void save(MinecraftServer server) {
        List<Stored> stored = new ArrayList<>();

        for (GlobalTemplate template : entries) {
            Stored s = new Stored();
            s.id = template.id();
            s.name = template.name();
            s.definition = template.definition().toString();
            s.authorName = template.authorName();
            s.authorUuid = template.authorUuid();
            template.palette().forEach((from, to) -> s.palette.put(
                    BuiltInRegistries.BLOCK.getKey(from).toString(), BuiltInRegistries.BLOCK.getKey(to).toString()));
            stored.add(s);
        }

        try (Writer writer = Files.newBufferedWriter(path(server))) {
            GSON.toJson(stored, writer);
        } catch (IOException e) {
            LOGGER.error("Failed to write global templates", e);
        }
    }

    public static List<GlobalTemplate> all(MinecraftServer server) {
        ensureLoaded(server);
        return List.copyOf(entries);
    }

    public static Result add(ServerPlayer player, String rawName, Identifier definition, Map<Block, Block> palette) {

        MinecraftServer server = player.level().getServer();
        ensureLoaded(server);

        String name = rawName.trim();
        if (name.length() > MAX_NAME_LENGTH) name = name.substring(0, MAX_NAME_LENGTH);

        boolean customOwned = CustomTemplate.isCustomId(definition) && CustomTemplateStore.ownedBy(player, definition);

        if (name.isEmpty() || (palette.isEmpty() && !customOwned) || palette.size() > MAX_PALETTE_SIZE
                || TemplateData.getTemplateDefinition(definition) == null) {
            return Result.INVALID;
        }

        String author = player.getUUID().toString();
        for (GlobalTemplate existing : entries) {
            if (existing.authorUuid().equals(author) && existing.definition().equals(definition) && existing.palette().equals(palette)) {
                return Result.DUPLICATE;
            }
        }

        if (entries.size() >= MAX_ENTRIES) return Result.FULL;

        entries.add(new GlobalTemplate(UUID.randomUUID().toString().substring(0, 8), name, definition,
                new LinkedHashMap<>(palette), player.getName().getString(), author));
        save(server);
        broadcast(server);

        if (CustomTemplate.isCustomId(definition)) {
            for (ServerPlayer other : server.getPlayerList().getPlayers()) {
                com.benbenlaw.roomopolis.event.UpdateKeyCache.sendTemplates(other);
            }
        }
        return Result.OK;
    }

    public static boolean remove(ServerPlayer player, String id) {

        MinecraftServer server = player.level().getServer();
        ensureLoaded(server);

        boolean removed = entries.removeIf(t -> t.id().equals(id) && t.authorUuid().equals(player.getUUID().toString()));
        if (removed) {
            save(server);
            broadcast(server);
        }
        return removed;
    }

    public static void removeByDefinition(MinecraftServer server, Identifier definition) {
        ensureLoaded(server);
        if (entries.removeIf(t -> t.definition().equals(definition))) {
            save(server);
            broadcast(server);
        }
    }

    public static void broadcast(MinecraftServer server) {
        PacketDistributor.sendToAllPlayers(new GlobalTemplatesPacket(all(server)));
    }

    public static void sendTo(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new GlobalTemplatesPacket(all(player.level().getServer())));
    }
}
