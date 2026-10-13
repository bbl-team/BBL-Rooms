package com.benbenlaw.roomopolis.event.client;

import com.benbenlaw.roomopolis.network.packet.RequestNetworkCountsPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.HashMap;
import java.util.Map;

public class ClientNetworkCounts {

    private static Map<Block, Long> counts = new HashMap<>();
    private static String network = "";
    private static boolean online = false;

    public static void set(Map<Block, Long> updated, String networkName, boolean isOnline) {
        counts = new HashMap<>(updated);
        network = networkName;
        online = isOnline;
    }

    public static long get(Block block) {
        return online ? counts.getOrDefault(block, 0L) : 0L;
    }

    public static String network() {
        return network;
    }

    public static boolean isOnline() {
        return online;
    }

    public static void request(Identifier definitionId) {
        if (Minecraft.getInstance().getConnection() != null) {
            ClientPacketDistributor.sendToServer(new RequestNetworkCountsPacket(definitionId));
        }
    }
}
