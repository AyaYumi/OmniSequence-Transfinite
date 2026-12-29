package com.atir.molecularmanipulator.client.render.ctm;

import com.atir.molecularmanipulator.MolecularManipulator;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;

@EventBusSubscriber(modid = MolecularManipulator.MOD_ID, value = Dist.CLIENT)
public final class MatterConnectedModels {
    private static volatile MatterConnectedModel.LookupContext pendingContext;

    private MatterConnectedModels() {
    }

    @SubscribeEvent
    public static void modifyBakingResult(ModelEvent.ModifyBakingResult event) {
        pendingContext = null;
        var top = Identifier.fromNamespaceAndPath(MolecularManipulator.MOD_ID, "block/matter_fabrication_casing_top");
        var jade = Identifier.fromNamespaceAndPath(MolecularManipulator.MOD_ID, "block/singularity/jade");
        var fillerSprites = Map.of(top, event.getTextureGetter().apply(top),
                jade, event.getTextureGetter().apply(jade));
        // The Minecraft lookup is deferred until chunk/preview rendering; baking reads only its event registry.
        var context = new MatterConnectedModel.LookupContext(
                state -> Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state),
                fillerSprites::get);
        Map<BlockStateModel, MatterConnectedModel> wrappers = new IdentityHashMap<>();
        event.getBakingResult().blockStateModels().replaceAll((state, model) -> {
            var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
            if (!id.getNamespace().equals(MolecularManipulator.MOD_ID)
                    || !(id.getPath().startsWith("matter_fabrication_")
                    || id.getPath().startsWith("singularity_")
                    || id.getPath().equals("molecular_manipulator"))
                    || model instanceof MatterConnectedModel) return model;
            return wrappers.computeIfAbsent(model, original -> new MatterConnectedModel(original, context));
        });
        if (!wrappers.isEmpty()) pendingContext = context;
    }

    @SubscribeEvent
    public static void bakingCompleted(ModelEvent.BakingCompleted event) {
        var completed = pendingContext;
        pendingContext = null;
        // Publish during the render-thread apply phase; its block-state cache swap follows in the same apply.
        if (completed != null) MatterConnectedModel.installed(completed);
    }
}
