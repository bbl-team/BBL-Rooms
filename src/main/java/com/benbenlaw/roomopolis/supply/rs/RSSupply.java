package com.benbenlaw.roomopolis.supply.rs;

import com.benbenlaw.roomopolis.item.PlacerItem;
import com.benbenlaw.roomopolis.supply.NetworkSupplies;
import com.benbenlaw.roomopolis.supply.NetworkSupply;
import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.common.api.support.network.InWorldNetworkNodeContainer;
import com.refinedmods.refinedstorage.common.api.support.network.NetworkNodeContainerProvider;
import com.refinedmods.refinedstorage.common.content.DataComponents;
import com.refinedmods.refinedstorage.common.controller.AbstractControllerBlock;
import com.refinedmods.refinedstorage.common.support.network.item.NetworkItemHelperImpl;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import com.refinedmods.refinedstorage.neoforge.api.RefinedStorageNeoForgeApi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public class RSSupply implements NetworkSupply {

    private static final NetworkItemHelperImpl HELPER = new NetworkItemHelperImpl();

    public static void register() {
        NetworkSupplies.register(new RSSupply());
        NeoForge.EVENT_BUS.addListener(RSSupply::onRightClickBlock);
    }

    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {

        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();

        if (!(stack.getItem() instanceof PlacerItem)) return;
        if (!(event.getLevel().getBlockState(event.getHitVec().getBlockPos()).getBlock() instanceof AbstractControllerBlock<?>)) return;
        if (player.level().isClientSide()) return;

        InteractionResult result = HELPER.bind(new UseOnContext(player, event.getHand(), event.getHitVec()));

        if (result != InteractionResult.PASS) {
            event.setCanceled(true);
            event.setCancellationResult(result);
        }
    }

    @Override
    public String displayName() {
        return "Refined Storage";
    }

    @Override
    public GlobalPos linkedPos(ItemStack placer) {
        return placer.get(DataComponents.INSTANCE.getNetworkLocation());
    }

    @Override
    public boolean isLinkBlock(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof AbstractControllerBlock<?>;
    }

    private static Network network(ServerPlayer player, ItemStack placer) {

        GlobalPos pos = placer.get(DataComponents.INSTANCE.getNetworkLocation());
        if (pos == null) return null;

        MinecraftServer server = player.level().getServer();
        ServerLevel level = server.getLevel(pos.dimension());
        if (level == null || !level.isLoaded(pos.pos())) return null;

        BlockEntity blockEntity = level.getBlockEntity(pos.pos());
        if (blockEntity == null) return null;

        NetworkNodeContainerProvider provider = RefinedStorageNeoForgeApi.INSTANCE
                .getNetworkNodeContainerProviderCapability()
                .getCapability(level, pos.pos(), blockEntity.getBlockState(), blockEntity, null);
        if (provider == null) return null;

        for (InWorldNetworkNodeContainer container : provider.getContainers()) {
            Network network = container.getNode().getNetwork();
            if (network != null) return network;
        }
        return null;
    }

    private static StorageNetworkComponent storage(ServerPlayer player, ItemStack placer) {
        Network network = network(player, placer);
        return network == null ? null : network.getComponent(StorageNetworkComponent.class);
    }

    @Override
    public boolean isOnline(ServerPlayer player, ItemStack placer) {
        return storage(player, placer) != null;
    }

    @Override
    public long count(ServerPlayer player, ItemStack placer, Item item) {

        StorageNetworkComponent storage = storage(player, placer);
        if (storage == null) return 0;

        return storage.get(ItemResource.ofItemStack(new ItemStack(item)));
    }

    @Override
    public long extract(ServerPlayer player, ItemStack placer, Item item, long amount) {

        StorageNetworkComponent storage = storage(player, placer);
        if (storage == null) return 0;

        ItemResource resource = ItemResource.ofItemStack(new ItemStack(item));
        long available = storage.extract(resource, amount, Action.SIMULATE, Actor.EMPTY);
        if (available <= 0) return 0;

        return storage.extract(resource, available, Action.EXECUTE, Actor.EMPTY);
    }
}
