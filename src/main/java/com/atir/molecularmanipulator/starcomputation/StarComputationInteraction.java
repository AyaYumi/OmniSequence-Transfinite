package com.atir.molecularmanipulator.starcomputation;

import appeng.api.networking.IGridNode;
import appeng.api.networking.IInWorldGridNodeHost;
import com.atir.molecularmanipulator.block.StarComputationEngineCoreBlock;
import com.atir.molecularmanipulator.block.StarComputationEngineCasingBlock;
import com.atir.molecularmanipulator.block.StarComputationObservationPortBlock;
import com.atir.molecularmanipulator.block.StarPositionAnchorBlock;
import com.atir.molecularmanipulator.blockentity.StarComputationEngineCoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Damaged shells may open diagnostics, but only verified members proxy grid nodes. */
public final class StarComputationInteraction {
    private StarComputationInteraction() {}

    public static InteractionResult open(Level level, BlockPos part, Player player) {
        var state = level.getBlockState(part);
        boolean central = state.getBlock() instanceof StarComputationEngineCasingBlock
                || state.getBlock() instanceof StarComputationObservationPortBlock;
        boolean direct = state.getBlock() instanceof StarComputationEngineCoreBlock;
        boolean ring = state.getBlock() instanceof StarPositionAnchorBlock && StarPositionAnchorBlock.isStarOrrery(state)
                && state.getValue(StarPositionAnchorBlock.FORMED);
        if (!direct && !central && !ring) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            StarComputationEngineCoreBlockEntity core = null;
            if (direct && level.getBlockEntity(part) instanceof StarComputationEngineCoreBlockEntity controller) {
                core = controller;
            } else if (central && !state.getValue(StarComputationEngineCoreBlock.FORMED)) {
                for (var member : StarOrreryCoreStructure.members()) {
                    var candidate = part.subtract(member.offset());
                    if (!level.hasChunkAt(candidate) || !(level.getBlockEntity(candidate)
                            instanceof StarComputationEngineCoreBlockEntity nearby)) continue;
                    if (core != null) return InteractionResult.PASS;
                    core = nearby;
                }
            } else core = StarComputationEngineCoreBlockEntity.findCore(level, part);
            if (core == null || !core.canInteract(player)) return InteractionResult.PASS;
            core.openMenu(player);
        }
        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
    }

    public static IInWorldGridNodeHost gridHost(Level level, BlockPos part) {
        return new IInWorldGridNodeHost() {
            @Override public IGridNode getGridNode(Direction direction) {
                var core = StarComputationEngineCoreBlockEntity.findCore(level, part);
                return core == null ? null : core.getGridNode(direction);
            }
        };
    }
}
