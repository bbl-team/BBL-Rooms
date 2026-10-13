package com.benbenlaw.roomopolis.network.packet;

import com.benbenlaw.Roomopolis;
import com.benbenlaw.roomopolis.event.client.ClientNetworkCounts;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.network.handling.IPayloadHandler;

import java.util.HashMap;
import java.util.Map;

public record NetworkCountsPacket(Map<Block, Long> counts, String network, boolean online) implements CustomPacketPayload {

    public static final Type<NetworkCountsPacket> TYPE = new Type<>(Roomopolis.identifier("network_counts"));

    public static final IPayloadHandler<NetworkCountsPacket> HANDLER = (packet, context) ->
            ClientNetworkCounts.set(packet.counts(), packet.network(), packet.online());

    public static final StreamCodec<RegistryFriendlyByteBuf, NetworkCountsPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.registry(Registries.BLOCK), ByteBufCodecs.VAR_LONG), NetworkCountsPacket::counts,
            ByteBufCodecs.STRING_UTF8, NetworkCountsPacket::network,
            ByteBufCodecs.BOOL, NetworkCountsPacket::online,
            NetworkCountsPacket::new
    );

    @Override
    public Type<NetworkCountsPacket> type() {
        return TYPE;
    }
}
