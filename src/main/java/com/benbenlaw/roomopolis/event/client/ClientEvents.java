package com.benbenlaw.roomopolis.event.client;

import com.benbenlaw.Roomopolis;
import com.benbenlaw.roomopolis.compoment.RoomsDataComponents;
import com.benbenlaw.roomopolis.item.PlacerItem;
import com.benbenlaw.roomopolis.loader.TemplateData;
import com.benbenlaw.roomopolis.loader.TemplateDefinition;
import com.benbenlaw.roomopolis.screen.CreateTemplateScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

@EventBusSubscriber(modid = Roomopolis.MOD_ID, value = Dist.CLIENT)
public class ClientEvents {

    private static final int ACTION_COOLDOWN_TICKS = 10;
    private static long lastActionTick = -ACTION_COOLDOWN_TICKS;

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent.AfterOpaqueBlocks event) {
        SelectionBoxRenderer.render(event);
        PlacerPreviewRenderer.onRenderLevel(event);
    }

    @SubscribeEvent
    public static void onSubmitGeometry(SubmitCustomGeometryEvent event) {
        GhostBlockEntityRenderer.submit(event);
    }

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        for (var key : PlacerKeys.ALL) {
            event.register(key);
        }
    }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, Roomopolis.identifier("placer_hud"), PlacerHud::render);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        if (player == null) {
            PlacerAnchorState.clear();
            return;
        }

        if (PlacerSelectionState.isActive() && !(player.getMainHandItem().getItem() instanceof PlacerItem)) {
            PlacerSelectionState.cancel();
        }

        if (!PlacerAnchorState.isAnchored()) return;

        ItemStack held = player.getMainHandItem();
        Identifier id = held.get(RoomsDataComponents.TEMPLATE_ID);

        if (!(held.getItem() instanceof PlacerItem) || id == null || !id.equals(PlacerAnchorState.definitionId())) {
            PlacerAnchorState.clear();
            return;
        }

        if (mc.screen != null) return;

        Direction facing = player.getDirection();

        while (PlacerKeys.NUDGE_FORWARD.consumeClick()) PlacerAnchorState.nudge(facing);
        while (PlacerKeys.NUDGE_BACK.consumeClick()) PlacerAnchorState.nudge(facing.getOpposite());
        while (PlacerKeys.NUDGE_LEFT.consumeClick()) PlacerAnchorState.nudge(facing.getCounterClockWise());
        while (PlacerKeys.NUDGE_RIGHT.consumeClick()) PlacerAnchorState.nudge(facing.getClockWise());
        while (PlacerKeys.NUDGE_UP.consumeClick()) PlacerAnchorState.nudge(Direction.UP);
        while (PlacerKeys.NUDGE_DOWN.consumeClick()) PlacerAnchorState.nudge(Direction.DOWN);
        while (PlacerKeys.ROTATE_CLOCKWISE.consumeClick()) PlacerAnchorState.rotate(1);
        while (PlacerKeys.ROTATE_COUNTER_CLOCKWISE.consumeClick()) PlacerAnchorState.rotate(-1);
        while (PlacerKeys.RESET.consumeClick()) PlacerAnchorState.resetAdjustments();
    }

    @SubscribeEvent
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;

        if (player == null || mc.level == null || event.getHand() != InteractionHand.MAIN_HAND) return;

        ItemStack held = player.getMainHandItem();
        if (!(held.getItem() instanceof PlacerItem)) return;
        if (player.isShiftKeyDown()) return;

        if (event.isUseItem()) {
            event.setCanceled(true);
            event.setSwingHand(false);
            handleUse(mc, player, held);

        } else if (event.isAttack() && PlacerSelectionState.isActive()) {
            event.setCanceled(true);
            event.setSwingHand(false);
            PlacerSelectionState.cancel();
            player.sendOverlayMessage(Component.translatable("message.rooms.create.cancelled").withStyle(ChatFormatting.YELLOW));

        } else if (event.isAttack() && PlacerAnchorState.isAnchored()) {
            event.setCanceled(true);
            event.setSwingHand(false);
            PlacerAnchorState.clear();
            player.sendOverlayMessage(Component.translatable("message.rooms.placer.anchor_cleared").withStyle(ChatFormatting.YELLOW));
        }
    }

    private static void handleUse(Minecraft mc, LocalPlayer player, ItemStack held) {

        long now = mc.level.getGameTime();
        if (now - lastActionTick < ACTION_COOLDOWN_TICKS) return;

        if (PlacerSelectionState.isActive()) {
            handleSelectionClick(mc, player, now);
            return;
        }

        Identifier id = held.get(RoomsDataComponents.TEMPLATE_ID);
        TemplateDefinition definition = id == null ? null : TemplateData.getTemplateDefinition(id);

        if (definition == null) {
            player.sendOverlayMessage(Component.translatable("tooltip.rooms.missing_template").withStyle(ChatFormatting.RED));
            lastActionTick = now;
            return;
        }

        if (PlacerAnchorState.isAnchored()) {
            lastActionTick = now;
            ClientPacketDistributor.sendToServer(PlacerAnchorState.toPacket());
            return;
        }

        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;

        lastActionTick = now;

        if (!PlacerPreviewRenderer.canPreviewPlace(definition, player, hit.getBlockPos(), hit.getDirection())) {
            player.sendOverlayMessage(Component.translatable("item.key.invalid_placement").withStyle(ChatFormatting.RED));
            return;
        }

        PlacerAnchorState.anchor(id, hit.getBlockPos(), hit.getDirection(), player.getDirection());
    }

    private static void handleSelectionClick(Minecraft mc, LocalPlayer player, long now) {

        BlockPos target = SelectionBoxRenderer.lookedAtBlock();
        if (target == null) return;

        lastActionTick = now;

        boolean complete = PlacerSelectionState.setCorner(target);

        if (complete) {
            mc.setScreen(new CreateTemplateScreen(PlacerSelectionState.first(), PlacerSelectionState.second()));
        } else {
            player.sendOverlayMessage(Component.translatable("message.rooms.create.first_set").withStyle(ChatFormatting.GREEN));
        }
    }
}
