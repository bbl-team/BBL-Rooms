package com.benbenlaw.roomopolis.network.packet;

import com.benbenlaw.Roomopolis;
import com.benbenlaw.roomopolis.loader.TemplateData;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.network.handling.IPayloadHandler;

import java.util.HashMap;
import java.util.Map;

public record SyncFullPalette(Identifier templateId, Map<Block, Block> palette) implements CustomPacketPayload {

    public static final Type<SyncFullPalette> TYPE = new Type<>(Roomopolis.identifier("sync_full_palette"));

    public static final IPayloadHandler<SyncFullPalette> HANDLER = (packet, context) -> {

        TemplateData.clearPalette(context.player().getUUID(), packet.templateId());
        packet.palette().forEach((from, to) ->
                TemplateData.setPaletteMapping(context.player().getUUID(), packet.templateId(), from, to));
    };

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncFullPalette> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, SyncFullPalette::templateId,
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.registry(Registries.BLOCK), ByteBufCodecs.registry(Registries.BLOCK)), SyncFullPalette::palette,
            SyncFullPalette::new
    );

    @Override
    public Type<SyncFullPalette> type() {
        return TYPE;
    }
}
