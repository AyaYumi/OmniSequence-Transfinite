package com.atir.molecularmanipulator.client.render;

import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.client.resources.model.geometry.UnbakedGeometry;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.neoforged.neoforge.client.model.UnbakedModelLoader;

public record AutoCrafterGlowGeometry(TextureSlots.Data textureSlots) implements UnbakedModel {
    public static final UnbakedModelLoader<AutoCrafterGlowGeometry> LOADER =
            (json, context) -> new AutoCrafterGlowGeometry(TextureSlots.parseTextureMap(json.getAsJsonObject("textures")));

    @Override public UnbakedGeometry geometry() {
        return (slots, baker, state, name) -> new AutoCrafterGlowBakedModel(
                baker.materials().resolveSlot(slots, "base", name).sprite(),
                baker.materials().resolveSlot(slots, "glow", name).sprite()).bake();
    }
}
