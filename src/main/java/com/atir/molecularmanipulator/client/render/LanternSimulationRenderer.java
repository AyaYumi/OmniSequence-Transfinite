package com.atir.molecularmanipulator.client.render;

import com.atir.molecularmanipulator.MolecularManipulator;
import com.atir.molecularmanipulator.block.SimulationLanternBlock;
import com.atir.molecularmanipulator.registry.SimulationLanternContent;
import com.atir.molecularmanipulator.world.SimulationLanternLights;
import com.atir.molecularmanipulator.world.LanternSimulation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Keeps unlit surfaces black while the player is inside any lit lantern sphere.
 * Reveals the dark block grid only after the player leaves every light pool.
 * Runs after the other level passes and before the first-person hand and HUD.
 * Outside simulation, only held lanterns contribute a local surface light.
 */
@EventBusSubscriber(modid = MolecularManipulator.MOD_ID, value = Dist.CLIENT)
public final class LanternSimulationRenderer {
    private static final int MAX_LIGHTS = 32;
    private static final float LIGHT_RADIUS = SimulationLanternLights.LIGHT_RADIUS;
    private static final float BOUNDARY_WIDTH = 1.0F;

    // Subtract the double-precision camera position before converting to floats.
    // One sorted list merges placed and held sources, without stacking overlaps.
    private static final float[] LIGHT_POSITIONS = new float[MAX_LIGHTS * 3];
    private static final double[] LIGHT_DISTANCES = new double[MAX_LIGHTS];
    private static int lightCount;
    private static RenderTarget scene;
    private static Level sceneLevel;
    private static long lastUse;

    private LanternSimulationRenderer() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void render(RenderLevelStageEvent.AfterLevel event) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        var player = mc.player;
        var target = mc.getMainRenderTarget();
        if (scene != null && (sceneLevel != level || target == null || !matchesTarget(target))) {
            release();
        }
        if (level == null || player == null || target == null || target.width <= 0 || target.height <= 0
                || target.getDepthTexture() == null) return;
        var shader = OmniShaders.lanternSimulation();
        if (shader == null) return;

        boolean simulation = LanternSimulation.isActive(player);
        // The camera uses the same interpolation as the rendered world, including freezing.
        float partialTick = net.minecraft.client.Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        // Include diagonal visible chunks and sources just beyond their visible surfaces.
        double sourceDistance = Math.max(32.0D, mc.options.getEffectiveRenderDistance() * 16) * Math.sqrt(2.0D)
                + LIGHT_RADIUS;
        collectLights(level, player, camera, partialTick, simulation, sourceDistance * sourceDistance);
        var bounds = simulation ? new SingularityLensProjection.ScreenBounds(0, 0, target.width, target.height)
                : lightCount == 0 ? null : lightBounds(event, target);
        if (bounds == null) {
            if (scene != null && System.nanoTime() - lastUse > 15_000_000_000L) release();
            return;
        }
        lastUse = System.nanoTime();
        // Use the player's interpolated eyes, independent of third-person camera placement.
        boolean revealWireframe = simulation && !isObserverLit(player.getEyePosition(partialTick).subtract(camera));

        // TextureTarget allocation also changes the viewport, clear values and texture binding.
        // Capture those as well as the ordinary draw state, even on the first frame/resize.
        try (var state = new EffectState()) {
            GlStateManager._disableScissorTest();
            GlStateManager._disableStencilTest();
            GlStateManager._disableColorLogicOp();
            GlStateManager._colorMask(15);
            ensureTarget(target, level);
            SingularityLensScene.copyRegion(target, scene, bounds);
            GlStateManager._viewport(0, 0, target.width, target.height);
            GlStateManager._disableDepthTest();
            GlStateManager._depthMask(false);
            GlStateManager._disableBlend();
            GlStateManager._disableCull();
            draw(shader, new Matrix4f(event.getModelViewMatrix()), event.getLevelRenderState().cameraRenderState.projectionMatrix, camera, simulation, revealWireframe, bounds);
        }
    }

    private static void collectLights(Level level, Player localPlayer, Vec3 camera, float partialTick,
            boolean simulation, double maxDistanceSqr) {
        lightCount = 0;
        if (simulation) {
            // The common index contains loaded lantern BEs; never scan or load chunks here.
            // Recheck current block state every frame so extinguished sources disappear immediately.
            for (BlockPos pos : SimulationLanternLights.positions(level)) {
                double x = pos.getX() + 0.5D - camera.x;
                double y = pos.getY() + 0.5D - camera.y;
                double z = pos.getZ() + 0.5D - camera.z;
                double distanceSqr = x * x + y * y + z * z;
                if (distanceSqr > maxDistanceSqr || !level.isLoaded(pos)
                        || (lightCount == MAX_LIGHTS && distanceSqr >= LIGHT_DISTANCES[MAX_LIGHTS - 1])) {
                    continue;
                }
                var state = level.getBlockState(pos);
                if (state.getBlock() instanceof SimulationLanternBlock
                        && state.hasProperty(SimulationLanternBlock.LIT)
                        && state.getValue(SimulationLanternBlock.LIT)) {
                    addLight(x, y, z, distanceSqr);
                }
            }
        }
        // Add the local player explicitly, including when absent from the client's player list.
        addHeldLight(localPlayer, camera, partialTick, maxDistanceSqr);
        for (Player other : level.players()) {
            if (other != localPlayer && !other.isRemoved()) {
                addHeldLight(other, camera, partialTick, maxDistanceSqr);
            }
        }
    }

    private static void addHeldLight(Player player, Vec3 camera, float partialTick, double maxDistanceSqr) {
        if (!isLitLantern(player.getMainHandItem()) && !isLitLantern(player.getOffhandItem())) return;
        // Both hands share one pool centred one metre above the carrier's interpolated feet.
        Vec3 center = player.getPosition(partialTick).add(0.0D, 1.0D, 0.0D);
        double x = center.x - camera.x;
        double y = center.y - camera.y;
        double z = center.z - camera.z;
        double distanceSqr = x * x + y * y + z * z;
        if (distanceSqr <= maxDistanceSqr) addLight(x, y, z, distanceSqr);
    }

    private static boolean isLitLantern(ItemStack stack) {
        return !stack.isEmpty() && SimulationLanternContent.isLantern(stack)
                && SimulationLanternContent.isLit(stack);
    }

    private static void addLight(double x, double y, double z, double distanceSqr) {
        int index = 0;
        while (index < lightCount && LIGHT_DISTANCES[index] <= distanceSqr) index++;
        if (index >= MAX_LIGHTS) return;
        int last = Math.min(lightCount, MAX_LIGHTS - 1);
        for (int move = last; move > index; move--) {
            LIGHT_DISTANCES[move] = LIGHT_DISTANCES[move - 1];
            System.arraycopy(LIGHT_POSITIONS, (move - 1) * 3, LIGHT_POSITIONS, move * 3, 3);
        }
        LIGHT_DISTANCES[index] = distanceSqr;
        LIGHT_POSITIONS[index * 3] = (float) x;
        LIGHT_POSITIONS[index * 3 + 1] = (float) y;
        LIGHT_POSITIONS[index * 3 + 2] = (float) z;
        lightCount = Math.min(lightCount + 1, MAX_LIGHTS);
    }

    private static boolean isObserverLit(Vec3 observer) {
        for (int index = 0; index < lightCount; index++) {
            double x = observer.x - LIGHT_POSITIONS[index * 3];
            double y = observer.y - LIGHT_POSITIONS[index * 3 + 1];
            double z = observer.z - LIGHT_POSITIONS[index * 3 + 2];
            if (x * x + y * y + z * z <= LIGHT_RADIUS * LIGHT_RADIUS) return true;
        }
        return false;
    }

    private static boolean matchesTarget(RenderTarget target) {
        return scene.width == target.width && scene.height == target.height
                && scene.useStencil == target.useStencil;
    }

    private static void ensureTarget(RenderTarget target, Level level) {
        if (scene == null) {
            scene = new TextureTarget("Omni scene", target.width, target.height, true, target.useStencil);
            sceneLevel = level;
            // Matching the depth/stencil format is required for a legal depth blit.
        }
    }

    private static SingularityLensProjection.ScreenBounds lightBounds(RenderLevelStageEvent event, RenderTarget target) {
        if (LIGHT_DISTANCES[0] <= LIGHT_RADIUS * LIGHT_RADIUS) {
            return new SingularityLensProjection.ScreenBounds(0, 0, target.width, target.height);
        }
        var clip = new Matrix4f(event.getLevelRenderState().cameraRenderState.projectionMatrix).mul(new Matrix4f(event.getModelViewMatrix()));
        var light = new Matrix4f();
        int left = target.width, bottom = target.height, right = 0, top = 0;
        for (int offset = 0; offset < lightCount * 3; offset += 3) {
            clip.translate(LIGHT_POSITIONS[offset], LIGHT_POSITIONS[offset + 1], LIGHT_POSITIONS[offset + 2], light);
            var area = SingularityLensProjection.screenBounds(light, LIGHT_RADIUS, target.width, target.height);
            if (area.isEmpty()) continue;
            left = Math.min(left, area.x());
            bottom = Math.min(bottom, area.y());
            right = Math.max(right, area.x() + area.width());
            top = Math.max(top, area.y() + area.height());
            if (right - left == target.width && top - bottom == target.height) break;
        }
        return right <= left ? null : new SingularityLensProjection.ScreenBounds(left, bottom, right - left, top - bottom);
    }

    private static void draw(EffectProgram shader, Matrix4f view, Matrix4f projection,
            Vec3 camera, boolean simulation, boolean revealWireframe, SingularityLensProjection.ScreenBounds bounds) {
        // Invert the actual rendered projection: it includes hurt/walk bobbing and its translation.
        var inverseProjection = SingularityLensProjection.inverseProjection(projection);
        shader.apply();
        shader.setSampler("SceneColor", scene.getColorTexture());
        shader.setSampler("SceneDepth", scene.getDepthTexture());
        shader.safeGetUniform("SceneSize").set((float) scene.width, (float) scene.height);
        shader.safeGetUniform("InverseProjection").set(inverseProjection);
        shader.safeGetUniform("InverseView").set(new Matrix4f(view).invert());
        shader.safeGetUniform("RayOrigin").set(
                SingularityLensProjection.viewOrigin(inverseProjection));
        shader.safeGetUniform("CameraFrac").set(
                (float) (camera.x - Math.floor(camera.x)),
                (float) (camera.y - Math.floor(camera.y)),
                (float) (camera.z - Math.floor(camera.z)));
        shader.safeGetUniform("LightPos").set(LIGHT_POSITIONS);
        shader.safeGetUniform("LightCount").set(lightCount);
        shader.safeGetUniform("LightRadius").set(LIGHT_RADIUS);
        shader.safeGetUniform("BoundaryWidth").set(BOUNDARY_WIDTH);
        shader.safeGetUniform("SimulationEnabled").set(simulation ? 1.0F : 0.0F);
        shader.safeGetUniform("RevealWireframe").set(revealWireframe ? 1.0F : 0.0F);

        // Positions are already clip-space; the pass never modifies the global view/projection.
        SingularityLensScene.drawRegion(shader, bounds, scene.width, scene.height);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        release();
    }

    /**
     * Resource-reload hook for the main client listener's render-thread apply step.
     * Also called on shader registration/reload, target resize, level changes and logout.
     */
    public static void release() {
        RenderSystem.assertOnRenderThread();
        lightCount = 0;
        sceneLevel = null;
        if (scene != null) {
            try (var state = new EffectState()) {
                var oldScene = scene;
                scene = null;
                oldScene.destroyBuffers();
            }
        }
    }
}
