package com.atir.molecularmanipulator.client.render;

import com.atir.molecularmanipulator.MolecularManipulator;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

@EventBusSubscriber(modid = MolecularManipulator.MOD_ID, value = Dist.CLIENT)
public final class EffectModels {
    private static final Map<Identifier, StandaloneModelKey<QuadCollection>> KEYS = new HashMap<>();

    private EffectModels() {}

    @SubscribeEvent public static void loaders(ModelEvent.RegisterLoaders event) {
        event.register(MolecularManipulator.id("nexus_formed"), NexusFormedGeometry.LOADER);
        event.register(MolecularManipulator.id("auto_crafter_glow"), AutoCrafterGlowGeometry.LOADER);
    }

    @SubscribeEvent public static void nexus(ModelEvent.ModifyBakingResult event) {
        var textures = event.getTextureGetter();
        var nexus = new NexusFormedBakedModel(
                textures.apply(MolecularManipulator.id("block/nexus_formed/ring_corner")),
                textures.apply(MolecularManipulator.id("block/nexus_formed/ring_side_hor")),
                textures.apply(MolecularManipulator.id("block/nexus_formed/ring_side_ver")),
                textures.apply(MolecularManipulator.id("block/nexus_formed/light_base")),
                textures.apply(MolecularManipulator.id("block/transfinite_compute_nexus_light")));
        var id = MolecularManipulator.id("transfinite_compute_nexus");
        event.getBakingResult().blockStateModels().replaceAll((state, model) ->
                net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(id) ? nexus : model);
    }

    @SubscribeEvent public static void standalone(ModelEvent.RegisterStandalone event) {
        register(event, StarSeaCalculationModel.SHELL);
        register(event, StarSeaCalculationModel.GLASS);
        for (String form : StarOrreryRenderer.FORMS) {
            for (String part : StarOrreryRenderer.PARTS) register(event, StarOrreryRenderer.model(form, part));
            for (int ring = 1; ring <= 9; ring++) register(event, StarOrreryRenderer.model(form, "ring_" + ring));
        }
    }

    private static void register(ModelEvent.RegisterStandalone event, Identifier id) {
        event.register(KEYS.computeIfAbsent(id, key -> new StandaloneModelKey<>(key::toString)),
                SimpleUnbakedStandaloneModel.quadCollection(id));
    }

    static QuadCollection get(Identifier id) {
        var key = KEYS.get(id);
        if (key == null) return QuadCollection.EMPTY;
        var result = Minecraft.getInstance().getModelManager().getStandaloneModel(key);
        return result == null ? QuadCollection.EMPTY : result;
    }

    static ItemStackRenderState item(ItemStack stack) {
        var mc = Minecraft.getInstance();
        var state = new ItemStackRenderState();
        mc.getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.FIXED, mc.level, null, 0);
        return state;
    }

    static void submitItem(ItemStack stack, PoseStack poses, int light, int overlay) {
        item(stack).submit(poses, Minecraft.getInstance().gameRenderer.getSubmitNodeStorage(), light, overlay, 0);
    }

    static QuadInstance instance(int color, int light, int overlay) {
        var instance = new QuadInstance();
        instance.setColor(color);
        instance.setLightCoords(light);
        instance.setOverlayCoords(overlay);
        return instance;
    }
}
