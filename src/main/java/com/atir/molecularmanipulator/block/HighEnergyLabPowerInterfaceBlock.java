package com.atir.molecularmanipulator.block;

import net.minecraft.server.level.ServerLevel;
import java.util.function.Consumer;
import appeng.api.orientation.IOrientationStrategy;
import appeng.api.orientation.OrientationStrategies;
import appeng.block.AEBaseEntityBlock;
import com.atir.molecularmanipulator.blockentity.HighEnergyLabCradleBlockEntity;
import com.atir.molecularmanipulator.blockentity.HighEnergyLabPowerInterfaceBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** The laboratory's cable inlet. Its lit state reports paid operating power. */
public final class HighEnergyLabPowerInterfaceBlock
        extends AEBaseEntityBlock<HighEnergyLabPowerInterfaceBlockEntity> {
    public HighEnergyLabPowerInterfaceBlock(Properties properties) {
        super(properties.strength(5.0F, 1200.0F).requiresCorrectToolForDrops()
                .sound(SoundType.METAL).noOcclusion().lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 8 : 0));
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.LIT, false));
    }

    @Override
    public IOrientationStrategy getOrientationStrategy() {
        return OrientationStrategies.horizontalFacing();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(BlockStateProperties.LIT);
    }

    @Override
    protected BlockState updateBlockStateFromBlockEntity(
            BlockState state, HighEnergyLabPowerInterfaceBlockEntity inlet) {
        return state.setValue(BlockStateProperties.LIT, inlet.powered());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return LabPlatformGeometry.equipment("power", state.getValue(BlockStateProperties.HORIZONTAL_FACING));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        var facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        var inputPos = pos.offset(LabPlatformGeometry.rotateOffset(LabPlatformGeometry.INPUT, facing));
        if (level.getBlockEntity(inputPos) instanceof HighEnergyLabCradleBlockEntity cradle
                && cradle.input() && cradle.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING) == facing) {
            cradle.start(player);
        } else {
            player.sendOverlayMessage(Component.translatable("message.molecularmanipulator.lab.ready_required"));
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        HighEnergyLabDecorationBlock.setPowered(level, pos, state.getValue(BlockStateProperties.HORIZONTAL_FACING), false);
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING,
                rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context,
            Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.accept(Component.translatable("tooltip.molecularmanipulator.twin_singularity_observation_ring_power_interface"));
    }
}
