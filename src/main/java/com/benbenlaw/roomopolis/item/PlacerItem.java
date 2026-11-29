package com.benbenlaw.roomopolis.item;

import com.benbenlaw.roomopolis.compoment.RoomsDataComponents;
import com.benbenlaw.roomopolis.loader.CustomTemplate;
import com.benbenlaw.roomopolis.loader.CustomTemplateStore;
import com.benbenlaw.roomopolis.loader.TemplateData;
import com.benbenlaw.roomopolis.loader.TemplateDefinition;
import com.benbenlaw.roomopolis.loader.options.BlockTarget;
import com.benbenlaw.roomopolis.screen.ClientScreens;
import com.benbenlaw.roomopolis.util.BlockStateUtil;
import com.benbenlaw.roomopolis.util.BuildOverlap;
import com.benbenlaw.roomopolis.util.KeepBlocksProcessor;
import com.benbenlaw.roomopolis.network.packet.PlaceTemplatePacket;
import com.benbenlaw.roomopolis.supply.NetworkSupplies;
import com.benbenlaw.roomopolis.supply.PlacerSupply;
import com.benbenlaw.roomopolis.util.PlacementCalc;
import com.benbenlaw.roomopolis.util.RoomopolisTags;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

public class PlacerItem extends Item {

    public PlacerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide()) {
            return InteractionResult.PASS;
        }

        if (!player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        ClientScreens.openPlacerScreen();
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {

        Player player = context.getPlayer();
        if (player == null) return InteractionResult.FAIL;

        if (player.isShiftKeyDown() && context.getLevel().isClientSide()
                && !NetworkSupplies.isLinkBlock(context.getLevel(), context.getClickedPos())) {
            ClientScreens.openPlacerScreen();
        }

        return InteractionResult.PASS;
    }

    public boolean tryPlace(ServerPlayer player, Level level, ItemStack stack, PlaceTemplatePacket packet) {

        Identifier definitionId = stack.get(RoomsDataComponents.TEMPLATE_ID);
        TemplateDefinition definition = getDefinition(stack);

        if (definition == null) {
            player.sendOverlayMessage(Component.translatable("tooltip.rooms.missing_template").withStyle(ChatFormatting.RED));
            return false;
        }

        BlockPos pos = packet.clickedPos();
        BlockState state = level.getBlockState(pos);
        Direction face = packet.face();

        BlockTarget target = definition.blockTarget();
        if (target != null && !(target instanceof BlockTarget.Any) && !target.matches(state)) {

            player.sendOverlayMessage(Component.translatable("item.key.requires_key_block").withStyle(ChatFormatting.RED));
            return false;
        }

        if (definition.placement().maxHeight() > 0 && pos.getY() >= definition.placement().maxHeight()) {

            player.sendOverlayMessage(Component.translatable("item.key.too_high", definition.placement().maxHeight()).withStyle(ChatFormatting.RED));
            return false;
        }

        if (definition.placement().topOnlyPlacement() && face != Direction.UP) {

            player.sendOverlayMessage(Component.translatable("item.key.top_only").withStyle(ChatFormatting.RED));
            return false;
        }

        if (definition.placement().sideOnlyPlacement() && face.getAxis().isVertical()) {

            player.sendOverlayMessage(Component.translatable("item.key.side_only").withStyle(ChatFormatting.RED));
            return false;
        }

        if (definition.restrictions().itemRequiredAndConsumed().isPresent()) {

            ItemStack required = definition.restrictions().itemRequiredAndConsumed().get().create();
            boolean found = PlacerSupply.countItem(player, stack, required) >= required.getCount();

            if (!found) {
                player.sendOverlayMessage(Component.translatable("item.key.requires_item", required.getDisplayName()).withStyle(ChatFormatting.RED));
                return false;
            }
        }

        StructureTemplateManager manager = Objects.requireNonNull(level.getServer()).getStructureManager();
        Optional<StructureTemplate> optional = manager.get(definition.templateId());
        if (optional.isEmpty()) return false;

        BlockPos nudge = PlacementCalc.clampNudge(packet.nudge());
        StructureTemplate template = optional.get();
        if (template.palettes.isEmpty()) return false;

        PlacementCalc.Result placement = PlacementCalc.compute(level, definition, template.getSize(), pos, face,
                packet.horizontal(), packet.rotationSteps(), nudge);

        BuildOverlap overlap = BuildOverlap.find(level, template.palettes.getFirst().blocks(), placement,
                TemplateData.getActivePalette(player.getUUID(), definitionId), definition.restrictions().overrideExistingBlocks());

        // Counted before placing, as blocks already in the world are not paid for
        Map<Block, Integer> required = getRequiredBlocks(player, level, definition, definitionId, info -> overlap.kept().contains(
                StructureTemplate.calculateRelativePosition(placement.settings(), info.pos()).offset(placement.origin())));

        if (!overlap.blocked() && !hasEnoughBlocks(player, stack, definition, required)) {
            return false;
        }

        boolean placed = !overlap.blocked() && createTemplate(player, level, placement, overlap, definition, definitionId);

        if (!placed) {
            player.sendOverlayMessage(Component.translatable("item.key.area_not_empty").withStyle(ChatFormatting.RED));
            return false;
        }

        player.sendOverlayMessage(Component.translatable("item.key.placed").withStyle(ChatFormatting.GREEN));

        // Placing on top of a block has no doorway to open, and would only dig into the ground
        if (face != Direction.UP && definition.door().isValid() && Math.floorMod(packet.rotationSteps(), 4) == 0) {
            Direction placementFacing = face.getAxis().isVertical() ? packet.horizontal().getOpposite() : face.getOpposite();
            removeDoor(level, pos.offset(nudge), placementFacing, definition);
        }

        consumeBlocks(player, stack, definition, required);
        return true;
    }

    private TemplateDefinition getDefinition(ItemStack stack) {
        Identifier id = stack.get(RoomsDataComponents.TEMPLATE_ID);
        if (id == null) return null;
        return TemplateData.getTemplateDefinition(id);
    }

    public boolean hasEnoughBlocks(ServerPlayer player, ItemStack placer, TemplateDefinition definition, Map<Block, Integer> required) {

        if (!definition.restrictions().blocksRequired()) return true;
        if (player.isCreative()) return true;

        for (Map.Entry<Block, Integer> entry : required.entrySet()) {

            if (PlacerSupply.countBlock(player, placer, entry.getKey()) < entry.getValue()) {
                player.sendOverlayMessage(Component.translatable("item.key.missing_blocks").withStyle(ChatFormatting.RED));
                return false;
            }
        }

        return true;
    }

    public Map<Block, Integer> getRequiredBlocks(Player player, Level level, TemplateDefinition definition, Identifier definitionId) {
        return getRequiredBlocks(player, level, definition, definitionId, info -> false);
    }

    private Map<Block, Integer> getRequiredBlocks(Player player, Level level, TemplateDefinition definition, Identifier definitionId,
                                                  Predicate<StructureTemplate.StructureBlockInfo> alreadyBuilt) {

        Map<Block, Integer> counts = new HashMap<>();
        Map<Block, Integer> half = new HashMap<>();

        StructureTemplate.Palette palette;

        if (level.isClientSide()) {

            var optional =
                    FakeStructureTemplateManager.INSTANCE.get(definition.templateId());

            if (optional.isEmpty()) {
                return counts;
            }

            StructureTemplate template = optional.get();

            if (template.palettes.isEmpty()) {
                return counts;
            }

            palette = template.palettes.getFirst();

        } else {

            StructureTemplateManager manager =
                    Objects.requireNonNull(level.getServer())
                            .getStructureManager();

            Optional<StructureTemplate> optional =
                    manager.get(definition.templateId());

            if (optional.isEmpty()) {
                return counts;
            }

            StructureTemplate template = optional.get();

            if (template.palettes.isEmpty()) {
                return counts;
            }

            palette = template.palettes.getFirst();
        }

        for (StructureTemplate.StructureBlockInfo info : palette.blocks()) {

            if (alreadyBuilt.test(info)) continue;

            Block block = info.state().getBlock();

            Map<Block, Block> activePalette = TemplateData.getActivePalette(player.getUUID(), definitionId);

            Block replacement = activePalette.get(block);

            if (replacement != null) {
                block = replacement;
            }

            if (block == Blocks.AIR) continue;
            if (block.defaultBlockState().typeHolder().is(RoomopolisTags.Blocks.NOT_NEEDED_FOR_BLOCK_REQUIREMENTS)) continue;
            if (block.defaultBlockState().typeHolder().is(RoomopolisTags.Blocks.DOUBLE_BLOCKS)) {
                half.put(block, half.getOrDefault(block, 0) + 1);
                continue;
            }

            counts.put(block, counts.getOrDefault(block, 0) + 1);
        }

        for (Map.Entry<Block, Integer> e : half.entrySet()) {

            counts.put(e.getKey(), (e.getValue() + 1) / 2);
        }

        return counts;
    }

    public void consumeBlocks(ServerPlayer player, ItemStack placer, TemplateDefinition definition, Map<Block, Integer> required) {

        if (player.isCreative()) return;
        if (!definition.restrictions().blocksRequired()) return;

        for (Map.Entry<Block, Integer> entry : required.entrySet()) {
            PlacerSupply.takeBlock(player, placer, entry.getKey(), entry.getValue());
        }
    }

    public boolean createTemplate(Player player, Level level, PlacementCalc.Result placement, BuildOverlap overlap,
                                  TemplateDefinition definition, Identifier definitionId) {

        StructureTemplateManager manager = Objects.requireNonNull(level.getServer()).getStructureManager();
        Optional<StructureTemplate> optional = manager.get(definition.templateId());

        if (optional.isEmpty()) return false;

        StructureTemplate template = optional.get();
        if (template.palettes.isEmpty()) return false;

        if (CustomTemplate.isCustomId(definition.templateId())) {
            CustomTemplateStore.stripBlockEntityData(template);
        }

        Rotation rotation = placement.rotation();
        StructurePlaceSettings settings = placement.settings();
        BlockPos finalPos = placement.origin();

        settings.addProcessor(new KeepBlocksProcessor(overlap.kept()));

        template.placeInWorld((ServerLevelAccessor) level, finalPos, finalPos, settings, level.getRandom(), Block.UPDATE_ALL);

        Map<Block, Block> palette = TemplateData.getActivePalette(player.getUUID(), definitionId);

        if (!palette.isEmpty()) {

            for (StructureTemplate.StructureBlockInfo info : template.palettes.getFirst().blocks()) {

                if (info.state().isAir()) continue;

                Block original = info.state().getBlock();
                Block replacement = palette.get(original);

                if (replacement == null || replacement == original) continue;

                BlockPos rotated = StructureTemplate.calculateRelativePosition(settings, info.pos());
                BlockPos worldPos = finalPos.offset(rotated);

                if (overlap.kept().contains(worldPos)) continue;

                BlockState rotatedOriginalState = info.state().rotate(level, worldPos, rotation);
                BlockState newState = BlockStateUtil.copyProperties(rotatedOriginalState, replacement.defaultBlockState());

                level.setBlock(worldPos, newState, Block.UPDATE_ALL);
            }
        }

        if (definition.restrictions().replaceWaterLoggedBlocks()) {
            unWaterLogPlacedBlocks(level,finalPos,settings,definition);
        }

        if (definition.restrictions().itemRequiredAndConsumed().isPresent() && player instanceof ServerPlayer serverPlayer) {
            ItemStack required = definition.restrictions().itemRequiredAndConsumed().get().create();
            PlacerSupply.takeItem(serverPlayer, serverPlayer.getMainHandItem(), required);
        }

        return true;
    }

    private void removeDoor(Level level, BlockPos centerPos, Direction facing, TemplateDefinition definition) {

        Direction left = facing.getCounterClockWise().getOpposite();

        for (int x = -definition.door().left();
             x <= definition.door().right();
             x++) {

            for (int y = -definition.door().down();
                 y <= definition.door().up();y++) {

                BlockPos offset = centerPos.relative(left, x).above(y);

                if (!level.getBlockState(offset).isAir()) {
                    level.setBlockAndUpdate(offset, Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    private void unWaterLogPlacedBlocks(Level level, BlockPos placementPos, StructurePlaceSettings settings, TemplateDefinition definition) {

        Vec3i templateSize = TemplateSizeCache.getTemplateSize(definition.templateId());

        if (templateSize == null) return;

        for (int x = 0; x < templateSize.getX(); x++) {
            for (int y = 0; y < templateSize.getY(); y++) {
                for (int z = 0; z < templateSize.getZ(); z++) {

                    BlockPos relPos = new BlockPos(x, y, z);
                    BlockPos rotatedPos = StructureTemplate.calculateRelativePosition(settings, relPos);
                    BlockPos worldPos = placementPos.offset(rotatedPos);
                    BlockState state = level.getBlockState(worldPos);

                    if (state.hasProperty(BlockStateProperties.WATERLOGGED) && state.getValue(BlockStateProperties.WATERLOGGED)) {

                        level.setBlock(worldPos,state.setValue(BlockStateProperties.WATERLOGGED,false),Block.UPDATE_ALL);
                    }
                }
            }
        }
    }
}