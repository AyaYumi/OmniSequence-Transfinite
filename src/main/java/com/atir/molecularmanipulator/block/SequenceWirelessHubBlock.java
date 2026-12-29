package com.atir.molecularmanipulator.block;

import java.util.function.Consumer;
import appeng.block.AEBaseEntityBlock;
import com.atir.molecularmanipulator.blockentity.SequenceWirelessHubBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

public final class SequenceWirelessHubBlock extends AEBaseEntityBlock<SequenceWirelessHubBlockEntity> {
    public static final BooleanProperty ONLINE = BooleanProperty.create("online");

    public SequenceWirelessHubBlock(Properties properties) {
        // Emission belongs exclusively to the purple model quads, never to world lighting.
        super(properties.strength(4.0F).requiresCorrectToolForDrops().lightLevel(state -> 0));
        registerDefaultState(defaultBlockState().setValue(ONLINE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ONLINE);
    }

    @Override
    protected BlockState updateBlockStateFromBlockEntity(BlockState state, SequenceWirelessHubBlockEntity hub) {
        return state.setValue(ONLINE, hub.isOnline());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        var hub = getBlockEntity(level, pos);
        if (!level.isClientSide() && hub != null) {
            player.sendSystemMessage(Component.translatable("message.molecularmanipulator.wireless_hub.status",
                    Component.translatable("message.molecularmanipulator.wireless_hub." + (hub.isOnline() ? "online" : "offline")),
                    hub.connectedMachines()));
            player.sendSystemMessage(Component.translatable("message.molecularmanipulator.wireless_hub.usage"));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.accept(Component.translatable("tooltip.molecularmanipulator.wireless_hub"));
    }
}
