package com.benbenlaw.roomopolis.util;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.Set;

/** Stops a template placing anything at the given positions. Only used while placing, so never serialised. */
public class KeepBlocksProcessor extends StructureProcessor {

    private final Set<BlockPos> kept;

    public KeepBlocksProcessor(Set<BlockPos> kept) {
        this.kept = kept;
    }

    @Override
    public StructureTemplate.StructureBlockInfo process(LevelReader level, BlockPos offset, BlockPos pivot,
                                                        StructureTemplate.StructureBlockInfo original,
                                                        StructureTemplate.StructureBlockInfo processed,
                                                        StructurePlaceSettings settings, StructureTemplate template) {
        return kept.contains(processed.pos()) ? null : processed;
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return StructureProcessorType.NOP;
    }
}
