package com.atir.molecularmanipulator.client.render;

import com.atir.molecularmanipulator.MolecularManipulator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.BooleanSupplier;
import java.lang.invoke.MethodHandles;
import java.util.IdentityHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;

/** Prepares previously visible machines earlier in the same main-view frame. Never draws early. */
@EventBusSubscriber(modid = MolecularManipulator.MOD_ID, value = Dist.CLIENT)
public final class EarlyFrameGeometry {
    public interface Snapshot extends AutoCloseable {
        int effectLevel();
        @Override void close();
    }

    public interface Source<T extends BlockEntity, S extends Snapshot> {
        S capture(T machine, float partialTick, PoseStack base, ParallelEffectGeometry geometry);
    }

    private static final BooleanSupplier SHADOW = shadowProbe();
    private static final IdentityHashMap<BlockEntity, Entry<?, ?>> ENTRIES = new IdentityHashMap<>();
    private static boolean inFrame;
    private EarlyFrameGeometry() {}

    public static PoseStack.Pose copyPose(PoseStack source) {
        var pose = new PoseStack().last();
        pose.pose().set(source.last().pose());
        pose.normal().set(source.last().normal());
        return pose;
    }

    /** Called before the renderer mutates its incoming block-to-camera pose. */
    @SuppressWarnings("unchecked")
    public static <T extends BlockEntity, S extends Snapshot> S take(
            Source<T, S> source, T machine, float partialTick, PoseStack base, int effectLevel) {
        if (!inFrame || SHADOW.getAsBoolean() || machine.getLevel() != Minecraft.getInstance().level) return null;
        var raw = ENTRIES.get(machine);
        if (raw != null && raw.source == source) {
            var entry = (Entry<T, S>) raw;
            entry.drawn = true;
            var snapshot = entry.pending.take(inFrame, partialTick, base);
            if (snapshot != null && snapshot.effectLevel() != effectLevel) {
                snapshot.close();
                return null;
            }
            return snapshot;
        }
        if (raw != null) raw.close();
        ENTRIES.put(machine, new Entry<>(source, machine));
        return null; // The first actual draw discovers a candidate for the next frame.
    }

    @SubscribeEvent
    public static void stage(RenderLevelStageEvent event) {
        if (SHADOW.getAsBoolean()) return;
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            finish();
            inFrame = true;
            var client = Minecraft.getInstance();
            var iterator = ENTRIES.values().iterator();
            while (iterator.hasNext()) {
                var entry = iterator.next();
                var machine = entry.machine;
                if (!entry.drawn || machine.isRemoved() || machine.getLevel() != client.level
                        || client.getBlockEntityRenderDispatcher().getRenderer(machine) != entry.source) {
                    entry.close();
                    iterator.remove();
                    continue;
                }
                entry.drawn = false;
                if (!ParallelEffectGeometry.isAvailable()) continue;
                var renderer = client.getBlockEntityRenderDispatcher().getRenderer(machine);
                if (!machine.getType().isValid(machine.getBlockState())
                        || !renderer.shouldRender(machine, event.getCamera().getPosition())
                        || !event.getFrustum().isVisible(machine.getRenderBoundingBox())) continue;
                entry.prepare(event);
            }
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            finish();
        }
    }

    /** Pending output is claimed once, and only by the matching view/pose/partial tick. */
    static final class Pending<S extends Snapshot> {
        private S snapshot;
        private PoseStack.Pose base;
        private float partialTick;

        void set(S snapshot, float partialTick, PoseStack base) {
            close();
            this.snapshot = snapshot;
            this.partialTick = partialTick;
            this.base = EarlyFrameGeometry.copyPose(base);
        }

        S take(boolean inFrame, float partialTick, PoseStack current) {
            if (snapshot == null) return null;
            if (!inFrame || Float.floatToIntBits(this.partialTick) != Float.floatToIntBits(partialTick)
                    || !base.pose().equals(current.last().pose()) || !base.normal().equals(current.last().normal())) {
                close();
                return null;
            }
            var result = snapshot;
            snapshot = null;
            base = null;
            return result;
        }

        void close() {
            var value = snapshot;
            snapshot = null;
            base = null;
            if (value != null) value.close();
        }
    }

    private static final class Entry<T extends BlockEntity, S extends Snapshot> implements AutoCloseable {
        boolean drawn = true;
        final Source<T, S> source;
        final T machine;
        final ParallelEffectGeometry geometry = new ParallelEffectGeometry();
        final Pending<S> pending = new Pending<>();

        Entry(Source<T, S> source, T machine) {
            this.source = source;
            this.machine = machine;
        }

        void prepare(RenderLevelStageEvent event) {
            var eye = event.getCamera().getPosition();
            var pos = machine.getBlockPos();
            // Forge 1.20.1 renders block entities on the level pose stack, translated by block minus camera.
            var base = new PoseStack();
            var levelPose = event.getPoseStack().last();
            base.last().pose().set(levelPose.pose());
            base.last().normal().set(levelPose.normal());
            base.translate(pos.getX() - eye.x, pos.getY() - eye.y, pos.getZ() - eye.z);
            float partialTick = event.getPartialTick();
            pending.set(source.capture(machine, partialTick, base, geometry), partialTick, base);
        }

        @Override public void close() {
            try { pending.close(); }
            finally { geometry.close(); }
        }
    }

    private static void finish() {
        inFrame = false;
        Throwable failure = null;
        for (var entry : ENTRIES.values()) {
            try { entry.pending.close(); }
            catch (RuntimeException | Error error) {
                if (failure == null) failure = error;
                else if (error != failure) failure.addSuppressed(error);
            }
        }
        rethrow(failure);
    }

    public static void clear() {
        if (!RenderSystem.isOnRenderThread()) { RenderSystem.recordRenderCall(EarlyFrameGeometry::clear); return; }
        inFrame = false;
        Throwable failure = null;
        for (var entry : ENTRIES.values()) {
            try { entry.close(); }
            catch (RuntimeException | Error error) {
                if (failure == null) failure = error;
                else if (error != failure) failure.addSuppressed(error);
            }
        }
        ENTRIES.clear();
        CachedBlockOutlineRenderer.clear();
        ParallelEffectGeometry.clear();
        rethrow(failure);
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { clear(); }

    private static void rethrow(Throwable failure) {
        if (failure instanceof RuntimeException error) throw error;
        if (failure instanceof Error error) throw error;
    }

    private static BooleanSupplier shadowProbe() {
        try {
            var shadow = MethodHandles.publicLookup().unreflect(Class.forName("net.irisshaders.iris.shadows.ShadowRenderingState")
                    .getMethod("areShadowsCurrentlyBeingRendered"));
            return () -> {
                try { return (boolean) shadow.invokeExact(); }
                catch (Throwable unavailable) { return true; }
            };
        } catch (ClassNotFoundException absent) {
            return () -> false;
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            // Unknown shadow view. Let the actual renderer capture its own matrices.
            return () -> true;
        }
    }
}
