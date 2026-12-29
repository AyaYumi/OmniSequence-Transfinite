package com.atir.molecularmanipulator.item;

import java.util.function.Consumer;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

public final class SingularityBlockItem extends BlockItem {
    private final boolean controller;

    public SingularityBlockItem(Block block, Properties properties, boolean controller) {
        super(block, properties);
        this.controller = controller;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);
        if (getBlock() == com.atir.molecularmanipulator.registry.SingularityContent.COMPACT.get()) {
            tooltip.accept(Component.translatable("tooltip.molecularmanipulator.singularity.compact").withStyle(ChatFormatting.GOLD));
            tooltip.accept(Component.translatable("tooltip.molecularmanipulator.singularity.compact_network").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (controller) {
            tooltip.accept(Component.translatable("tooltip.molecularmanipulator.singularity.lore").withStyle(ChatFormatting.GOLD));
        }
        tooltip.accept(Component.translatable("tooltip.molecularmanipulator.singularity.palette").withStyle(ChatFormatting.GRAY));
    }
}
