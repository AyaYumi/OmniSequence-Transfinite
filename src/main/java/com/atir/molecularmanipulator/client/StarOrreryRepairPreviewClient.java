package com.atir.molecularmanipulator.client;

import com.atir.molecularmanipulator.MolecularManipulator;
import com.atir.molecularmanipulator.network.StarOrreryRepairPayloads;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = MolecularManipulator.MOD_ID, value = Dist.CLIENT)
public final class StarOrreryRepairPreviewClient {
    private static final StarChartProjection GEOMETRY = new StarChartProjection();
    private static final SectionedGhostPreviewRenderer CACHE = new SectionedGhostPreviewRenderer(110, true);
    private static final Set<BlockPos> CONFLICTS = new HashSet<>();
    private static ClientLevel world;
    private static BlockPos origin;

    static boolean active(BlockPos pos) { return origin != null && origin.equals(pos); }

    static void receive(StarOrreryRepairPayloads.Preview preview) {
        var level = Minecraft.getInstance().level;
        if (level == null || !level.dimension().equals(preview.core().dimension())) return;
        if (preview.placements().isEmpty() && !active(preview.core().pos())) return;
        clear();
        if (preview.placements().isEmpty()) return;
        world = level;
        origin = preview.core().pos();
        for (var entry : preview.placements()) if (entry.conflict()) CONFLICTS.add(entry.position());
        GEOMETRY.replace(preview.placements());
        GEOMETRY.updateAll(CACHE);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (world == null) return;
        var mc = Minecraft.getInstance();
        if (world != mc.level || mc.player == null || mc.player.distanceToSqr(origin.getCenter()) > 256D * 256D) {
            clear();
            return;
        }
        if (GEOMETRY.advance((pos, expected) -> {
            if (!world.hasChunkAt(pos)) return false;
            var actual = world.getBlockState(pos);
            // A matching block type can still be another core's anchor.
            return CONFLICTS.contains(pos) ? actual.isAir() : actual.is(expected.getBlock());
        })) {
            GEOMETRY.updateChanged(CACHE);
            if (CACHE.isEmpty()) clear();
        }
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (world != null && world == Minecraft.getInstance().level
                && event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) CACHE.render(event);
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { clear(); }
    static void clear() {
        world = null;
        origin = null;
        CONFLICTS.clear();
        GEOMETRY.clear();
        CACHE.close();
    }
}
