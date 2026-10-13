package com.benbenlaw.roomopolis.network.packet;

import com.benbenlaw.Roomopolis;
import com.benbenlaw.roomopolis.item.PlacerItem;
import com.benbenlaw.roomopolis.loader.TemplateData;
import com.benbenlaw.roomopolis.loader.TemplateDefinition;
import com.benbenlaw.roomopolis.supply.NetworkSupplies;
import com.benbenlaw.roomopolis.supply.NetworkSupply;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadHandler;

import java.util.HashMap;
import java.util.Map;

public record RequestNetworkCountsPacket(Identifier definitionId) implements CustomPacketPayload {

    public static final Type<RequestNetworkCountsPacket> TYPE = new Type<>(Roomopolis.identifier("request_network_counts"));

    public static final IPayloadHandler<RequestNetworkCountsPacket> HANDLER = (packet, context) -> {

        if (!(context.player() instanceof ServerPlayer player)) return;

        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof PlacerItem placer)) return;

        NetworkSupply linked = NetworkSupplies.linked(stack);
        if (linked == null) {
            PacketDistributor.sendToPlayer(player, new NetworkCountsPacket(Map.of(), "", false));
            return;
        }

        boolean online = linked.isOnline(player, stack);
        Map<Block, Long> counts = new HashMap<>();

        TemplateDefinition definition = TemplateData.getTemplateDefinition(packet.definitionId());
        if (online && definition != null) {
            for (Block block : placer.getRequiredBlocks(player, player.level(), definition, packet.definitionId()).keySet()) {
                counts.put(block, linked.count(player, stack, block.asItem()));
            }
        }

        PacketDistributor.sendToPlayer(player, new NetworkCountsPacket(counts, linked.displayName(), online));
    };

    public static final StreamCodec<RegistryFriendlyByteBuf, RequestNetworkCountsPacket> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, RequestNetworkCountsPacket::definitionId,
            RequestNetworkCountsPacket::new
    );

    @Override
    public Type<RequestNetworkCountsPacket> type() {
        return TYPE;
    }
}
