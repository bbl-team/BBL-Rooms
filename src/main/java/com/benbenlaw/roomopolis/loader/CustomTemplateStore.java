package com.benbenlaw.roomopolis.loader;

import com.benbenlaw.roomopolis.loader.options.BlockTarget;
import com.benbenlaw.roomopolis.loader.options.TemplateDoorOptions;
import com.benbenlaw.roomopolis.loader.options.TemplatePlacementOptions;
import com.benbenlaw.roomopolis.loader.options.TemplateRestrictionOptions;
import com.benbenlaw.roomopolis.network.packet.CustomTemplatesPacket;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class CustomTemplateStore {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final int MAX_PER_PLAYER = 30;
    public static final int MAX_SIDE = 48;
    public static final int MAX_VOLUME = 50000;
    public static final int MAX_NAME_LENGTH = 32;
    private static final double MAX_DISTANCE_SQ = 160.0 * 160.0;

    public enum Result { OK, INVALID, TOO_LARGE, EMPTY, LIMIT, NOT_LOADED }

    private static Path loadedPath = null;
    private static final List<CustomTemplate> entries = new ArrayList<>();
    private static final Map<Identifier, TemplateDefinition> definitions = new HashMap<>();

    private static Path path(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("rooms_custom_templates.json");
    }

    private static void ensureLoaded(MinecraftServer server) {
        Path path = path(server);
        if (path.equals(loadedPath)) return;

        loadedPath = path;
        entries.clear();
        definitions.clear();
        CustomTemplate.forgetAll();

        if (!Files.exists(path)) return;

        try (Reader reader = Files.newBufferedReader(path)) {
            List<CustomTemplate> loaded = GSON.fromJson(reader, new TypeToken<List<CustomTemplate>>() {}.getType());
            if (loaded != null) {
                loaded.stream().map(CustomTemplate::withLegacyPath).forEach(entries::add);
                entries.forEach(e -> {
                    definitions.put(e.structureId(), buildDefinition(e));
                    CustomTemplate.markKnown(e.structureId());
                });
            }
        } catch (Exception e) {
            LOGGER.error("Failed to read custom templates", e);
        }
    }

    private static void save(MinecraftServer server) {
        try (Writer writer = Files.newBufferedWriter(path(server))) {
            GSON.toJson(entries, writer);
        } catch (IOException e) {
            LOGGER.error("Failed to write custom templates", e);
        }
    }

    private static TemplateDefinition buildDefinition(CustomTemplate template) {
        return new TemplateDefinition(
                template.structureId(),
                template.name(),
                BlockTarget.fromString("*"),
                new TemplatePlacementOptions(0, 0, 0, Rotation.NONE, false, false),
                new TemplateDoorOptions(0, 0, 0, 0),
                new TemplateRestrictionOptions(true, false, false, Optional.empty(), true, 1000),
                Map.of()
        );
    }

    public static TemplateDefinition definition(Identifier id) {
        return definitions.get(id);
    }

    public static List<CustomTemplate> all(MinecraftServer server) {
        ensureLoaded(server);
        return List.copyOf(entries);
    }

    public static Map<Identifier, TemplateDefinition> visibleDefinitions(ServerPlayer player) {
        Map<Identifier, TemplateDefinition> result = new HashMap<>();
        for (CustomTemplate template : visibleTo(player)) {
            result.put(template.structureId(), definitions.get(template.structureId()));
        }
        return result;
    }

    public static List<CustomTemplate> visibleTo(ServerPlayer player) {

        MinecraftServer server = player.level().getServer();
        ensureLoaded(server);

        String uuid = player.getUUID().toString();
        List<GlobalTemplate> globals = GlobalTemplateStore.all(server);
        List<CustomTemplate> visible = new ArrayList<>();

        for (CustomTemplate template : entries) {
            boolean shared = globals.stream().anyMatch(g -> g.definition().equals(template.structureId()));
            if (shared || template.ownerUuid().equals(uuid)) visible.add(template);
        }
        return visible;
    }

    public static void stripBlockEntityData(StructureTemplate template) {

        for (StructureTemplate.Palette palette : template.palettes) {
            try {
                palette.blocks().replaceAll(info -> info.nbt() == null ? info
                        : new StructureTemplate.StructureBlockInfo(info.pos(), info.state(), null));
            } catch (UnsupportedOperationException e) {
                LOGGER.warn("Could not strip block entity data from template palette");
            }
        }
    }

    public static boolean ownedBy(ServerPlayer player, Identifier structureId) {
        ensureLoaded(player.level().getServer());
        return entries.stream().anyMatch(e -> e.structureId().equals(structureId) && e.ownerUuid().equals(player.getUUID().toString()));
    }

    public static Result create(ServerPlayer player, BlockPos a, BlockPos b, String rawName) {

        ServerLevel level = player.level();
        MinecraftServer server = level.getServer();
        ensureLoaded(server);

        String name = rawName.trim();
        if (name.length() > MAX_NAME_LENGTH) name = name.substring(0, MAX_NAME_LENGTH);
        if (name.isEmpty()) return Result.INVALID;

        String owner = player.getUUID().toString();
        if (entries.stream().filter(e -> e.ownerUuid().equals(owner)).count() >= MAX_PER_PLAYER) return Result.LIMIT;

        if (player.distanceToSqr(Vec3.atCenterOf(a)) > MAX_DISTANCE_SQ || player.distanceToSqr(Vec3.atCenterOf(b)) > MAX_DISTANCE_SQ) {
            return Result.INVALID;
        }

        BlockPos min = new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
        BlockPos max = new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
        Vec3i size = new Vec3i(max.getX() - min.getX() + 1, max.getY() - min.getY() + 1, max.getZ() - min.getZ() + 1);

        if (size.getX() > MAX_SIDE || size.getY() > MAX_SIDE || size.getZ() > MAX_SIDE
                || (long) size.getX() * size.getY() * size.getZ() > MAX_VOLUME) {
            return Result.TOO_LARGE;
        }

        if (!level.hasChunksAt(min, max)) return Result.NOT_LOADED;

        String id = UUID.randomUUID().toString().substring(0, 8);
        String path = uniquePath(player, name);
        Identifier structureId = Identifier.fromNamespaceAndPath("rooms", path);

        StructureTemplateManager manager = server.getStructureManager();
        StructureTemplate template = manager.getOrCreate(structureId);
        template.fillFromWorld(level, min, size, false, List.of(Blocks.AIR, Blocks.STRUCTURE_VOID));

        if (template.palettes.isEmpty() || template.palettes.getFirst().blocks().isEmpty()) {
            manager.remove(structureId);
            return Result.EMPTY;
        }

        stripBlockEntityData(template);

        template.setAuthor(player.getName().getString());
        manager.save(structureId);

        CustomTemplate entry = new CustomTemplate(id, name, owner, player.getName().getString(), path);
        entries.add(entry);
        definitions.put(structureId, buildDefinition(entry));
        CustomTemplate.markKnown(structureId);
        save(server);
        return Result.OK;
    }

    private static String uniquePath(ServerPlayer player, String name) {

        String folder = CustomTemplate.sanitize(player.getName().getString());
        String file = CustomTemplate.sanitize(name);
        String candidate = folder + "/" + file;
        int suffix = 2;

        while (isPathTaken(player.level().getServer(), candidate)) {
            candidate = folder + "/" + file + "_" + suffix++;
        }
        return candidate;
    }

    private static boolean isPathTaken(MinecraftServer server, String path) {
        if (entries.stream().anyMatch(e -> e.path().equals(path))) return true;

        Identifier id = Identifier.fromNamespaceAndPath("rooms", path);
        return server.getStructureManager().get(id).isPresent();
    }

    public static boolean delete(ServerPlayer player, String id) {

        MinecraftServer server = player.level().getServer();
        ensureLoaded(server);

        CustomTemplate target = entries.stream()
                .filter(e -> e.id().equals(id) && e.ownerUuid().equals(player.getUUID().toString()))
                .findFirst().orElse(null);
        if (target == null) return false;

        entries.remove(target);
        definitions.remove(target.structureId());
        CustomTemplate.forget(target.structureId());
        save(server);

        server.getStructureManager().remove(target.structureId());
        try {
            Path file = server.getWorldPath(LevelResource.GENERATED_DIR)
                    .resolve(target.structureId().getNamespace())
                    .resolve("structures")
                    .resolve(target.structureId().getPath() + ".nbt");
            Files.deleteIfExists(file);
        } catch (IOException e) {
            LOGGER.warn("Could not delete custom template file", e);
        }

        GlobalTemplateStore.removeByDefinition(server, target.structureId());
        broadcastLists(server);
        return true;
    }

    public static void sendList(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new CustomTemplatesPacket(visibleTo(player)));
    }

    public static void broadcastLists(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendList(player);
        }
    }
}
