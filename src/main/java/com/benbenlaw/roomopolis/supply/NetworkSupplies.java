package com.benbenlaw.roomopolis.supply;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

public class NetworkSupplies {

    private static final List<NetworkSupply> SUPPLIES = new ArrayList<>();

    public static void register(NetworkSupply supply) {
        SUPPLIES.add(supply);
    }

    public static boolean any() {
        return !SUPPLIES.isEmpty();
    }

    public static NetworkSupply linked(ItemStack placer) {
        for (NetworkSupply supply : SUPPLIES) {
            if (supply.isLinked(placer)) return supply;
        }
        return null;
    }

    public static NetworkSupply online(ServerPlayer player, ItemStack placer) {
        NetworkSupply supply = linked(placer);
        return supply != null && supply.isOnline(player, placer) ? supply : null;
    }

    public static boolean isLinkBlock(Level level, BlockPos pos) {
        for (NetworkSupply supply : SUPPLIES) {
            if (supply.isLinkBlock(level, pos)) return true;
        }
        return false;
    }

    public static void appendTooltip(ItemStack placer, List<Component> lines, boolean showHint) {

        NetworkSupply supply = linked(placer);

        if (supply != null) {
            GlobalPos pos = supply.linkedPos(placer);
            lines.add(Component.translatable("tooltip.rooms.network.linked", supply.displayName()).withStyle(ChatFormatting.AQUA));
            lines.add(Component.literal(pos.dimension().identifier().toString()).withStyle(ChatFormatting.GREEN));
            lines.add(Component.literal(" [" + pos.pos().getX() + ", " + pos.pos().getY() + ", " + pos.pos().getZ() + "]").withStyle(ChatFormatting.GREEN));

        } else if (showHint && any()) {
            lines.add(Component.translatable("tooltip.rooms.network.unlinked").withStyle(ChatFormatting.AQUA));
        }
    }
}
