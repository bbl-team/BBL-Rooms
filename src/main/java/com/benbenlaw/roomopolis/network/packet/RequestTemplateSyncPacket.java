package com.benbenlaw.roomopolis.network.packet;

import com.benbenlaw.Roomopolis;
import com.benbenlaw.roomopolis.event.UpdateKeyCache;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadHandler;

public record RequestTemplateSyncPacket() implements CustomPacketPayload {

    public static final Type<RequestTemplateSyncPacket> TYPE = new Type<>(Roomopolis.identifier("request_template_sync"));

    public static final IPayloadHandler<RequestTemplateSyncPacket> HANDLER = (packet, context) -> {
        if (context.player() instanceof ServerPlayer player) {
            UpdateKeyCache.sendTemplates(player);
        }
    };

    public static final StreamCodec<RegistryFriendlyByteBuf, RequestTemplateSyncPacket> STREAM_CODEC =
            StreamCodec.unit(new RequestTemplateSyncPacket());

    @Override
    public Type<RequestTemplateSyncPacket> type() {
        return TYPE;
    }
}
