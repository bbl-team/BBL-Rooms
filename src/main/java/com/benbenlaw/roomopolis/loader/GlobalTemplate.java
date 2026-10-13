package com.benbenlaw.roomopolis.loader;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public record GlobalTemplate(String id, String name, Identifier definition, Map<Block, Block> palette, String authorName, String authorUuid) {

    public static final StreamCodec<RegistryFriendlyByteBuf, GlobalTemplate> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, GlobalTemplate::id,
            ByteBufCodecs.STRING_UTF8, GlobalTemplate::name,
            Identifier.STREAM_CODEC, GlobalTemplate::definition,
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.registry(Registries.BLOCK), ByteBufCodecs.registry(Registries.BLOCK)), GlobalTemplate::palette,
            ByteBufCodecs.STRING_UTF8, GlobalTemplate::authorName,
            ByteBufCodecs.STRING_UTF8, GlobalTemplate::authorUuid,
            GlobalTemplate::new
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, List<GlobalTemplate>> LIST_CODEC =
            ByteBufCodecs.collection(ArrayList::new, STREAM_CODEC);

    public Identifier previewKey() {
        return Identifier.fromNamespaceAndPath("rooms", "global/" + id);
    }
}
