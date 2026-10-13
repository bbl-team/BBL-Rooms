package com.benbenlaw.roomopolis.network.packet;

import com.benbenlaw.Roomopolis;
import com.benbenlaw.roomopolis.event.client.PlacerAnchorState;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadHandler;

public record PlacementResultPacket(boolean placed) implements CustomPacketPayload {

    public static final Type<PlacementResultPacket> TYPE = new Type<>(Roomopolis.identifier("placement_result"));

    public static final IPayloadHandler<PlacementResultPacket> HANDLER = (packet, context) -> {
        if (packet.placed()) {
            PlacerAnchorState.clear();
        }
    };

    public static final StreamCodec<RegistryFriendlyByteBuf, PlacementResultPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, PlacementResultPacket::placed,
            PlacementResultPacket::new
    );

    @Override
    public Type<PlacementResultPacket> type() {
        return TYPE;
    }
}
