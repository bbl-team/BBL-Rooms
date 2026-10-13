package com.benbenlaw.roomopolis.screen;

import com.benbenlaw.roomopolis.loader.SavedTemplates;
import com.benbenlaw.roomopolis.loader.TemplateData;
import com.benbenlaw.roomopolis.network.packet.SyncFullPalette;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.HashMap;
import java.util.Map;

public record PaletteVariant(Component name, Identifier previewKey, Map<Block, Block> palette, SavedTemplates.Entry shareable) {

    public void apply(Identifier definitionId) {

        var player = Minecraft.getInstance().player;
        if (player == null) return;

        TemplateData.clearPalette(player.getUUID(), definitionId);
        palette.forEach((from, to) -> TemplateData.setPaletteMapping(player.getUUID(), definitionId, from, to));
        ClientPacketDistributor.sendToServer(new SyncFullPalette(definitionId, new HashMap<>(palette)));
    }
}
