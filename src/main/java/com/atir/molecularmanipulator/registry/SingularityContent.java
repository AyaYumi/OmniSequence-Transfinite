package com.atir.molecularmanipulator.registry;

import com.atir.molecularmanipulator.block.SingularityCoreBlock;
import com.atir.molecularmanipulator.block.SingularityPartBlock;
import com.atir.molecularmanipulator.block.SingularitySpireBlock;
import com.atir.molecularmanipulator.blockentity.SingularityCoreBlockEntity;
import com.atir.molecularmanipulator.item.SingularityBlockItem;
import java.util.List;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

/** The Singularity building palette. Production and multiblock rules are added separately. */
public final class SingularityContent {
    public static final DeferredBlock<com.atir.molecularmanipulator.block.SingularityControllerBlock> CONTROLLER =
            ModContent.BLOCKS.registerBlock("event_horizon_singularity_hub", props -> new com.atir.molecularmanipulator.block.SingularityControllerBlock(props), () -> properties(9));
    public static final DeferredBlock<com.atir.molecularmanipulator.block.SingularityControllerBlock> COMPACT =
            ModContent.BLOCKS.registerBlock("compact_singularity_hub", props -> new com.atir.molecularmanipulator.block.SingularityControllerBlock(props), () -> properties(12));
    public static final DeferredBlock<Block> CASING = ModContent.BLOCKS.registerBlock("singularity_base_casing", props -> new Block(props), () -> properties(0));
    public static final DeferredBlock<Block> GILDED = ModContent.BLOCKS.registerBlock("gravity_gilded_block", props -> new Block(props), () -> properties(0));
    public static final DeferredBlock<RotatedPillarBlock> PILLAR = ModContent.BLOCKS.registerBlock("spacetime_anchor_pillar", props -> new RotatedPillarBlock(props), () -> properties(0));
    public static final DeferredBlock<SingularityPartBlock> RING = part("singularity_ring_track", 5, SingularityPartBlock.Effect.NONE);
    public static final DeferredBlock<TransparentBlock> GLASS = ModContent.BLOCKS.registerBlock("event_horizon_lens", props -> new TransparentBlock(
            props.strength(6.0F, 1800.0F).sound(SoundType.GLASS).noOcclusion()
                    .isViewBlocking((state, level, pos) -> false).isSuffocating((state, level, pos) -> false)), () -> properties(0));
    public static final DeferredBlock<RotatedPillarBlock> CONDUIT = ModContent.BLOCKS.registerBlock("event_horizon_flux_pillar", props -> new RotatedPillarBlock(props), () -> properties(10));
    public static final DeferredBlock<SingularityPartBlock> COLLECTION_NODE = part("black_hole_capture_node", 10, SingularityPartBlock.Effect.GATHER);
    public static final DeferredBlock<SingularityCoreBlock> CORE = ModContent.BLOCKS.registerBlock("white_hole_resource_core", props -> new SingularityCoreBlock(props.noOcclusion()), () -> properties(12));
    public static final DeferredBlock<SingularityPartBlock> STABILIZER = part("event_horizon_stabilizer", 6, SingularityPartBlock.Effect.NONE);
    public static final DeferredBlock<SingularitySpireBlock> SPIRE = ModContent.BLOCKS.registerBlock("singularity_crystal_tower", props -> new SingularitySpireBlock(props.noOcclusion().sound(SoundType.AMETHYST)), () -> properties(10));
    public static final DeferredBlock<StairBlock> STAIRS = ModContent.BLOCKS.registerBlock("singularity_base_stairs", props -> new StairBlock(CASING.get().defaultBlockState(), props), () -> properties(0));
    public static final DeferredBlock<SlabBlock> SLAB = ModContent.BLOCKS.registerBlock("singularity_base_slab", props -> new SlabBlock(props), () -> properties(0));

    public static final List<DeferredBlock<? extends Block>> PALETTE = List.of(CONTROLLER, CASING, GILDED,
            PILLAR, RING, GLASS, CONDUIT, COLLECTION_NODE, CORE, STABILIZER, SPIRE, STAIRS, SLAB);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SingularityCoreBlockEntity>> CORE_BE =
            ModContent.BLOCK_ENTITIES.register("white_hole_resource_core", () -> new BlockEntityType<>(
                    SingularityCoreBlockEntity::new, CORE.get()));

    static {
        // Retired ports disappear when old chunks and inventory stacks are loaded.
        var retiredPort = net.minecraft.resources.Identifier.fromNamespaceAndPath(
                com.atir.molecularmanipulator.MolecularManipulator.MOD_ID, "resource_confluence_port");
        var air = net.minecraft.resources.Identifier.withDefaultNamespace("air");
        ModContent.BLOCKS.addAlias(retiredPort, air);
        ModContent.ITEMS.addAlias(retiredPort, air);

        for (var block : PALETTE) {
            ModContent.ITEMS.registerItem(block.getId().getPath(), props -> new SingularityBlockItem(block.get(),
                    props.useBlockDescriptionPrefix(), block == CONTROLLER));
        }
        ModContent.ITEMS.registerItem("compact_singularity_hub", props -> new SingularityBlockItem(COMPACT.get(), props.useBlockDescriptionPrefix(), true));
    }

    private SingularityContent() {}
    private static final net.neoforged.neoforge.registries.DeferredRegister<net.minecraft.world.entity.EntityType<?>> ENTITIES =
            net.neoforged.neoforge.registries.DeferredRegister.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, com.atir.molecularmanipulator.MolecularManipulator.MOD_ID);
    public static final DeferredHolder<net.minecraft.world.entity.EntityType<?>, net.minecraft.world.entity.EntityType<com.atir.molecularmanipulator.entity.SingularityAssemblyEntity>> ASSEMBLY =
            ENTITIES.register("singularity_assembly", () -> net.minecraft.world.entity.EntityType.Builder.<com.atir.molecularmanipulator.entity.SingularityAssemblyEntity>of(
                    com.atir.molecularmanipulator.entity.SingularityAssemblyEntity::new, net.minecraft.world.entity.MobCategory.MISC)
                    .sized(1, 1).noSave().fireImmune().clientTrackingRange(16).updateInterval(20).build(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, com.atir.molecularmanipulator.MolecularManipulator.id("singularity_assembly"))));
    public static void registerEntities(net.neoforged.bus.api.IEventBus bus) { ENTITIES.register(bus); }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.atir.molecularmanipulator.blockentity.SingularityBlockEntity>> CONTROLLER_BE =
            ModContent.BLOCK_ENTITIES.register("event_horizon_singularity_hub", () -> new BlockEntityType<>(
                    com.atir.molecularmanipulator.blockentity.SingularityBlockEntity::new, CONTROLLER.get(), COMPACT.get()));
    public static final DeferredHolder<net.minecraft.world.inventory.MenuType<?>, net.minecraft.world.inventory.MenuType<com.atir.molecularmanipulator.menu.SingularityMenu>> MENU =
            ModContent.MENUS.register("event_horizon_singularity_hub", () -> com.atir.molecularmanipulator.menu.SingularityMenu.TYPE);

    public static void bindBlockEntity() {
        CONTROLLER.get().setBlockEntity(com.atir.molecularmanipulator.blockentity.SingularityBlockEntity.class, CONTROLLER_BE.get(), null, null);
        COMPACT.get().setBlockEntity(com.atir.molecularmanipulator.blockentity.SingularityBlockEntity.class, CONTROLLER_BE.get(), null, null);
    }

    /** Force palette registration before the shared deferred registers attach to the mod bus. */
    public static void init() {}

    public static void displayItems(CreativeModeTab.Output output) {
        PALETTE.forEach(block -> output.accept(block.get()));
        output.accept(COMPACT.get());
    }

    private static DeferredBlock<SingularityPartBlock> part(String id, int light, SingularityPartBlock.Effect effect) {
        return ModContent.BLOCKS.registerBlock(id, props -> new SingularityPartBlock(props, effect), () -> properties(light));
    }

    private static BlockBehaviour.Properties properties(int light) {
        return BlockBehaviour.Properties.of().strength(10.0F, 1800.0F).requiresCorrectToolForDrops()
                .sound(SoundType.METAL).lightLevel(state -> light);
    }
}
