package com.atir.molecularmanipulator.client.render;

import com.atir.molecularmanipulator.MolecularManipulator;
import com.atir.molecularmanipulator.config.ModConfig;
import com.atir.molecularmanipulator.network.BuildingPayloads;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = MolecularManipulator.MOD_ID, value = Dist.CLIENT)
public final class ConstructionMatrixRenderer {
    private static final int GOLD = 0xFFD166;
    private static final int CYAN = 0x52E0F5;
    private static final int BRIGHT = 0xFFF7D6;
    private static final int STAR_GOLD = 0xF5D78A;
    private static final int STAR_CYAN = 0x73E5FF;
    private static final int NEBULA_VIOLET = 0xB88CFF;

    private static final int DESCENT_LIFETIME_TICKS = 16;
    private static final int MAX_DESCENDING_PER_SITE = 112;
    private static final int FULL_MODEL_LIMIT = 48;
    private static final int REDUCED_MODEL_LIMIT = 12;
    private static final int COMPLETE_LIFETIME_TICKS = 66;
    private static final int STALE_TIMEOUT_TICKS = 140;

    private static final int SKY_SEA_SEGMENTS = 28;
    private static final int SKY_SEA_RINGS = 4;
    private static final float[] SKY_COS = new float[SKY_SEA_SEGMENTS + 1];
    private static final float[] SKY_SIN = new float[SKY_SEA_SEGMENTS + 1];
    static {
        for (int index = 0; index <= SKY_SEA_SEGMENTS; index++) {
            double angle = (double) index / SKY_SEA_SEGMENTS * Math.TAU;
            SKY_COS[index] = (float) Math.cos(angle);
            SKY_SIN[index] = (float) Math.sin(angle);
        }
    }

    /** 44 constellation star-link edges connecting the 21 adaptive architectural star nodes (index 0 = controller master star). */
    private static final int[][] CONSTELLATION_EDGES = {
            {1, 2}, {2, 3}, {3, 4}, {4, 5}, {5, 6}, {6, 7}, {7, 8}, {8, 1},
            {1, 9}, {2, 9}, {3, 10}, {4, 10}, {5, 11}, {6, 11}, {7, 12}, {8, 12},
            {9, 10}, {10, 11}, {11, 12}, {12, 9},
            {9, 13}, {10, 14}, {11, 15}, {12, 16},
            {13, 17}, {13, 18}, {14, 18}, {14, 19}, {15, 19}, {15, 20}, {16, 20}, {16, 17},
            {17, 18}, {18, 19}, {19, 20}, {20, 17},
            {0, 9}, {0, 10}, {0, 11}, {0, 12}, {0, 17}, {0, 18}, {0, 19}, {0, 20}
    };

    private static final Map<UUID, Site> ACTIVE = new LinkedHashMap<>();

    private ConstructionMatrixRenderer() {}

    public static void receive(BuildingPayloads.ConstructionEffect payload) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (payload.stage() == BuildingPayloads.EFFECT_CANCEL) {
            ACTIVE.remove(payload.id());
            return;
        }
        var existing = ACTIVE.get(payload.id());
        byte previousStage = existing == null ? -1 : existing.stage;
        if (existing == null || !existing.dimension.equals(payload.dimension())) {
            existing = new Site(payload, mc.level);
            ACTIVE.put(payload.id(), existing);
        } else {
            existing.update(payload, mc.level);
        }
        if (previousStage != payload.stage() && mc.level.dimension().identifier().equals(payload.dimension())) {
            playStageCue(mc, payload.controller(), payload.stage());
        }
    }

    public static void clear() {
        ACTIVE.clear();
    }

    private static void playStageCue(Minecraft mc, BlockPos controller, byte stage) {
        var level = mc.level;
        if (level == null || mc.player == null) return;
        if (controller.distSqr(mc.player.blockPosition()) > 220.0D * 220.0D) return;
        double x = controller.getX() + 0.5D;
        double y = controller.getY() + 0.5D;
        double z = controller.getZ() + 0.5D;
        switch (stage) {
            case BuildingPayloads.EFFECT_INTRO -> {
                level.playLocalSound(x, y, z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.85F, 1.12F, false);
                level.playLocalSound(x, y, z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.70F, 1.32F, false);
            }
            case BuildingPayloads.EFFECT_CORE_DESCENT -> level.playLocalSound(
                    x, y, z, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.90F, 1.42F, false);
            case BuildingPayloads.EFFECT_COMPLETE -> {
                level.playLocalSound(x, y, z, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.88F, 1.24F, false);
                level.playLocalSound(x, y, z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.95F, 1.50F, false);
            }
            default -> {}
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || ACTIVE.isEmpty()) {
            if (mc.level == null) ACTIVE.clear();
            return;
        }
        var dim = mc.level.dimension().identifier();
        Iterator<Site> it = ACTIVE.values().iterator();
        while (it.hasNext()) {
            var site = it.next();
            if (!site.dimension.equals(dim)) {
                it.remove();
                continue;
            }
            if (!site.tick()) it.remove();
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent.AfterTranslucentBlocks event) {
        if (ACTIVE.isEmpty()) return;
        int effectLevel = ModConfig.DYNAMIC_EFFECT_LEVEL.get();
        if (effectLevel <= 0) return;

        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var dim = mc.level.dimension().identifier();
        Camera camera = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 camPos = camera.position();
        float partial = net.minecraft.client.Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float time = (mc.level.getGameTime() % 24000L) + partial;
        PoseStack poses = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        var visible = new ArrayList<Site>(ACTIVE.size());
        boolean rainVisible = false;
        for (var site : ACTIVE.values()) {
            if (!site.dimension.equals(dim)) continue;
            double maxDist = Math.max(240.0D, site.span * 3.2D);
            site.distanceSqr = site.bounds.distanceToSqr(camPos);
            if (site.distanceSqr > maxDist * maxDist) continue;
            if (!event.getLevelRenderState().cameraRenderState.cullFrustum.isVisible(site.cullBounds)) continue;
            if (site.globalFade(partial) <= 0.01F) continue;
            site.detailed = effectLevel > 1 && site.distanceSqr < 96D * 96D;
            site.skyVisible = event.getLevelRenderState().cameraRenderState.cullFrustum.isVisible(site.skyBounds);
            site.rainFade = site.stage == BuildingPayloads.EFFECT_COMPLETE
                    ? 1F - (site.completeTicks + partial) / 18F : site.globalFade(partial);
            rainVisible |= site.rainFade > .02F;
            visible.add(site);
        }
        if (visible.isEmpty()) return;
        visible.sort(Comparator.comparingDouble(site -> site.distanceSqr));
        poses.pushPose();
        try {
            poses.translate(-camPos.x, -camPos.y, -camPos.z);
            int totalBudget = 2 * (effectLevel > 1 ? FULL_MODEL_LIMIT : REDUCED_MODEL_LIMIT);
            int remaining = totalBudget;
            for (var site : visible) {
                if (site.descendingBlocks.isEmpty()) continue;
                int limit = site.detailed ? FULL_MODEL_LIMIT : REDUCED_MODEL_LIMIT;
                if (site.distanceSqr > 112D * 112D) limit = 0;
                remaining -= renderDescendingBlockModels(mc, poses, buffers, site, partial,
                        event.getLevelRenderState().cameraRenderState.cullFrustum, Math.min(remaining, limit));
            }
            if (remaining < totalBudget) buffers.endBatch();
            for (var site : visible) {
                renderSite(poses, buffers, camera, camPos, site, time, partial, site.detailed);
            }
            buffers.endBatch(OmniRenderLayers.constructionSkySea());
            buffers.endBatch(OmniRenderLayers.constructionStarflare());
            buffers.endBatch(OmniRenderLayers.constructionStarLink());
            if (!rainVisible) return;
            for (int pass = 0; pass < 2; pass++) {
                boolean glow = pass == 1;
                var rain = OmniRenderLayers.starOrreryRain(buffers, glow);
                try (var batch = SingularityShaderVertices.batch(rain)) {
                    for (var site : visible) {
                        if (site.rainFade > .02F) renderCodeRain(poses, rain, glow, site, time, site.rainFade, site.detailed);
                    }
                }
            }
            buffers.endLastBatch();
        } finally {
            poses.popPose();
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }

    private static void renderSite(PoseStack poses, MultiBufferSource.BufferSource buffers,
            Camera camera, Vec3 camPos, Site site, float time, float partial, boolean detailed) {
        float fade = site.globalFade(partial);

        // 2. Overhead Vaulted Deep-Parallax Cosmic Sky Star-Sea canopy (spirals open on intro, closes smoothly on complete)
        if (site.skyVisible) {
            renderSkyStarSea(poses, buffers, camera, site, time, partial, fade, detailed);
        }

        // 3. Adaptive 3D architectural constellation skeleton (dissolves gracefully in a golden shimmer wave on completion)
        renderConstellation(poses, buffers, camera, camPos, site, partial, fade);

        // 4. Crisp sky-entry glints, slender vertical starlight descent filaments, and landing sparkles for descending blocks
        if (!site.descendingBlocks.isEmpty()) {
            renderDescendingTrails(poses, buffers, camera, camPos, site, partial, detailed);
        }

        // 5. Controller Zenith Descent beacon during EFFECT_CORE_DESCENT
        if (site.stage == BuildingPayloads.EFFECT_CORE_DESCENT) {
            renderCoreDescent(poses, buffers, camera, camPos, site, time, partial, fade);
        }

        // 7. Non-pulse Completion Ceremony: Zenith Star Seal + Ascending 3D Starlight Motes lifting toward the closing sky
        if (site.stage == BuildingPayloads.EFFECT_COMPLETE) {
            renderStarlightAscensionFinale(poses, buffers, camera, camPos, site, partial, detailed);
        }
    }

    /** Vaulted deep-parallax Cosmic Sky Star-Sea tearing open overhead in the sky above the building. */
    private static void renderSkyStarSea(PoseStack poses, MultiBufferSource buffers, Camera camera,
            Site site, float time, float partial, float fade, boolean detailed) {
        float open;
        if (site.stage == BuildingPayloads.EFFECT_INTRO) {
            float p = Mth.clamp(site.interpolatedProgress(partial), 0.0F, 1.0F);
            float ease = 1.0F - (1.0F - p) * (1.0F - p) * (1.0F - p);
            open = Mth.clamp(0.06F + 0.94F * ease, 0.06F, 1.0F) * fade;
        } else if (site.stage == BuildingPayloads.EFFECT_COMPLETE) {
            float t = Mth.clamp((site.completeTicks + partial) / (COMPLETE_LIFETIME_TICKS * 0.72F), 0.0F, 1.0F);
            // Smooth cubic spiral closure pulling the nebula into the Zenith Star
            float smooth = t * t * (3.0F - 2.0F * t);
            open = 1.0F - smooth;
        } else {
            open = fade;
        }
        if (open <= 0.008F) return;

        double centerX = site.center.x;
        double centerZ = site.center.z;
        float radius = site.skySeaRadius;
        float arch = site.skySeaArch;
        var out = buffers.getBuffer(OmniRenderLayers.constructionSkySea());
        vaultedSkySeaMesh(poses.last(), out, centerX, site.skyY, centerZ, radius, arch, detailed, open);

        // Subtle suspended 3D diamond star-motes drifting softly right beneath the vaulted cosmic canopy
        if (detailed && open > 0.14F) {
            var starOut = buffers.getBuffer(OmniRenderLayers.constructionStarflare());
            int count = 18;
            float baseSz = Mth.clamp(0.32F + site.span * 0.009F, 0.36F, 1.15F);
            for (int i = 0; i < count; i++) {
                double golden = i * 2.3999632297D + time * 0.0045D * (i % 2 == 0 ? 1.0D : -0.7D);
                double normR = Math.sqrt((i + 0.5D) / count) * 0.76D * open;
                double sx = centerX + Math.cos(golden) * radius * normR;
                double sz = centerZ + Math.sin(golden) * radius * normR;
                double canopyY = site.skyY + arch * (1.0D - normR * normR);
                double sy = canopyY - 0.55D - 0.85D * fract(i * 0.381966D) + Math.sin(time * 0.07D + i) * 0.25D;
                float twinkle = 0.50F + 0.50F * Mth.sin(time * 0.16F + i * 2.3F);
                int rgb = (i % 3 == 0) ? BRIGHT : (i % 2 == 0 ? STAR_CYAN : STAR_GOLD);
                billboardStarQuad(poses, starOut, camera, new Vec3(sx, sy, sz),
                        baseSz * (0.65F + 0.45F * twinkle), rgb, open * twinkle * 0.75F);
            }
        }
    }

    /** Renders real architectural BlockStates descending smoothly from inside the overhead Sky Star-Sea. */
    private static int renderDescendingBlockModels(Minecraft mc, PoseStack poses, MultiBufferSource buffers,
            Site site, float partial, Frustum frustum, int limit) {
        var dispatcher = mc.getModelManager().getBlockStateModelSet();
        var parts = new java.util.ArrayList<net.minecraft.client.renderer.block.dispatch.BlockStateModelPart>();
        var random = net.minecraft.util.RandomSource.create(42);
        var instance = EffectModels.instance(-1, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        int drawn = 0;
        for (var block : site.descendingBlocks) {
            block.modelDrawn = false;
            if (!block.modelCandidate || drawn >= limit) continue;

            float t = Mth.clamp((block.age + partial) / (float) DESCENT_LIFETIME_TICKS, 0.0F, 1.0F);
            // Stop rendering the falling copy right as it seats flush onto the real placed block
            if (t >= 0.96F) continue;

            float inv = 1.0F - t;
            float ease = 1.0F - inv * inv * inv; // Smooth swift emergence -> graceful cushioned landing
            double x = Mth.lerp(ease, block.startX, block.pos.getX() + 0.5D);
            double y = Mth.lerp(ease, block.startY, block.pos.getY() + 0.5D);
            double z = Mth.lerp(ease, block.startZ, block.pos.getZ() + 0.5D);
            if (!frustum.isVisible(new AABB(x - 1, y - 1, z - 1, x + 1, y + 1, z + 1))) continue;
            BlockState state = block.resolveState(mc.level);
            if (state == null || state.getRenderShape() != RenderShape.MODEL) continue;

            float scale = Mth.clamp(0.45F + 0.55F * Mth.clamp(t * 2.6F, 0.0F, 1.0F), 0.45F, 1.0F);
            float tilt = inv * inv * block.tiltDeg;

            poses.pushPose();
            poses.translate(x, y, z);
            if (Math.abs(tilt) > 0.15F) {
                poses.mulPose(Axis.YP.rotationDegrees(tilt));
                poses.mulPose(Axis.XP.rotationDegrees(tilt * 0.35F));
            }
            if (scale < 0.995F) {
                poses.scale(scale, scale, scale);
            }
            poses.translate(-0.5D, -0.5D, -0.5D);
            parts.clear();
            random.setSeed(state.getSeed(block.pos));
            dispatcher.get(state).collectParts(mc.level, block.pos, state, random, parts);
            for (var part : parts) {
                for (int side = 0; side <= 6; side++) {
                    var direction = side == 6 ? null : net.minecraft.core.Direction.from3DDataValue(side);
                    for (var quad : part.getQuads(direction)) {
                        var material = quad.materialInfo();
                        var tint = material.isTinted() ? mc.getBlockColors().getTintSource(state, material.tintIndex()) : null;
                        instance.setColor(tint == null ? -1 : tint.colorInWorld(state, mc.level, block.pos));
                        var layer = material.layer().translucent() ? net.minecraft.client.renderer.Sheets.translucentBlockSheet()
                                : net.minecraft.client.renderer.Sheets.cutoutBlockSheet();
                        buffers.getBuffer(layer).putBakedQuad(poses.last(), quad, instance);
                    }
                }
            }
            poses.popPose();
            block.modelDrawn = true;
            drawn++;
        }
        return drawn;
    }

    /** Crisp sky-sea emergence glints, slender starlight descent filaments, and landing lock-in sparkles. */
    private static void renderDescendingTrails(PoseStack poses, MultiBufferSource buffers, Camera camera,
            Vec3 camPos, Site site, float partial, boolean detailed) {
        VertexConsumer starOut = buffers.getBuffer(OmniRenderLayers.constructionStarflare());
        VertexConsumer linkOut = buffers.getBuffer(OmniRenderLayers.constructionStarLink());

        var pose = poses.last();
        for (var block : site.descendingBlocks) {
            float t = Mth.clamp((block.age + partial) / (float) DESCENT_LIFETIME_TICKS, 0.0F, 1.0F);
            float inv = 1.0F - t;
            float ease = 1.0F - inv * inv * inv;

            double tx = block.pos.getX() + 0.5D;
            double ty = block.pos.getY() + 0.5D;
            double tz = block.pos.getZ() + 0.5D;
            double curX = Mth.lerp(ease, block.startX, tx);
            double curY = Mth.lerp(ease, block.startY, ty);
            double curZ = Mth.lerp(ease, block.startZ, tz);
            int rgb = block.gold ? STAR_GOLD : STAR_CYAN;

            // 1. Crisp sky-sea emergence starflare right where the block pierces out of the nebula
            if (t < 0.45F) {
                float ef = 1.0F - (t / 0.45F);
                billboardStarQuad(poses, starOut, camera, new Vec3(block.startX, block.startY - 0.12D, block.startZ),
                        0.42F + ef * 0.48F, rgb, ef * 0.90F);
            }

            // 2. Slender vertical starlight descent filament trailing behind the falling material toward the Sky Star-Sea
            if (t < 0.94F) {
                float tailT = Mth.clamp(t - 0.28F, 0.0F, 1.0F);
                float tailInv = 1.0F - tailT;
                float tailEase = 1.0F - tailInv * tailInv * tailInv;
                double tailX = Mth.lerp(tailEase, block.startX, tx);
                double tailY = Mth.lerp(tailEase, block.startY, ty);
                double tailZ = Mth.lerp(tailEase, block.startZ, tz);
                if (tailY > curY + 0.25D) {
                    float width = detailed ? 0.028F : 0.022F;
                    cameraFacingRibbon(pose, linkOut, camPos,
                            new Vec3(tailX, tailY, tailZ), new Vec3(curX, curY, curZ),
                            width, 1.0F, rgb, inv * 0.78F);
                }
            }

            // 3. Fallback bright star bead if the block's model isn't available, plus crisp landing lock-in diamond glint
            {
                if (!block.modelDrawn && t < .96F) {
                    billboardStarQuad(poses, starOut, camera, new Vec3(curX, curY, curZ),
                            0.36F + inv * 0.22F, BRIGHT, inv * 0.92F);
                }
                if (t > 0.62F) {
                    float lf = (t - 0.62F) / 0.38F;
                    float pulse = Mth.sin(lf * Mth.PI);
                    billboardStarQuad(poses, starOut, camera, new Vec3(tx, ty, tz),
                            0.35F + pulse * 0.46F, BRIGHT, pulse * 0.92F);
                }
            }
        }
    }

    /** Luminous Zenith Star-Core descending down a celestial conduit from the Sky Star-Sea into the controller. */
    private static void renderCoreDescent(PoseStack poses, MultiBufferSource buffers, Camera camera,
            Vec3 camPos, Site site, float time, float partial, float fade) {
        float p = Mth.clamp(site.interpolatedProgress(partial), 0.0F, 1.0F);
        float ease = p < 0.5F ? 4.0F * p * p * p : 1.0F - (float) Math.pow(-2.0D * p + 2.0D, 3.0D) * 0.5F;

        Vec3 top = new Vec3(site.center.x, site.skyY + site.skySeaArch * 0.55D, site.center.z);
        Vec3 target = Vec3.atCenterOf(site.controller);
        Vec3 corePos = top.lerp(target, ease);

        {
            var linkOut = buffers.getBuffer(OmniRenderLayers.constructionStarLink());
            float w = Mth.clamp(0.045F + site.span * 0.0014F, 0.05F, 0.14F);
            cameraFacingRibbon(poses.last(), linkOut, camPos, top, corePos, w, 1.0F, STAR_GOLD, fade * 0.88F);
            cameraFacingRibbon(poses.last(), linkOut, camPos, corePos, target, w * 0.55F, 1.0F, STAR_CYAN, fade * 0.48F);
        }

        {
            var starOut = buffers.getBuffer(OmniRenderLayers.constructionStarflare());
            float coreSize = Mth.clamp(1.25F + site.span * 0.045F, 1.4F, 3.6F) * (0.85F + 0.35F * p);
            billboardStarQuad(poses, starOut, camera, corePos, coreSize, BRIGHT, fade);
            billboardStarQuad(poses, starOut, camera, corePos, coreSize * 0.58F, STAR_GOLD, fade * 0.95F);

            double orbitR = (1.1D + site.span * 0.025D) * (1.0D - ease * 0.65D);
            for (int i = 0; i < 3; i++) {
                double ang = time * 0.22D + i * (Math.PI * 2.0D / 3.0D);
                Vec3 sat = corePos.add(Math.cos(ang) * orbitR, Math.sin(ang * 1.5D) * 0.35D, Math.sin(ang) * orbitR);
                billboardStarQuad(poses, starOut, camera, sat, coreSize * 0.32F,
                        i % 2 == 0 ? STAR_CYAN : STAR_GOLD, fade * 0.92F);
            }
        }
    }

    /** Adaptive 21-node 4-pointed diamond star constellation + 44 razor-sharp golden star-links. */
    private static void renderConstellation(PoseStack poses, MultiBufferSource buffers, Camera camera,
            Vec3 camPos, Site site, float partial, float fade) {
        Vec3[] nodes = site.starNodes;
        if (nodes == null || nodes.length < 21) return;

        float completeT = site.stage == BuildingPayloads.EFFECT_COMPLETE
                ? Mth.clamp((site.completeTicks + partial) / (COMPLETE_LIFETIME_TICKS * 0.44F), 0.0F, 1.0F)
                : 0.0F;
        if (completeT >= 0.995F) return;

        float introP = site.stage == BuildingPayloads.EFFECT_INTRO
                ? Mth.clamp(site.interpolatedProgress(partial), 0.0F, 1.0F)
                : 1.0F;
        float coreP = site.stage == BuildingPayloads.EFFECT_CORE_DESCENT
                ? Mth.clamp(site.interpolatedProgress(partial), 0.0F, 1.0F)
                : 0.0F;

        float dissolveAlpha = 1.0F - completeT * completeT;
        float harmonicBoost = site.stage == BuildingPayloads.EFFECT_COMPLETE
                ? Mth.sin(completeT * Mth.PI) * 0.35F
                : 0.0F;
        float starBaseSize = Mth.clamp(0.55F + site.span * 0.016F, 0.65F, 2.2F);
        double minY = site.minY;
        double spanY = Math.max(1.0D, site.maxY - site.minY + 1.0D);

        {
            var starOut = buffers.getBuffer(OmniRenderLayers.constructionStarflare());
            for (int i = 0; i < nodes.length; i++) {
                float nodeStart = (i / (float) nodes.length) * 0.55F;
                float appear = Mth.clamp((introP - nodeStart) / 0.25F, 0.0F, 1.0F);
                if (appear <= 0.01F) continue;

                // Bottom-to-top golden harmonic shimmer wave when dissolving on completion
                float hNorm = (float) Mth.clamp((nodes[i].y - minY) / spanY, 0.0D, 1.0D);
                float nodeFade = dissolveAlpha;
                if (site.stage == BuildingPayloads.EFFECT_COMPLETE) {
                    float wave = Mth.clamp(1.0F - Math.abs(hNorm - completeT * 1.15F) * 2.8F, 0.0F, 1.0F);
                    nodeFade = Mth.clamp(dissolveAlpha * (1.0F + wave * 0.65F), 0.0F, 1.0F);
                }

                boolean isMaster = (i == 0);
                float size = isMaster
                        ? starBaseSize * (1.50F + coreP * 2.2F + harmonicBoost) * appear * (0.5F + 0.5F * dissolveAlpha)
                        : starBaseSize * appear * (1.0F + harmonicBoost * 0.6F) * (0.55F + 0.45F * dissolveAlpha);
                float alpha = isMaster
                        ? fade * nodeFade * Math.min(1.0F, appear * 1.1F)
                        : fade * nodeFade * appear * 0.90F;
                int rgb = isMaster ? BRIGHT : (i % 2 == 0 ? STAR_GOLD : STAR_CYAN);
                billboardStarQuad(poses, starOut, camera, nodes[i], size, rgb, alpha);
            }
        }

        {
            var linkOut = buffers.getBuffer(OmniRenderLayers.constructionStarLink());
            var pose = poses.last();
            float halfW = Mth.clamp(0.032F + site.span * 0.0010F, 0.034F, 0.115F) * (1.0F + coreP * 0.30F);
            int rgb = (coreP > 0.35F || harmonicBoost > 0.18F) ? BRIGHT : STAR_GOLD;
            float linkAlpha = fade * dissolveAlpha * (0.78F + coreP * 0.20F + harmonicBoost * 0.22F);

            for (int e = 0; e < CONSTELLATION_EDGES.length; e++) {
                float eStart = 0.18F + (e / (float) CONSTELLATION_EDGES.length) * 0.62F;
                float frac = Mth.clamp((introP - eStart) / 0.22F, 0.0F, 1.0F);
                if (frac <= 0.01F) continue;
                Vec3 a = nodes[CONSTELLATION_EDGES[e][0]];
                Vec3 b = nodes[CONSTELLATION_EDGES[e][1]];
                cameraFacingRibbon(pose, linkOut, camPos, a, b, halfW, frac, rgb, linkAlpha);
            }
        }
    }

    private record RainLane(double x, double z, Vec3 tangent) {}

    private static RainLane[] rainLanes(Site site, boolean detailed) {
        double cx = site.center.x;
        double cz = site.center.z;
        double halfX = (site.maxX - site.minX + 1.0D) * 0.5D + 0.95D;
        double halfZ = (site.maxZ - site.minZ + 1.0D) * 0.5D + 0.95D;
        int perimeterCols = detailed
                ? Mth.clamp((int) Math.round(site.span * 0.78D), 16, 36)
                : Mth.clamp((int) Math.round(site.span * 0.42D), 8, 16);
        var lanes = new RainLane[perimeterCols];
        for (int col = 0; col < perimeterCols; col++) {
            double t = (double) col / perimeterCols;
            double perim = t * 4.0D;
            int side = (int) perim;
            double f = perim - side;
            double jitter = 0.25D * Math.sin(col * 3.71D);
            double x, z;
            Vec3 tangent;
            switch (side) {
                case 0 -> { x = Mth.lerp(f, cx - halfX, cx + halfX); z = cz - halfZ - jitter; tangent = new Vec3(1, 0, 0); }
                case 1 -> { x = cx + halfX + jitter; z = Mth.lerp(f, cz - halfZ, cz + halfZ); tangent = new Vec3(0, 0, 1); }
                case 2 -> { x = Mth.lerp(f, cx + halfX, cx - halfX); z = cz + halfZ + jitter; tangent = new Vec3(-1, 0, 0); }
                default -> { x = cx - halfX - jitter; z = Mth.lerp(f, cz + halfZ, cz - halfZ); tangent = new Vec3(0, 0, -1); }
            }

            lanes[col] = new RainLane(x, z, tangent);
        }
        return lanes;
    }

    /** Vertical 3x5 Star-Signal falling data stream pouring downward from the overhead Sky Star-Sea. */
    private static void renderCodeRain(PoseStack poses, VertexConsumer out, boolean glow,
            Site site, float time, float fade, boolean detailed) {
        double top = site.skyY - 0.35D;
        double bottom = site.minY - 0.1D;
        double spanY = Math.max(6.0D, top - bottom);
        int rows = glow ? 1 : detailed ? 6 : 3;
        double pixel = Mth.clamp(0.085D + site.span * 0.0014D, 0.095D, 0.21D);
        double rowStep = pixel * 7.8D;
        float flowTime = time * 0.05F;
        int tick = (int) Math.floor(flowTime * 4.0D);
        var glyphs = new NativeEffects.Glyphs(poses.last(), out);
        var lanes = detailed ? site.detailedRain : site.simpleRain;
        for (int col = 0; col < lanes.length; col++) {
            var lane = lanes[col];
            double speed = 0.55D + (col % 4) * 0.18D;
            double phase = fract(flowTime * speed * 0.40D + col * 0.16180339D);
            double headY = top - phase * spanY;
            int streamColor = (col % 3 == 0) ? GOLD : CYAN;

            for (int row = 0; row < rows; row++) {
                double y = headY + row * rowStep;
                if (y < bottom || y > top) continue;
                double edge = Math.min(1.0D, Math.min(top - y, y - bottom) / 1.8D);
                int alpha = (int) ((212 - row * 26) * Math.max(0.0D, edge) * fade);
                if (alpha <= 8) continue;

                int mask = StarOrreryCoreEffects.glyphMask(col * 7 + row * 13 + tick);
                int rgb = (row == 0) ? BRIGHT : streamColor;
                glyphs.add(lane.x, y, lane.z, lane.tangent, mask, glow ? pixel * 1.22D : pixel,
                        glow ? streamColor : rgb, glow ? (int) (92 * edge * fade) : alpha);
            }
        }
        glyphs.flush();
    }

    /**
     * Non-Pulse Completion Finale (ZERO ground ring or expanding shockwave!):
     * <ol>
     *   <li>Zenith Star Seal high in the sky as the Sky Star-Sea spirals gracefully shut</li>
     *   <li>Ascending 3D Starlight Motes &amp; gossamer vertical starlight filaments lifting serenely upward
     *       across the entire finished building back toward the closing heavens</li>
     *   <li>Refined crystalline starflare seal at the controller core</li>
     * </ol>
     */
    private static void renderStarlightAscensionFinale(PoseStack poses, MultiBufferSource buffers,
            Camera camera, Vec3 camPos, Site site, float partial, boolean detailed) {
        float t = Mth.clamp((site.completeTicks + partial) / COMPLETE_LIFETIME_TICKS, 0.0F, 1.0F);
        if (t <= 0.004F || t >= 0.996F) return;

        VertexConsumer starOut = buffers.getBuffer(OmniRenderLayers.constructionStarflare());
        VertexConsumer linkOut = buffers.getBuffer(OmniRenderLayers.constructionStarLink());

        Vec3 zenith = new Vec3(site.center.x, site.skyY + site.skySeaArch, site.center.z);
        Vec3 controllerPos = Vec3.atCenterOf(site.controller);

        // 1. Controller crystalline diamond seal glint (t = 0.0 .. 0.44)
        if (t < 0.44F) {
            float cf = t / 0.44F;
            float env = Mth.sin(cf * Mth.PI);
            float sz = Mth.clamp(site.span * 0.11F, 1.8F, 4.8F) * (0.45F + 0.65F * env);
            billboardStarQuad(poses, starOut, camera, controllerPos, sz, BRIGHT, env * 0.95F);
            billboardStarQuad(poses, starOut, camera, controllerPos, sz * 0.55F, STAR_GOLD, env * 0.85F);
        }

        // 2. Radiant Zenith Star condensing as the Sky Star-Sea spirals shut (t = 0.42 .. 0.92)
        if (t > 0.42F && t < 0.92F) {
            float zf = (t - 0.42F) / 0.50F;
            // Fast bloom at closure moment (zf ~ 0.42), then crisp taper to a vanishing pinpoint
            float bloom = zf < 0.42F
                    ? Mth.sin((zf / 0.42F) * (Mth.PI * 0.5F))
                    : (float) Math.pow(1.0F - (zf - 0.42F) / 0.58F, 1.8D);
            float zenithSize = Mth.clamp(site.span * 0.17F, 2.8F, 7.6F) * (0.30F + 0.90F * bloom);
            billboardStarQuad(poses, starOut, camera, zenith, zenithSize, BRIGHT, bloom);
            billboardStarQuad(poses, starOut, camera, zenith, zenithSize * 0.65F, STAR_CYAN, bloom * 0.80F);
        }

        // 3. Ascending 3D Starlight Blessing: crisp 4-pointed diamond star-motes & hair-thin vertical trails
        //    lifting serenely upward from across the entire finished building back toward the closing sky!
        int moteCount = detailed ? 92 : 38;
        double spanX = Math.max(2.0D, site.maxX - site.minX + 1.0D);
        double spanY = Math.max(2.0D, site.maxY - site.minY + 1.0D);
        double spanZ = Math.max(2.0D, site.maxZ - site.minZ + 1.0D);
        double maxAscent = Math.max(7.5D, (site.skyY - site.minY) * 0.72D);
        float moteBaseSz = Mth.clamp(0.30F + site.span * 0.0085F, 0.34F, 1.10F);
        var pose = poses.last();

        for (int i = 0; i < moteCount; i++) {
            // Deterministic quasi-random 3D placement inside the architectural volume
            double hx = fract((i + 1) * 0.7548776662D);
            double hy = fract((i + 1) * 0.5698402909D);
            double hz = fract((i + 1) * 0.4301597090D);
            double bx = site.minX + hx * spanX;
            double by = site.minY + hy * spanY;
            double bz = site.minZ + hz * spanZ;

            // Gentle bottom-to-top staggered launch so starlight lifts in an organic celestial tide
            float delay = (float) (hy * 0.24D + fract(i * 0.6180339D) * 0.12D);
            float life = Mth.clamp((t - delay) / (1.0F - delay), 0.0F, 1.0F);
            if (life <= 0.005F || life >= 0.995F) continue;

            float riseEase = 1.0F - (1.0F - life) * (1.0F - life);
            float fadeIn = Mth.clamp(life / 0.16F, 0.0F, 1.0F);
            float fadeOut = 1.0F - Mth.clamp((life - 0.55F) / 0.45F, 0.0F, 1.0F);
            float alpha = fadeIn * fadeOut;
            if (alpha <= 0.01F) continue;

            double ascent = (0.55D + 0.45D * fract(i * 0.381966D)) * maxAscent;
            double swirlAng = life * 3.4D + i * 2.399963D;
            double swirlRad = (0.28D + 0.55D * fract(i * 0.271828D)) * Math.sin(life * Math.PI);
            // Subtle convergence toward the closing zenith Sky Star-Sea as motes ascend
            double pull = riseEase * 0.28D;
            double mx = Mth.lerp(pull, bx, site.center.x) + Math.cos(swirlAng) * swirlRad;
            double my = by + riseEase * ascent;
            double mz = Mth.lerp(pull, bz, site.center.z) + Math.sin(swirlAng) * swirlRad;

            float twinkle = 0.62F + 0.38F * Mth.sin(t * 20.0F + i * 2.7F);
            int rgb = switch (i % 4) {
                case 0 -> BRIGHT;
                case 1 -> STAR_GOLD;
                case 2 -> STAR_CYAN;
                default -> NEBULA_VIOLET;
            };

            {
                float sz = moteBaseSz * (0.60F + 0.65F * (float) fract(i * 0.1937D)) * (0.45F + 0.55F * alpha);
                billboardStarQuad(poses, starOut, camera, new Vec3(mx, my, mz), sz, rgb, alpha * twinkle);
            }
            if (detailed && (i % 2 == 0)) {
                double trailLen = (1.1D + 1.5D * fract(i * 0.4142D)) * alpha;
                if (trailLen > 0.22D) {
                    cameraFacingRibbon(pose, linkOut, camPos,
                            new Vec3(mx, my - trailLen, mz), new Vec3(mx, my, mz),
                            0.018F, 1.0F, rgb, alpha * twinkle * 0.52F);
                }
            }
        }
    }

    /** Builds a gently arched polar celestial vault mesh overhead so the Sky Star-Sea reads as 3D from every angle. */
    private static void vaultedSkySeaMesh(PoseStack.Pose pose, VertexConsumer out,
            double cx, double baseY, double cz, float radius, float archHeight, boolean detailed, float openParam) {
        int a = Mth.clamp(Math.round(openParam * 255.0F), 1, 254);
        int r = detailed ? 255 : 0, g = (BRIGHT >> 8) & 255, b = BRIGHT & 255;

        for (int ring = 0; ring < SKY_SEA_RINGS; ring++) {
            float nr0 = ring / (float) SKY_SEA_RINGS;
            float nr1 = (ring + 1) / (float) SKY_SEA_RINGS;
            float rad0 = nr0 * radius;
            float rad1 = nr1 * radius;
            float y0 = (float) (baseY + archHeight * (1.0F - nr0 * nr0));
            float y1 = (float) (baseY + archHeight * (1.0F - nr1 * nr1));

            for (int seg = 0; seg < SKY_SEA_SEGMENTS; seg++) {
                float c0 = SKY_COS[seg], s0 = SKY_SIN[seg];
                float c1 = SKY_COS[seg + 1], s1 = SKY_SIN[seg + 1];

                float x00 = (float) cx + c0 * rad0, z00 = (float) cz + s0 * rad0;
                float x10 = (float) cx + c0 * rad1, z10 = (float) cz + s0 * rad1;
                float x11 = (float) cx + c1 * rad1, z11 = (float) cz + s1 * rad1;
                float x01 = (float) cx + c1 * rad0, z01 = (float) cz + s1 * rad0;

                float u00 = 0.5F + 0.5F * c0 * nr0, v00 = 0.5F + 0.5F * s0 * nr0;
                float u10 = 0.5F + 0.5F * c0 * nr1, v10 = 0.5F + 0.5F * s0 * nr1;
                float u11 = 0.5F + 0.5F * c1 * nr1, v11 = 0.5F + 0.5F * s1 * nr1;
                float u01 = 0.5F + 0.5F * c1 * nr0, v01 = 0.5F + 0.5F * s1 * nr0;

                out.addVertex(pose, x00, y0, z00).setUv(u00, v00).setColor(r, g, b, a);
                out.addVertex(pose, x10, y1, z10).setUv(u10, v10).setColor(r, g, b, a);
                out.addVertex(pose, x11, y1, z11).setUv(u11, v11).setColor(r, g, b, a);
                out.addVertex(pose, x01, y0, z01).setUv(u01, v01).setColor(r, g, b, a);
            }
        }
    }

    private static void billboardStarQuad(PoseStack poses, VertexConsumer out, Camera camera,
            Vec3 center, float radius, int rgb, float alpha) {
        if (alpha <= 0.004F || radius <= 0.004F) return;
        int a = Mth.clamp(Math.round(alpha * 255.0F), 1, 255);
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        poses.pushPose();
        poses.translate(center.x, center.y, center.z);
        poses.mulPose(camera.rotation());
        var pose = poses.last();
        out.addVertex(pose, -radius, -radius, 0.0F).setUv(0.0F, 0.0F).setColor(r, g, b, a);
        out.addVertex(pose,  radius, -radius, 0.0F).setUv(1.0F, 0.0F).setColor(r, g, b, a);
        out.addVertex(pose,  radius,  radius, 0.0F).setUv(1.0F, 1.0F).setColor(r, g, b, a);
        out.addVertex(pose, -radius,  radius, 0.0F).setUv(0.0F, 1.0F).setColor(r, g, b, a);
        poses.popPose();
    }

    private static void cameraFacingRibbon(PoseStack.Pose pose, VertexConsumer out, Vec3 camPos,
            Vec3 p0, Vec3 p1, float halfW, float frac, int rgb, float alpha) {
        if (alpha <= 0.004F || frac <= 0.005F) return;
        Vec3 end = frac >= 0.999F ? p1 : p0.lerp(p1, frac);
        Vec3 tangent = end.subtract(p0);
        if (tangent.lengthSqr() < 1.0E-6D) return;
        Vec3 view = camPos.subtract(p0.lerp(end, 0.5D));
        Vec3 side = tangent.cross(view);
        if (side.lengthSqr() < 1.0E-6D) side = tangent.cross(new Vec3(0.0D, 1.0D, 0.0D));
        if (side.lengthSqr() < 1.0E-6D) side = new Vec3(1.0D, 0.0D, 0.0D);
        side = side.normalize().scale(halfW);

        int a = Mth.clamp(Math.round(alpha * 255.0F), 1, 255);
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        Vec3 a0 = p0.subtract(side), b0 = p0.add(side);
        Vec3 a1 = end.subtract(side), b1 = end.add(side);
        out.addVertex(pose, (float) a0.x, (float) a0.y, (float) a0.z).setUv(0.0F, 0.0F).setColor(r, g, b, a);
        out.addVertex(pose, (float) b0.x, (float) b0.y, (float) b0.z).setUv(0.0F, 1.0F).setColor(r, g, b, a);
        out.addVertex(pose, (float) b1.x, (float) b1.y, (float) b1.z).setUv(frac, 1.0F).setColor(r, g, b, a);
        out.addVertex(pose, (float) a1.x, (float) a1.y, (float) a1.z).setUv(frac, 0.0F).setColor(r, g, b, a);
    }

    private static double fract(double value) {
        return value - Math.floor(value);
    }

    private static final class DescendingBlock {
        final BlockPos pos;
        final double startX;
        final double startY;
        final double startZ;
        final float tiltDeg;
        final boolean gold;
        final boolean modelCandidate;
        boolean modelDrawn;
        BlockState state;
        int age;

        DescendingBlock(BlockPos pos, Site site, boolean modelCandidate) {
            this.pos = pos.immutable();
            this.modelCandidate = modelCandidate;
            long h = pos.asLong() * 0x9E3779B97F4A7C15L;
            double driftAngle = ((h & 0xFFFFL) / 65535.0D) * Math.PI * 2.0D;
            double driftDist = 0.18D + (((h >>> 16) & 0xFFL) / 255.0D) * 0.42D;
            this.startX = pos.getX() + 0.5D + Math.cos(driftAngle) * driftDist;
            this.startZ = pos.getZ() + 0.5D + Math.sin(driftAngle) * driftDist;
            this.startY = Math.max(pos.getY() + 4.5D, site.skyYAt(this.startX, this.startZ) - 0.15D);
            this.tiltDeg = ((((h >>> 24) & 0xFFL) / 255.0F) - 0.5F) * 32.0F;
            this.gold = ((h >>> 32) & 1L) == 0L;
        }

        BlockState resolveState(Level level) {
            if ((this.state == null || this.state.isAir()) && level != null && level.isLoaded(pos)) {
                BlockState s = level.getBlockState(pos);
                if (!s.isAir()) {
                    this.state = s;
                }
            }
            return this.state;
        }
    }

    private static final class Site {
        final Identifier dimension;
        BlockPos controller;
        int minX, minY, minZ, maxX, maxY, maxZ;
        AABB bounds;
        AABB cullBounds;
        AABB skyBounds;
        Vec3 center;
        float span;
        double skyY;
        float skySeaRadius;
        float skySeaArch;
        double distanceSqr;
        boolean detailed;
        boolean skyVisible;
        float rainFade;
        Vec3[] starNodes;
        RainLane[] simpleRain, detailedRain;
        byte stage;
        float prevProgress;
        float targetProgress;
        int ageTicks;
        int staleTicks;
        int completeTicks;
        final Deque<DescendingBlock> descendingBlocks = new ArrayDeque<>();

        Site(BuildingPayloads.ConstructionEffect payload, Level level) {
            this.dimension = payload.dimension();
            applyGeometry(payload);
            this.stage = payload.stage();
            this.prevProgress = payload.progress();
            this.targetProgress = payload.progress();
            addDescendingBlocks(payload.flashes(), level);
        }

        void update(BuildingPayloads.ConstructionEffect payload, Level level) {
            applyGeometry(payload);
            if (payload.stage() != this.stage) {
                this.stage = payload.stage();
                this.prevProgress = payload.progress();
                if (this.stage == BuildingPayloads.EFFECT_COMPLETE) this.completeTicks = 0;
            }
            this.targetProgress = payload.progress();
            this.staleTicks = 0;
            addDescendingBlocks(payload.flashes(), level);
        }

        private void applyGeometry(BuildingPayloads.ConstructionEffect payload) {
            boolean geomChanged = starNodes == null
                    || !payload.controller().equals(this.controller)
                    || minX != payload.minX() || minY != payload.minY() || minZ != payload.minZ()
                    || maxX != payload.maxX() || maxY != payload.maxY() || maxZ != payload.maxZ();
            if (!geomChanged) return;
            this.controller = payload.controller();
            this.minX = payload.minX();
            this.minY = payload.minY();
            this.minZ = payload.minZ();
            this.maxX = payload.maxX();
            this.maxY = payload.maxY();
            this.maxZ = payload.maxZ();
            this.bounds = new AABB(minX, minY, minZ, maxX + 1.0D, maxY + 1.0D, maxZ + 1.0D);
            this.center = bounds.getCenter();
            this.span = Math.max(1.0F, Math.max(maxX - minX + 1, Math.max(maxY - minY + 1, maxZ - minZ + 1)));
            this.skyY = maxY + Mth.clamp(span * 0.28D, 7.5D, 18.0D);
            this.skySeaRadius = Math.max(12.5F, span * 0.96F);
            this.skySeaArch = Mth.clamp(skySeaRadius * 0.14F, 1.8F, 4.5F);
            this.skyBounds = new AABB(center.x - skySeaRadius, skyY - 4D, center.z - skySeaRadius,
                    center.x + skySeaRadius, skyY + skySeaArch + 2D, center.z + skySeaRadius);

            double padXZ = Math.max(18.0D, skySeaRadius + 4.0D);
            this.cullBounds = new AABB(
                    minX - padXZ, minY - 4.0D, minZ - padXZ,
                    maxX + 1.0D + padXZ, skyY + skySeaArch + 8.0D, maxZ + 1.0D + padXZ);
            this.starNodes = buildConstellationNodes();
            simpleRain = rainLanes(this, false);
            detailedRain = rainLanes(this, true);
        }

        double skyYAt(double worldX, double worldZ) {
            double dx = worldX - center.x;
            double dz = worldZ - center.z;
            double nr = Math.min(1.0D, Math.hypot(dx, dz) / Math.max(1.0D, skySeaRadius));
            return skyY + skySeaArch * (1.0D - nr * nr);
        }

        private Vec3[] buildConstellationNodes() {
            double cx = center.x, cz = center.z;
            double hx = Math.max(2.0D, (maxX - minX + 1.0D) * 0.5D);
            double hz = Math.max(2.0D, (maxZ - minZ + 1.0D) * 0.5D);
            double yBase = minY + 0.45D;
            double yMid = Mth.lerp(0.46D, minY, maxY + 1.0D);
            double yUpper = Mth.lerp(0.84D, minY, maxY + 1.0D);
            double yCrown = maxY + 1.15D;

            double o1 = 0.96D, o2 = 0.46D;
            double cMid = 0.74D, cCrown = 0.48D;
            return new Vec3[]{
                    Vec3.atCenterOf(controller),                                     // 0: Master Star
                    new Vec3(cx - hx * o1, yBase, cz - hz * o2),                     // 1..8: Octagonal base stars
                    new Vec3(cx - hx * o2, yBase, cz - hz * o1),
                    new Vec3(cx + hx * o2, yBase, cz - hz * o1),
                    new Vec3(cx + hx * o1, yBase, cz - hz * o2),
                    new Vec3(cx + hx * o1, yBase, cz + hz * o2),
                    new Vec3(cx + hx * o2, yBase, cz + hz * o1),
                    new Vec3(cx - hx * o2, yBase, cz + hz * o1),
                    new Vec3(cx - hx * o1, yBase, cz + hz * o2),
                    new Vec3(cx - hx * cMid, yMid, cz - hz * cMid),                  // 9..12: Mid corner stars
                    new Vec3(cx + hx * cMid, yMid, cz - hz * cMid),
                    new Vec3(cx + hx * cMid, yMid, cz + hz * cMid),
                    new Vec3(cx - hx * cMid, yMid, cz + hz * cMid),
                    new Vec3(cx - hx * cMid, yUpper, cz - hz * cMid),                // 13..16: Upper corner stars
                    new Vec3(cx + hx * cMid, yUpper, cz - hz * cMid),
                    new Vec3(cx + hx * cMid, yUpper, cz + hz * cMid),
                    new Vec3(cx - hx * cMid, yUpper, cz + hz * cMid),
                    new Vec3(cx - hx * cCrown, yCrown, cz),                          // 17..20: Crown diamond stars
                    new Vec3(cx, yCrown, cz - hz * cCrown),
                    new Vec3(cx + hx * cCrown, yCrown, cz),
                    new Vec3(cx, yCrown, cz + hz * cCrown)
            };
        }

        private void addDescendingBlocks(java.util.List<BlockPos> positions, Level level) {
            int quality = ModConfig.DYNAMIC_EFFECT_LEVEL.get();
            if (positions.isEmpty() || quality == 0 || !dimension.equals(level.dimension().identifier())) return;
            int samples = Math.min(positions.size(), quality > 1 ? MAX_DESCENDING_PER_SITE / DESCENT_LIFETIME_TICKS : 3);
            int models = Math.min(samples, quality > 1 ? FULL_MODEL_LIMIT / DESCENT_LIFETIME_TICKS : 1);
            for (int index = 0; index < samples; index++) {
                var pos = positions.get(index * positions.size() / samples);
                if (descendingBlocks.size() >= MAX_DESCENDING_PER_SITE) descendingBlocks.pollFirst();
                descendingBlocks.addLast(new DescendingBlock(pos, this, index * models % samples < models));
            }
        }

        boolean tick() {
            ageTicks++;
            prevProgress = Mth.lerp(0.35F, prevProgress, targetProgress);
            if (ModConfig.DYNAMIC_EFFECT_LEVEL.get() == 0) descendingBlocks.clear();
            Iterator<DescendingBlock> it = descendingBlocks.iterator();
            while (it.hasNext()) {
                var block = it.next();
                if (++block.age >= DESCENT_LIFETIME_TICKS) it.remove();
            }
            if (stage == BuildingPayloads.EFFECT_COMPLETE) {
                return ++completeTicks < COMPLETE_LIFETIME_TICKS;
            }
            return ++staleTicks < STALE_TIMEOUT_TICKS;
        }

        float interpolatedProgress(float partial) {
            return Mth.lerp(partial * 0.35F, prevProgress, targetProgress);
        }

        float globalFade(float partial) {
            if (stage == BuildingPayloads.EFFECT_COMPLETE) return 1.0F;
            float in = Mth.clamp((ageTicks + partial) / 8.0F, 0.0F, 1.0F);
            float staleFade = staleTicks > STALE_TIMEOUT_TICKS - 20
                    ? Mth.clamp((STALE_TIMEOUT_TICKS - (staleTicks + partial)) / 20.0F, 0.0F, 1.0F)
                    : 1.0F;
            return in * staleFade;
        }
    }
}
