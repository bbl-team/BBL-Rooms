package com.benbenlaw.roomopolis.network.packet;

import com.benbenlaw.Roomopolis;
import com.benbenlaw.roomopolis.loader.GlobalTemplateStore;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadHandler;

public record DeleteGlobalTemplatePacket(String id) implements CustomPacketPayload {

    public static final Type<DeleteGlobalTemplatePacket> TYPE = new Type<>(Roomopolis.identifier("delete_global_template"));

    public static final IPayloadHandler<DeleteGlobalTemplatePacket> HANDLER = (packet, context) -> {
        if (context.player() instanceof ServerPlayer player) {
            GlobalTemplateStore.remove(player, packet.id());
        }
    };

    public static final StreamCodec<RegistryFriendlyByteBuf, DeleteGlobalTemplatePacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, DeleteGlobalTemplatePacket::id,
            DeleteGlobalTemplatePacket::new
    );

    @Override
    public Type<DeleteGlobalTemplatePacket> type() {
        return TYPE;
    }
}
