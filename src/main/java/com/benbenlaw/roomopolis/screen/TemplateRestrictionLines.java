package com.benbenlaw.roomopolis.screen;

import com.benbenlaw.roomopolis.loader.TemplateDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

public class TemplateRestrictionLines {

    public record Line(Component text, boolean violated) {}

    public static List<Line> build(TemplateDefinition definition, BlockPos targetPos, Direction targetFace, BlockState targetState) {

        List<Line> lines = new ArrayList<>();
        boolean hasTarget = targetPos != null && targetFace != null && targetState != null;

        if (!definition.blockTarget().matches(Blocks.AIR.defaultBlockState())) {
            boolean violated = hasTarget && !definition.blockTarget().matches(targetState);
            lines.add(new Line(Component.translatable("tooltip.rooms.template.block")
                    .append(": ").append(definition.blockTarget().getDisplayName()), violated));
        }

        if (definition.placement().topOnlyPlacement()) {
            lines.add(new Line(Component.translatable("tooltip.rooms.template.top_only"), hasTarget && targetFace != Direction.UP));
        }

        if (definition.placement().sideOnlyPlacement()) {
            lines.add(new Line(Component.translatable("tooltip.rooms.template.side_only"), hasTarget && targetFace.getAxis().isVertical()));
        }

        int maxHeight = definition.placement().maxHeight();
        if (maxHeight > 0 && maxHeight < 256) {
            lines.add(new Line(Component.translatable("tooltip.rooms.template.max_height", maxHeight), hasTarget && targetPos.getY() >= maxHeight));
        }

        if (definition.restrictions().itemRequiredAndConsumed().isPresent()) {
            lines.add(new Line(Component.translatable("tooltip.rooms.template.needs_item_consumed",
                    definition.restrictions().itemRequiredAndConsumed().get().create().getDisplayName()), false));
        }

        if (definition.restrictions().blocksRequired()) {
            lines.add(new Line(Component.translatable("tooltip.rooms.template.blocks_required"), false));
        }

        if (definition.restrictions().overrideExistingBlocks()) {
            lines.add(new Line(Component.translatable("tooltip.rooms.template.override_existing"), false));
        } else {
            lines.add(new Line(Component.translatable("tooltip.rooms.template.needs_clear_area"), false));
        }

        if (definition.door().isValid()) lines.add(new Line(Component.translatable("tooltip.rooms.template.door"), false));
        if (definition.restrictions().replaceWaterLoggedBlocks()) lines.add(new Line(Component.translatable("tooltip.rooms.template.un_waterlog"), false));

        return lines;
    }
}
