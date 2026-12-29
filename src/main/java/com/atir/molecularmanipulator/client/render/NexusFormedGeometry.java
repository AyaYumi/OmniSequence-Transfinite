package com.atir.molecularmanipulator.client.render;

import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.client.resources.model.geometry.UnbakedGeometry;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.neoforged.neoforge.client.model.UnbakedModelLoader;

public record NexusFormedGeometry(TextureSlots.Data textureSlots) implements UnbakedModel {
    public static final UnbakedModelLoader<NexusFormedGeometry> LOADER =
            (json, context) -> new NexusFormedGeometry(TextureSlots.parseTextureMap(json.getAsJsonObject("textures")));

    @Override public UnbakedGeometry geometry() {
        return (slots, baker, state, name) -> new NexusFormedBakedModel(
                baker.materials().resolveSlot(slots, "ring_corner", name).sprite(),
                baker.materials().resolveSlot(slots, "ring_side_hor", name).sprite(),
                baker.materials().resolveSlot(slots, "ring_side_ver", name).sprite(),
                baker.materials().resolveSlot(slots, "light_base", name).sprite(),
                baker.materials().resolveSlot(slots, "light", name).sprite()).bake(java.util.EnumSet.noneOf(net.minecraft.core.Direction.class), true);
    }
}
