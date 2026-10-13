package com.benbenlaw.roomopolis.supply;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.List;

public class PlacerSupply {

    public static long networkCount(ServerPlayer player, ItemStack placer, Item item) {
        NetworkSupply supply = NetworkSupplies.online(player, placer);
        return supply == null || item == null ? 0 : supply.count(player, placer, item);
    }

    public static long countBlock(ServerPlayer player, ItemStack placer, Block block) {

        long total = 0;
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (stack.getItem() instanceof BlockItem blockItem && blockItem.getBlock() == block) {
                total += stack.getCount();
            }
        }

        return total + networkCount(player, placer, block.asItem());
    }

    public static void takeBlock(ServerPlayer player, ItemStack placer, Block block, int amount) {

        int remaining = amount;
        List<ItemStack> items = player.getInventory().getNonEquipmentItems();

        for (int i = 0; i < items.size() && remaining > 0; i++) {
            ItemStack stack = items.get(i);

            if (stack.getItem() instanceof BlockItem blockItem && blockItem.getBlock() == block) {
                int taken = Math.min(remaining, stack.getCount());
                stack.shrink(taken);
                remaining -= taken;
            }
        }

        extractFromNetwork(player, placer, block.asItem(), remaining);
    }

    public static long countItem(ServerPlayer player, ItemStack placer, ItemStack required) {

        long total = 0;
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (ItemStack.isSameItem(stack, required)) {
                total += stack.getCount();
            }
        }

        return total + networkCount(player, placer, required.getItem());
    }

    public static void takeItem(ServerPlayer player, ItemStack placer, ItemStack required) {

        int remaining = required.getCount();

        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (remaining <= 0) break;

            if (ItemStack.isSameItem(stack, required)) {
                int taken = Math.min(remaining, stack.getCount());
                stack.shrink(taken);
                remaining -= taken;
            }
        }

        extractFromNetwork(player, placer, required.getItem(), remaining);
    }

    private static void extractFromNetwork(ServerPlayer player, ItemStack placer, Item item, int amount) {
        if (amount <= 0 || item == null) return;

        NetworkSupply supply = NetworkSupplies.online(player, placer);
        if (supply != null) {
            supply.extract(player, placer, item, amount);
        }
    }
}
