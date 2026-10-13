package com.benbenlaw.roomopolis.network.packet;

import com.benbenlaw.Roomopolis;
import com.benbenlaw.roomopolis.event.UpdateKeyCache;
import com.benbenlaw.roomopolis.loader.CustomTemplateStore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadHandler;

public record CreateTemplatePacket(BlockPos cornerA, BlockPos cornerB, String name) implements CustomPacketPayload {

    public static final Type<CreateTemplatePacket> TYPE = new Type<>(Roomopolis.identifier("create_template"));

    public static final IPayloadHandler<CreateTemplatePacket> HANDLER = (packet, context) -> {

        if (!(context.player() instanceof ServerPlayer player)) return;

        CustomTemplateStore.Result result = CustomTemplateStore.create(player, packet.cornerA(), packet.cornerB(), packet.name());

        switch (result) {
            case OK -> {
                player.sendOverlayMessage(Component.translatable("message.rooms.create.created", packet.name().trim()).withStyle(ChatFormatting.GREEN));
                UpdateKeyCache.sendTemplates(player);
            }
            case TOO_LARGE -> player.sendOverlayMessage(Component.translatable("message.rooms.create.too_large",
                    CustomTemplateStore.MAX_SIDE).withStyle(ChatFormatting.RED));
            case EMPTY -> player.sendOverlayMessage(Component.translatable("message.rooms.create.empty").withStyle(ChatFormatting.RED));
            case LIMIT -> player.sendOverlayMessage(Component.translatable("message.rooms.create.limit",
                    CustomTemplateStore.MAX_PER_PLAYER).withStyle(ChatFormatting.RED));
            case NOT_LOADED -> player.sendOverlayMessage(Component.translatable("message.rooms.create.not_loaded").withStyle(ChatFormatting.RED));
            case INVALID -> player.sendOverlayMessage(Component.translatable("message.rooms.create.invalid").withStyle(ChatFormatting.RED));
        }
    };

    public static final StreamCodec<RegistryFriendlyByteBuf, CreateTemplatePacket> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, CreateTemplatePacket::cornerA,
            BlockPos.STREAM_CODEC, CreateTemplatePacket::cornerB,
            ByteBufCodecs.STRING_UTF8, CreateTemplatePacket::name,
            CreateTemplatePacket::new
    );

    @Override
    public Type<CreateTemplatePacket> type() {
        return TYPE;
    }
}
