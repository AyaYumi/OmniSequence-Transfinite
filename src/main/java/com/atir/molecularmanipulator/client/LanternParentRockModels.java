package com.atir.molecularmanipulator.client;

import com.atir.molecularmanipulator.MolecularManipulator;
import com.atir.molecularmanipulator.registry.ModContent;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.block.Block;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Local simulation appearance for flawed parent rock; the world keeps its original block state. */
@EventBusSubscriber(modid = MolecularManipulator.MOD_ID, value = Dist.CLIENT)
public final class LanternParentRockModels {
    private static volatile boolean active;

    private LanternParentRockModels() {}

    /**
     * Publish the local player's synced simulation flag before calling levelRenderer.allChanged()
     * on each transition. Reset to false when the local player disconnects or loses that state.
     * Chunk workers read only this flag, without accessing Minecraft or a player entity.
     */
    public static void setActive(boolean active) {
        LanternParentRockModels.active = active;
    }

    @SubscribeEvent
    public static void modifyBakingResult(ModelEvent.ModifyBakingResult event) {
        wrap(event.getBakingResult().blockStateModels(), ModContent.FLAWED_STAR_MARROW_PARENT_ROCK.get(),
                ModContent.FLAWLESS_STAR_MARROW_PARENT_ROCK.get());
    }

    static void wrap(Map<BlockState, BlockStateModel> models, Block flawedBlock, Block flawlessBlock) {
        models.replaceAll((state, model) -> {
            if (!state.is(flawedBlock) || model instanceof ParentRockModel) {
                return model;
            }
            var flawless = models.get(flawlessBlock.withPropertiesOf(state));
            return flawless == null ? model : new ParentRockModel(model, flawless);
        });
    }

    private record ParentRockModel(BlockStateModel flawed, BlockStateModel flawless) implements BlockStateModel {
        private BlockStateModel selected() { return active ? flawless : flawed; }

        @Override public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
            selected().collectParts(random, parts);
        }

        @Override public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state,
                RandomSource random, List<BlockStateModelPart> parts) {
            selected().collectParts(level, pos, state, random, parts);
        }

        @Override public Material.Baked particleMaterial() { return selected().particleMaterial(); }
        @Override public int materialFlags() { return selected().materialFlags(); }
    }
}
