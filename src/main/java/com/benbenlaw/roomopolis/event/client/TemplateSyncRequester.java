package com.benbenlaw.roomopolis.event.client;

import com.benbenlaw.roomopolis.item.FakeStructureTemplateManager;
import com.benbenlaw.roomopolis.loader.TemplateData;
import com.benbenlaw.roomopolis.network.packet.RequestTemplateSyncPacket;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public class TemplateSyncRequester {

    private static final long COOLDOWN_MS = 5000;
    private static long lastRequest = 0;

    public static boolean isMissingData() {
        return FakeStructureTemplateManager.INSTANCE.templates.isEmpty()
                || FakeStructureTemplateManager.INSTANCE.templates.size() < TemplateData.getAllTemplates().size();
    }

    public static void requestIfMissing() {
        if (Minecraft.getInstance().getConnection() == null || !isMissingData()) return;

        long now = System.currentTimeMillis();
        if (now - lastRequest < COOLDOWN_MS) return;

        lastRequest = now;
        ClientPacketDistributor.sendToServer(new RequestTemplateSyncPacket());
    }
}
