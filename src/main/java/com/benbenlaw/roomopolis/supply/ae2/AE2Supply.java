package com.benbenlaw.roomopolis.supply.ae2;

import appeng.api.config.Actionable;
import appeng.api.features.GridLinkables;
import appeng.api.features.IGridLinkableHandler;
import appeng.api.ids.AEComponents;
import appeng.api.implementations.blockentities.IWirelessAccessPoint;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import com.benbenlaw.roomopolis.item.PlacerItem;
import com.benbenlaw.roomopolis.item.RoomopolisItems;
import com.benbenlaw.roomopolis.supply.NetworkSupplies;
import com.benbenlaw.roomopolis.supply.NetworkSupply;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class AE2Supply implements NetworkSupply {

    public static void register() {
        GridLinkables.register(RoomopolisItems.PLACER.get(), new LinkableHandler());
        NetworkSupplies.register(new AE2Supply());
    }

    private static class LinkableHandler implements IGridLinkableHandler {

        @Override
        public boolean canLink(ItemStack stack) {
            return stack.getItem() instanceof PlacerItem;
        }

        @Override
        public void link(ItemStack stack, GlobalPos pos) {
            stack.set(AEComponents.WIRELESS_LINK_TARGET, pos);
        }

        @Override
        public void unlink(ItemStack stack) {
            stack.remove(AEComponents.WIRELESS_LINK_TARGET);
        }
    }

    @Override
    public String displayName() {
        return "AE2";
    }

    @Override
    public GlobalPos linkedPos(ItemStack placer) {
        return placer.get(AEComponents.WIRELESS_LINK_TARGET);
    }

    @Override
    public boolean isLinkBlock(Level level, BlockPos pos) {
        return false;
    }

    private static IGrid grid(ServerPlayer player, ItemStack placer) {

        GlobalPos pos = placer.get(AEComponents.WIRELESS_LINK_TARGET);
        if (pos == null) return null;

        MinecraftServer server = player.level().getServer();
        ServerLevel level = server.getLevel(pos.dimension());
        if (level == null || !level.isLoaded(pos.pos())) return null;

        if (!(level.getBlockEntity(pos.pos()) instanceof IWirelessAccessPoint accessPoint)) return null;
        return accessPoint.getGrid();
    }

    @Override
    public boolean isOnline(ServerPlayer player, ItemStack placer) {
        return grid(player, placer) != null;
    }

    @Override
    public long count(ServerPlayer player, ItemStack placer, Item item) {

        IGrid grid = grid(player, placer);
        AEItemKey key = AEItemKey.of(item);
        if (grid == null || key == null) return 0;

        return grid.getStorageService().getCachedInventory().get(key);
    }

    @Override
    public long extract(ServerPlayer player, ItemStack placer, Item item, long amount) {

        IGrid grid = grid(player, placer);
        AEItemKey key = AEItemKey.of(item);
        if (grid == null || key == null) return 0;

        return grid.getStorageService().getInventory().extract(key, amount, Actionable.MODULATE, IActionSource.ofPlayer(player));
    }
}
