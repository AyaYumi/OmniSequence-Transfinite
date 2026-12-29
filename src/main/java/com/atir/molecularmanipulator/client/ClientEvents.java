package com.atir.molecularmanipulator.client;

import appeng.client.InitScreens;
import com.atir.molecularmanipulator.registry.SimulationLanternContent;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterConditionalItemModelPropertyEvent;
import appeng.client.api.AEKeyRendering;
import com.atir.molecularmanipulator.MolecularManipulator;
import com.atir.molecularmanipulator.ae2.StarSignalKey;
import com.atir.molecularmanipulator.ae2.StarSignalKeyType;
import com.atir.molecularmanipulator.client.render.StarOrreryRenderer;
import com.atir.molecularmanipulator.client.render.OmniRenderLayers;
import com.atir.molecularmanipulator.client.render.SingularityWhiteHoleRenderer;
import com.atir.molecularmanipulator.client.render.CosmicSingularityRenderer;
import com.atir.molecularmanipulator.client.render.CosmicSingularityPostRenderer;
import com.atir.molecularmanipulator.client.render.StarSignalRenderer;
import com.atir.molecularmanipulator.menu.MolecularManipulatorMenu;
import com.atir.molecularmanipulator.registry.ModContent;
import com.atir.molecularmanipulator.registry.SingularityContent;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;

@EventBusSubscriber(modid = MolecularManipulator.MOD_ID, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {
    }

    @SubscribeEvent
    public static void clientSetup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
        event.enqueueWork(() -> com.atir.molecularmanipulator.network.StarOrreryRepairPayloads.setHandler(
                StarOrreryRepairPreviewClient::receive));
        event.enqueueWork(() -> net.neoforged.fml.ModList.get().getModContainerById(MolecularManipulator.MOD_ID)
                .ifPresent(container -> container.registerExtensionPoint(
                        net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
                        (minecraft, parent) -> new net.neoforged.neoforge.client.gui.ConfigurationScreen(container, parent))));
        event.enqueueWork(SingularityRenderCompatibility::initialize);
        event.enqueueWork(() -> com.atir.molecularmanipulator.network.BuildingPayloads.setConstructionEffectHandler(effect -> {
            StarChartClient.constructionProgress(effect);
            com.atir.molecularmanipulator.client.render.ConstructionMatrixRenderer.receive(effect);
        }));
        event.enqueueWork(() -> com.atir.molecularmanipulator.network.WarpScreenPayload.setClientHandler(
                com.atir.molecularmanipulator.client.render.WarpTransitionOverlay::begin));
        event.enqueueWork(() -> com.atir.molecularmanipulator.network.DetachedSignalTimePayload.setClientHandler(
                DetachedSignalClientTime::receive));
        event.enqueueWork(() -> com.atir.molecularmanipulator.network.LanternPayloads.setClientHandler(LanternClient::receive));
        event.enqueueWork(() -> AEKeyRendering.register(
                StarSignalKeyType.INSTANCE,
                StarSignalKey.class,
                new StarSignalRenderer()));
    }

    @SubscribeEvent
    public static void registerFluidExtensions(
            net.neoforged.neoforge.client.event.RegisterFluidModelsEvent event) {
        SingularityFluidClient.registerExtensions(event);
    }

    @SubscribeEvent
    public static void registerPreview(net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent event) {
        if (net.neoforged.fml.ModList.get().isLoaded("jei")) {
            com.atir.molecularmanipulator.integration.jei.InteractiveStructurePreviewWidget.registerPreview(event);
        }
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        InitScreens.register(event, ModContent.BUILDING_ACCESS_TERMINAL_MENU.get(), BuildingTerminalScreen::new,
                "/screens/building_access_terminal.json");
        InitScreens.register(event, MolecularManipulatorMenu.TYPE, MolecularManipulatorScreen::new,
                "/screens/molecular_manipulator.json");
        InitScreens.register(event, ModContent.MOLECULAR_AUTO_CRAFTER_MENU.get(),
                MolecularAutoCrafterScreen::new, "/screens/molecular_auto_crafter.json");
        InitScreens.register(event, ModContent.MOLECULAR_AUTO_CRAFTER_CONFIG_MENU.get(),
                MolecularAutoCrafterConfigScreen::new, "/screens/molecular_auto_crafter_config.json");
        InitScreens.register(event, ModContent.MOLECULAR_CENTER_MENU.get(), MolecularCenterScreen::new,
                "/screens/molecular_center.json");
        InitScreens.register(event, ModContent.OMNI_COMPUTATION_MENU.get(), OmniComputationScreen::new,
                "/screens/omni_computation.json");
        InitScreens.register(event, ModContent.STAR_COMPUTATION_ENGINE_MENU.get(), StarComputationEngineScreen::new,
                "/screens/star_computation_engine.json");
        InitScreens.register(event, ModContent.MATTER_FABRICATION_MENU.get(), MatterFabricationScreen::new,
                "/screens/matter_fabrication.json");
        InitScreens.register(event, SingularityContent.MENU.get(), SingularityScreen::new, "/screens/event_horizon_singularity_hub.json");
        InitScreens.register(event, ModContent.MATTER_FABRICATION_PORT_MENU.get(), MatterFabricationPortScreen::new,
                "/screens/matter_fabrication_port.json");
        InitScreens.register(event, ModContent.MATTER_FABRICATION_PATTERN_ASSEMBLY_MENU.get(),
                MatterFabricationPatternAssemblyScreen::new,
                "/screens/matter_fabrication_pattern_assembly.json");
    }

    @SubscribeEvent
    public static void registerItemProperties(RegisterConditionalItemModelPropertyEvent event) {
        event.register(MolecularManipulator.id("lit"), LanternLit.CODEC);
    }

    private record LanternLit() implements ConditionalItemModelProperty {
        static final MapCodec<LanternLit> CODEC = MapCodec.unit(new LanternLit());

        @Override public MapCodec<LanternLit> type() { return CODEC; }

        @Override public boolean get(ItemStack stack, ClientLevel level, LivingEntity owner, int seed,
                ItemDisplayContext displayContext) {
            return SimulationLanternContent.isLit(stack);
        }
    }

    @SubscribeEvent
    public static void registerConstructionBuffers(RegisterRenderBuffersEvent event) {
        event.registerRenderBuffer(OmniRenderLayers.constructionSkySea());
        event.registerRenderBuffer(OmniRenderLayers.constructionStarflare());
        event.registerRenderBuffer(OmniRenderLayers.constructionStarLink());
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModContent.STAR_COMPUTATION_ENGINE_CORE_BE.get(), StarOrreryRenderer::new);
        event.registerBlockEntityRenderer(com.atir.molecularmanipulator.registry.StarSeaCalculationContent.BLOCK_ENTITY.get(),
                com.atir.molecularmanipulator.client.render.StarSeaCalculationRenderer::new);
        event.registerBlockEntityRenderer(com.atir.molecularmanipulator.registry.WarpContent.WARP_PAD_BE.get(),
                com.atir.molecularmanipulator.client.render.EndWarpPadRenderer::new);
        event.registerBlockEntityRenderer(ModContent.GHOST_MATTER_BE.get(), GhostMatterRenderer::new);
        event.registerBlockEntityRenderer(SingularityContent.CORE_BE.get(), SingularityCoreRenderer::new);
        event.registerBlockEntityRenderer(ModContent.COSMIC_SINGULARITY_BE.get(), CosmicSingularityRenderer::new);
        event.registerBlockEntityRenderer(SingularityContent.CONTROLLER_BE.get(), SingularityRenderer::new);
        event.registerEntityRenderer(SingularityContent.ASSEMBLY.get(), SingularityAssemblyRenderer::new);
        event.registerBlockEntityRenderer(ModContent.MOLECULAR_CENTER_CONTROLLER_BE.get(),
                MolecularCenterRenderer::new);
        event.registerBlockEntityRenderer(ModContent.OMNI_COMPUTATION_CONTROLLER_BE.get(),
                OmniComputationRenderer::new);
        event.registerBlockEntityRenderer(ModContent.MATTER_FABRICATION_CONTROLLER_BE.get(),
                MatterFabricationRenderer::new);
    }

    @SubscribeEvent
    public static void registerReloadListeners(AddClientReloadListenersEvent event) {
        event.addListener(MolecularManipulator.id("client_resources"), (ResourceManagerReloadListener) resourceManager -> {
            com.atir.molecularmanipulator.client.gui.theme.OsqSpriteRenderer.clear();
            com.atir.molecularmanipulator.client.gui.theme.OsqFonts.clearInkMetrics();
            com.atir.molecularmanipulator.client.render.EarlyFrameGeometry.clear();
            com.atir.molecularmanipulator.client.render.ParallelEffectGeometry.clear();
            com.atir.molecularmanipulator.client.render.GpuEffectLayers.clear();
            StarOrreryRenderer.clear();
            com.atir.molecularmanipulator.client.render.StarSeaCalculationModel.clear();
            StarSeaCalculationPlacementPreview.clear();
            com.atir.molecularmanipulator.client.render.StarOrreryNebulaRenderer.release();
            StarChartClient.onResourceReload();
            StarOrreryRepairPreviewClient.clear();
            SingularityAssemblyRenderer.clear();
            SingularityWhiteHoleRenderer.release();
            CosmicSingularityPostRenderer.release();
            com.atir.molecularmanipulator.client.render.LanternSimulationRenderer.release();
            com.atir.molecularmanipulator.client.render.GhostMatterExposureRenderer.release();
        });
    }
}
