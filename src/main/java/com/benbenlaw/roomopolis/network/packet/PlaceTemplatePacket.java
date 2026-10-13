package com.benbenlaw.roomopolis.network.packet;

import com.benbenlaw.Roomopolis;
import com.benbenlaw.roomopolis.item.PlacerItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadHandler;

public record PlaceTemplatePacket(BlockPos clickedPos, Direction face, Direction horizontal, int rotationSteps, BlockPos nudge) implements CustomPacketPayload {

    private static final double MAX_ANCHOR_DISTANCE_SQ = 64.0 * 64.0;

    public static final Type<PlaceTemplatePacket> TYPE = new Type<>(Roomopolis.identifier("place_template"));

    public static final IPayloadHandler<PlaceTemplatePacket> HANDLER = (packet, context) -> {

        if (!(context.player() instanceof ServerPlayer player)) return;

        ItemStack stack = player.getItemInHand(InteractionHand.MAIN_HAND);
        if (!(stack.getItem() instanceof PlacerItem placer)) return;
        if (!packet.horizontal().getAxis().isHorizontal()) return;
        if (player.distanceToSqr(packet.clickedPos().getCenter()) > MAX_ANCHOR_DISTANCE_SQ) return;
        if (!player.level().isLoaded(packet.clickedPos())) return;

        boolean placed = placer.tryPlace(player, player.level(), stack, packet);
        PacketDistributor.sendToPlayer(player, new PlacementResultPacket(placed));
    };

    public static final StreamCodec<RegistryFriendlyByteBuf, PlaceTemplatePacket> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, PlaceTemplatePacket::clickedPos,
            Direction.STREAM_CODEC, PlaceTemplatePacket::face,
            Direction.STREAM_CODEC, PlaceTemplatePacket::horizontal,
            ByteBufCodecs.VAR_INT, PlaceTemplatePacket::rotationSteps,
            BlockPos.STREAM_CODEC, PlaceTemplatePacket::nudge,
            PlaceTemplatePacket::new
    );

    @Override
    public Type<PlaceTemplatePacket> type() {
        return TYPE;
    }
}
