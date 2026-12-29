package com.atir.molecularmanipulator.registry;

import com.atir.molecularmanipulator.block.StarSeaCalculationMainframeBlock;
import com.atir.molecularmanipulator.blockentity.StarSeaCalculationMainframeBlockEntity;
import com.atir.molecularmanipulator.item.StarSeaCalculationMainframeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** The complete, directly placeable M1 building; no user-built assembly recipe. */
public final class StarSeaCalculationContent {
    public static final String ID = "star_sea_calculation_mainframe";
    public static final DeferredBlock<StarSeaCalculationMainframeBlock> BLOCK = ModContent.BLOCKS.registerBlock(
            ID, StarSeaCalculationMainframeBlock::new);
    public static final DeferredItem<StarSeaCalculationMainframeItem> ITEM = ModContent.ITEMS.registerItem(
            ID, props -> new StarSeaCalculationMainframeItem(BLOCK.get(), props.useBlockDescriptionPrefix().stacksTo(1)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StarSeaCalculationMainframeBlockEntity>> BLOCK_ENTITY =
            ModContent.BLOCK_ENTITIES.register(ID, () -> new BlockEntityType<>(
                    StarSeaCalculationMainframeBlockEntity::new, BLOCK.get()));

    private StarSeaCalculationContent() {}

    public static void init() {}
}
