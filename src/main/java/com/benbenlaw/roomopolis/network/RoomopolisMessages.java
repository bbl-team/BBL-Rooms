package com.benbenlaw.roomopolis.network;

import com.benbenlaw.Roomopolis;
import com.benbenlaw.roomopolis.network.packet.*;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public class RoomopolisMessages {

    public static void registerNetworking(final RegisterPayloadHandlersEvent event) {
        final PayloadRegistrar registrar = event.registrar(Roomopolis.MOD_ID);

        //Server -> Client
        registrar.playToClient(GetStructureSizePacket.TYPE, GetStructureSizePacket.STREAM_CODEC, GetStructureSizePacket.HANDLER);
        registrar.playToClient(GetStructurePalettePacket.TYPE, GetStructurePalettePacket.STREAM_CODEC, GetStructurePalettePacket.HANDLER);
        registrar.playToClient(StructureTemplatePacket.TYPE, StructureTemplatePacket.STREAM_CODEC, StructureTemplatePacket.HANDLER);
        registrar.playToClient(TemplateDefinitionPacket.TYPE, TemplateDefinitionPacket.STREAM_CODEC, TemplateDefinitionPacket.HANDLER);
        registrar.playToClient(SyncResolvedPalettePacket.TYPE, SyncResolvedPalettePacket.STREAM_CODEC, SyncResolvedPalettePacket.HANDLER);
        registrar.playToClient(NetworkCountsPacket.TYPE, NetworkCountsPacket.STREAM_CODEC, NetworkCountsPacket.HANDLER);
        registrar.playToClient(CustomTemplatesPacket.TYPE, CustomTemplatesPacket.STREAM_CODEC, CustomTemplatesPacket.HANDLER);
        registrar.playToClient(GlobalTemplatesPacket.TYPE, GlobalTemplatesPacket.STREAM_CODEC, GlobalTemplatesPacket.HANDLER);
        registrar.playToClient(PlacementResultPacket.TYPE, PlacementResultPacket.STREAM_CODEC, PlacementResultPacket.HANDLER);

        //Client -> Server
        registrar.playToServer(SyncPlacerStack.TYPE, SyncPlacerStack.STREAM_CODEC, SyncPlacerStack.HANDLER);
        registrar.playToServer(RequestTemplateSyncPacket.TYPE, RequestTemplateSyncPacket.STREAM_CODEC, RequestTemplateSyncPacket.HANDLER);
        registrar.playToServer(PlaceTemplatePacket.TYPE, PlaceTemplatePacket.STREAM_CODEC, PlaceTemplatePacket.HANDLER);
        registrar.playToServer(RequestNetworkCountsPacket.TYPE, RequestNetworkCountsPacket.STREAM_CODEC, RequestNetworkCountsPacket.HANDLER);
        registrar.playToServer(CreateTemplatePacket.TYPE, CreateTemplatePacket.STREAM_CODEC, CreateTemplatePacket.HANDLER);
        registrar.playToServer(DeleteCustomTemplatePacket.TYPE, DeleteCustomTemplatePacket.STREAM_CODEC, DeleteCustomTemplatePacket.HANDLER);
        registrar.playToServer(ShareTemplatePacket.TYPE, ShareTemplatePacket.STREAM_CODEC, ShareTemplatePacket.HANDLER);
        registrar.playToServer(DeleteGlobalTemplatePacket.TYPE, DeleteGlobalTemplatePacket.STREAM_CODEC, DeleteGlobalTemplatePacket.HANDLER);
        registrar.playToServer(SyncFullPalette.TYPE, SyncFullPalette.STREAM_CODEC, SyncFullPalette.HANDLER);
        registrar.playToServer(SyncPaletteSelection.TYPE, SyncPaletteSelection.STREAM_CODEC, SyncPaletteSelection.HANDLER);
    }
}
