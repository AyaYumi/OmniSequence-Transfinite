package com.atir.molecularmanipulator.client.render;

import appeng.blockentity.crafting.CraftingCubeModelData;
import appeng.block.crafting.AbstractCraftingUnitBlock;
import appeng.client.render.CubeBuilder;
import com.atir.molecularmanipulator.client.render.NexusFormedLayout.Box;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;

public final class NexusFormedBakedModel implements DynamicBlockStateModel {
    private final TextureAtlasSprite ringCorner;
    private final TextureAtlasSprite ringHor;
    private final TextureAtlasSprite ringVer;
    private final TextureAtlasSprite lightBase;
    private final TextureAtlasSprite light;

    public NexusFormedBakedModel(TextureAtlasSprite ringCorner, TextureAtlasSprite ringHor,
            TextureAtlasSprite ringVer, TextureAtlasSprite lightBase, TextureAtlasSprite light) {
        this.ringCorner = ringCorner;
        this.ringHor = ringHor;
        this.ringVer = ringVer;
        this.lightBase = lightBase;
        this.light = light;
    }

    @Override public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
            List<BlockStateModelPart> parts) {
        var connections = level.getModelData(pos).get(CraftingCubeModelData.CONNECTIONS);
        if (connections == null) connections = EnumSet.noneOf(Direction.class);
        boolean powered = state.getValueOrElse(AbstractCraftingUnitBlock.POWERED, false);
        parts.add(new SimpleModelWrapper(bake(connections, powered), false, particleMaterial()));
    }

    QuadCollection bake(EnumSet<Direction> connections, boolean powered) {
        var quads = new QuadCollection.Builder();
        for (var side : Direction.values()) {
            var builder = new CubeBuilder(quad -> quads.addCulledFace(side, quad));
            bakeSide(builder, connections, side, powered);
        }
        return quads.build();
    }

    private void bakeSide(CubeBuilder builder, EnumSet<Direction> connections, Direction side, boolean powered) {
        builder.setDrawFaces(EnumSet.of(side));
        builder.setTexture(ringCorner);
        for (Box box : NexusFormedLayout.corners(side, connections)) add(builder, box);
        for (var stripe : NexusFormedLayout.stripes(side, connections)) {
            builder.setTexture(stripe.vertical() ? ringVer : ringHor);
            add(builder, stripe.box());
        }
        Box inner = NexusFormedLayout.inner(side, connections);
        builder.setTexture(lightBase);
        add(builder, inner);
        builder.setEmissiveMaterial(powered);
        builder.setTexture(light);
        add(builder, inner);
        builder.setEmissiveMaterial(false);
    }

    private static void add(CubeBuilder builder, Box box) {
        builder.addCube(box.x1(), box.y1(), box.z1(), box.x2(), box.y2(), box.z2());
    }

    @Override public Material.Baked particleMaterial() { return new Material.Baked(ringCorner, false); }
    @Override public int materialFlags() { return light.contents().isAnimated() ? 2 : 0; }
}
