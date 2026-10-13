package com.benbenlaw.roomopolis.network.packet;

import com.benbenlaw.Roomopolis;
import com.benbenlaw.roomopolis.loader.GlobalTemplateStore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.network.handling.IPayloadHandler;

import java.util.HashMap;
import java.util.Map;

public record ShareTemplatePacket(String name, Identifier definition, Map<Block, Block> palette) implements CustomPacketPayload {

    public static final Type<ShareTemplatePacket> TYPE = new Type<>(Roomopolis.identifier("share_template"));

    public static final IPayloadHandler<ShareTemplatePacket> HANDLER = (packet, context) -> {

        if (!(context.player() instanceof ServerPlayer player)) return;

        GlobalTemplateStore.Result result = GlobalTemplateStore.add(player, packet.name(), packet.definition(), packet.palette());

        switch (result) {
            case OK -> player.sendOverlayMessage(Component.translatable("message.rooms.global.shared", packet.name()).withStyle(ChatFormatting.GREEN));
            case DUPLICATE -> player.sendOverlayMessage(Component.translatable("message.rooms.global.duplicate").withStyle(ChatFormatting.YELLOW));
            case FULL -> player.sendOverlayMessage(Component.translatable("message.rooms.global.full").withStyle(ChatFormatting.RED));
            case INVALID -> player.sendOverlayMessage(Component.translatable("message.rooms.global.invalid").withStyle(ChatFormatting.RED));
        }
    };

    public static final StreamCodec<RegistryFriendlyByteBuf, ShareTemplatePacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, ShareTemplatePacket::name,
            Identifier.STREAM_CODEC, ShareTemplatePacket::definition,
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.registry(Registries.BLOCK), ByteBufCodecs.registry(Registries.BLOCK)), ShareTemplatePacket::palette,
            ShareTemplatePacket::new
    );

    @Override
    public Type<ShareTemplatePacket> type() {
        return TYPE;
    }
}
