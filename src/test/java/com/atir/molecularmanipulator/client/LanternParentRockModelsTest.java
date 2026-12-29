package com.atir.molecularmanipulator.client;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Two vanilla pillar blocks stand in for the two unregistered parent rocks in headless tests. */
class LanternParentRockModelsTest {
    @BeforeAll static void bootstrap() {
        new UiRenderRecorder();
    }

    @AfterEach void resetLocalState() {
        LanternParentRockModels.setActive(false);
    }

    @Test void cachedModelSwitchesBothVanillaAndNeoForgePartsOnEachTransition() {
        var flawed = new TestModel(0);
        var flawless = new TestModel(1);
        var models = models(flawed, flawless);
        bake(models);
        var state = Blocks.OAK_LOG.defaultBlockState();
        var wrapped = models.get(state);
        assertNotSame(flawed, wrapped);
        var random = RandomSource.create(42);
        var parts = new ArrayList<BlockStateModelPart>();
        for (boolean active : new boolean[] {false, true, false}) {
            LanternParentRockModels.setActive(active);
            TestModel expected = active ? flawless : flawed;
            wrapped.collectParts(random, parts);
            assertSame(random, expected.lastRandom);
            assertNull(expected.lastState);
            wrapped.collectParts(BlockAndTintGetter.EMPTY, BlockPos.ZERO, state, random, parts);
            assertSame(random, expected.lastRandom);
            assertSame(state, expected.lastState);
            assertEquals(expected.materialFlags(), wrapped.materialFlags());
            assertSame(flawless, models.get(Blocks.BIRCH_LOG.defaultBlockState()));
        }
    }

    @Test void reloadUsesNewModelsAndRepeatedBakeDoesNotDoubleWrap() {
        var models = models(new TestModel(0), new TestModel(1));
        var key = Blocks.OAK_LOG.defaultBlockState();
        bake(models);
        var first = models.get(key);
        bake(models);
        assertSame(first, models.get(key));
        LanternParentRockModels.setActive(true);
        var reloaded = models(new TestModel(2), new TestModel(3));
        bake(reloaded);
        assertNotSame(first, reloaded.get(key));
        assertEquals(3, reloaded.get(key).materialFlags());
        LanternParentRockModels.setActive(false);
        assertEquals(2, reloaded.get(key).materialFlags());
    }

    @Test void missingCounterpartKeepsOriginalAndMatchingVariantUsesItsOwnModel() {
        var flawed = new TestModel(0);
        var models = models(flawed, new TestModel(1));
        var missing = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        var matching = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        models.put(missing, flawed);
        models.put(matching, flawed);
        models.put(Blocks.BIRCH_LOG.withPropertiesOf(matching), new TestModel(2));
        bake(models);
        LanternParentRockModels.setActive(true);
        assertSame(flawed, models.get(missing));
        assertEquals(2, models.get(matching).materialFlags());
    }

    private static Map<BlockState, BlockStateModel> models(BlockStateModel flawed, BlockStateModel flawless) {
        var result = new HashMap<BlockState, BlockStateModel>();
        result.put(Blocks.OAK_LOG.defaultBlockState(), flawed);
        result.put(Blocks.BIRCH_LOG.defaultBlockState(), flawless);
        return result;
    }

    private static void bake(Map<BlockState, BlockStateModel> models) {
        LanternParentRockModels.wrap(models, Blocks.OAK_LOG, Blocks.BIRCH_LOG);
    }

    private static final class TestModel implements BlockStateModel {
        private final int flags;
        private RandomSource lastRandom;
        private BlockState lastState;
        TestModel(int flags) { this.flags = flags; }
        @Override public void collectParts(RandomSource random, List<BlockStateModelPart> output) {
            lastRandom = random;
            lastState = null;
        }
        @Override public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state,
                RandomSource random, List<BlockStateModelPart> output) {
            lastRandom = random;
            lastState = state;
        }
        @Override public Material.Baked particleMaterial() { return null; }
        @Override public int materialFlags() { return flags; }
    }
}
