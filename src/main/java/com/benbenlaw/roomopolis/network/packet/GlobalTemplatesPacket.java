package com.benbenlaw.roomopolis.network.packet;

import com.benbenlaw.Roomopolis;
import com.benbenlaw.roomopolis.event.client.ClientGlobalTemplates;
import com.benbenlaw.roomopolis.loader.GlobalTemplate;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadHandler;

import java.util.List;

public record GlobalTemplatesPacket(List<GlobalTemplate> templates) implements CustomPacketPayload {

    public static final Type<GlobalTemplatesPacket> TYPE = new Type<>(Roomopolis.identifier("global_templates"));

    public static final IPayloadHandler<GlobalTemplatesPacket> HANDLER = (packet, context) -> ClientGlobalTemplates.set(packet.templates());

    public static final StreamCodec<RegistryFriendlyByteBuf, GlobalTemplatesPacket> STREAM_CODEC = StreamCodec.composite(
            GlobalTemplate.LIST_CODEC, GlobalTemplatesPacket::templates,
            GlobalTemplatesPacket::new
    );

    @Override
    public Type<GlobalTemplatesPacket> type() {
        return TYPE;
    }
}
