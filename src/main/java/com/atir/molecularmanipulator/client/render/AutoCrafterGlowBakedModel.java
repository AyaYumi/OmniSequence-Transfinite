package com.atir.molecularmanipulator.client.render;

import appeng.client.render.CubeBuilder;
import java.util.EnumSet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;

record AutoCrafterGlowBakedModel(TextureAtlasSprite base, TextureAtlasSprite glow) {
    QuadCollection bake() {
        var quads = new QuadCollection.Builder();
        for (var side : Direction.values()) {
            var builder = new CubeBuilder(quad -> quads.addCulledFace(side, quad));
            builder.setDrawFaces(EnumSet.of(side));
            builder.setTexture(base);
            builder.addCube(0, 0, 0, 16, 16, 16);
            builder.setEmissiveMaterial(true);
            builder.setTexture(new Material.Baked(glow, true));
            builder.addCube(-0.01F, -0.01F, -0.01F, 16.01F, 16.01F, 16.01F);
        }
        return quads.build();
    }
}
