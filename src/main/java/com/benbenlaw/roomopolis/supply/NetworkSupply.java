package com.benbenlaw.roomopolis.supply;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public interface NetworkSupply {

    String displayName();

    GlobalPos linkedPos(ItemStack placer);

    boolean isLinkBlock(Level level, BlockPos pos);

    boolean isOnline(ServerPlayer player, ItemStack placer);

    long count(ServerPlayer player, ItemStack placer, Item item);

    long extract(ServerPlayer player, ItemStack placer, Item item, long amount);

    default boolean isLinked(ItemStack placer) {
        return linkedPos(placer) != null;
    }
}
