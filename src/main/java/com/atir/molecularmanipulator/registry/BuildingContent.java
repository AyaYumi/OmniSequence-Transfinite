package com.atir.molecularmanipulator.registry;

import com.atir.molecularmanipulator.block.FoldingAssemblerBlock;
import com.atir.molecularmanipulator.blockentity.FoldingAssemblerBlockEntity;
import com.atir.molecularmanipulator.item.StarChartCalibratorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.*;

public final class BuildingContent {
    public static final DeferredBlock<FoldingAssemblerBlock> ASSEMBLER = ModContent.BLOCKS.registerBlock("folding_assembler", FoldingAssemblerBlock::new);
    public static final DeferredItem<BlockItem> ASSEMBLER_ITEM = ModContent.ITEMS.registerItem("folding_assembler",
            props -> new BlockItem(ASSEMBLER.get(), props.useBlockDescriptionPrefix()));
    public static final DeferredItem<StarChartCalibratorItem> CALIBRATOR = ModContent.ITEMS.registerItem("star_chart_calibrator",
            props -> new StarChartCalibratorItem(props.stacksTo(1)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FoldingAssemblerBlockEntity>> ASSEMBLER_BE =
            ModContent.BLOCK_ENTITIES.register("folding_assembler", () -> new BlockEntityType<>(FoldingAssemblerBlockEntity::new, ASSEMBLER.get()));
    private BuildingContent() {}
    public static void init() {}
    public static void bind() {
        ASSEMBLER.get().setBlockEntity(FoldingAssemblerBlockEntity.class, ASSEMBLER_BE.get(), null,
                (level, pos, state, entity) -> entity.serverTick());
    }
}
