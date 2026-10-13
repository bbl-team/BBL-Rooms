package com.benbenlaw.roomopolis.network.packet;

import com.benbenlaw.Roomopolis;
import com.benbenlaw.roomopolis.event.client.ClientCustomTemplates;
import com.benbenlaw.roomopolis.loader.CustomTemplate;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadHandler;

import java.util.List;

public record CustomTemplatesPacket(List<CustomTemplate> templates) implements CustomPacketPayload {

    public static final Type<CustomTemplatesPacket> TYPE = new Type<>(Roomopolis.identifier("custom_templates"));

    public static final IPayloadHandler<CustomTemplatesPacket> HANDLER = (packet, context) -> ClientCustomTemplates.set(packet.templates());

    public static final StreamCodec<RegistryFriendlyByteBuf, CustomTemplatesPacket> STREAM_CODEC = StreamCodec.composite(
            CustomTemplate.LIST_CODEC, CustomTemplatesPacket::templates,
            CustomTemplatesPacket::new
    );

    @Override
    public Type<CustomTemplatesPacket> type() {
        return TYPE;
    }
}
