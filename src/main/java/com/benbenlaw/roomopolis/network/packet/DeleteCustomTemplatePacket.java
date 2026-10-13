package com.benbenlaw.roomopolis.network.packet;

import com.benbenlaw.Roomopolis;
import com.benbenlaw.roomopolis.loader.CustomTemplateStore;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadHandler;

public record DeleteCustomTemplatePacket(String id) implements CustomPacketPayload {

    public static final Type<DeleteCustomTemplatePacket> TYPE = new Type<>(Roomopolis.identifier("delete_custom_template"));

    public static final IPayloadHandler<DeleteCustomTemplatePacket> HANDLER = (packet, context) -> {
        if (context.player() instanceof ServerPlayer player) {
            CustomTemplateStore.delete(player, packet.id());
        }
    };

    public static final StreamCodec<RegistryFriendlyByteBuf, DeleteCustomTemplatePacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, DeleteCustomTemplatePacket::id,
            DeleteCustomTemplatePacket::new
    );

    @Override
    public Type<DeleteCustomTemplatePacket> type() {
        return TYPE;
    }
}
