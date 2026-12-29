package com.atir.molecularmanipulator.building;

import com.atir.molecularmanipulator.util.TagIo;
import net.minecraft.core.UUIDUtil;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.world.item.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BuildingArchiveStoreTest {
    static {
        net.neoforged.testframework.junit.EphemeralTestServerProvider.grabServer();
    }
    private static final RegistryAccess REGISTRIES = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    @TempDir Path root;

    @Test void maximumDistinctPatternsRoundTripBySlotThroughNativeComponentsAndByteChunks() throws Exception {
        var entries = new ArrayList<BuildingArchiveStore.Entry>();
        var patterns = new ListTag();
        var random = new Random(217);
        for (int slot = 0; slot < 10800; slot++) {
            var component = new CompoundTag(); component.putInt("unique_recipe", slot);
            byte[] payload = new byte[1024]; random.nextBytes(payload); component.putByteArray("foreign_component", payload);
            var stack = new ItemStack(Items.PAPER); stack.set(DataComponents.CUSTOM_DATA, CustomData.of(component));
            var item = ItemStack.CODEC.encodeStart(REGISTRIES.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), stack).getOrThrow().asCompound().orElseThrow(); item.putInt("Slot", slot); patterns.add(item);
        }
        int shardSize = Math.ceilDiv(10800, 14);
        for (int shard = 0; shard < 14; shard++) {
            var content = new CompoundTag(); var slots = new ListTag();
            for (int slot = shard * shardSize; slot < Math.min(10800, (shard + 1) * shardSize); slot++) slots.add(patterns.getCompoundOrEmpty(slot));
            content.put("patterns", slots);
            entries.add(new BuildingArchiveStore.Entry(new BlockPos(shard, 0, 0), Blocks.AMETHYST_BLOCK.defaultBlockState(), content));
        }
        var id = UUID.randomUUID(); var store = new BuildingArchiveStore(root); store.writeSnapshot(id, entries, REGISTRIES);
        var manifest = new CompoundTag(); manifest.putString("state", "SEALED"); store.writeManifest(id, manifest);
        assertTrue(store.readIndex(id).getLongOr("native_bytes", 0L) > 2L * 1024 * 1024);
        assertEquals(List.of(id), store.listArchives());
        int restored = 0;
        for (int i = 0; i < 14; i++) {
            var actual = new BuildingArchiveStore(root).readEntry(id, i, REGISTRIES);
            assertEquals(entries.get(i), actual);
            for (var value : actual.data().getListOrEmpty("patterns")) {
                var item = (CompoundTag) value;
                assertEquals(restored, item.getIntOr("Slot", 0));
                var stack = ItemStack.OPTIONAL_CODEC.parse(REGISTRIES.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), item).getOrThrow();
                assertEquals(restored++, stack.get(DataComponents.CUSTOM_DATA).copyTag().getIntOr("unique_recipe", 0));
            }
        }
        assertEquals(10800, restored);
        assertTrue(store.readIndex(id).getListOrEmpty("entries").getCompoundOrEmpty(0).getIntOr("chunks", 0) > 1);
        assertEquals(14, store.readLayout(id, REGISTRIES).size());
        assertTrue(store.readLayout(id, REGISTRIES).stream().allMatch(entry -> entry.data() == null));
        assertThrows(java.io.IOException.class, () -> store.writeSnapshot(id, entries, REGISTRIES));
    }
    @Test void singleBlockEntityLargerThan64MiBUsesBoundedChunksAndTrustedDiskReader() throws Exception {
        byte[] large = new byte[65 * 1024 * 1024 + 31];
        for (int i = 0; i < large.length; i += 4093) large[i] = (byte) (i * 31);
        var content = new CompoundTag(); content.putByteArray("foreign_bytes", large);
        var entry = new BuildingArchiveStore.Entry(BlockPos.ZERO, Blocks.CHEST.defaultBlockState(), content);
        var store = new BuildingArchiveStore(root); var id = UUID.randomUUID(); store.writeSnapshot(id, List.of(entry), REGISTRIES);
        assertArrayEquals(large, store.readEntry(id, 0, REGISTRIES).data().getByteArray("foreign_bytes").orElseGet(() -> new byte[0]));
        var descriptor = store.readIndex(id).getListOrEmpty("entries").getCompoundOrEmpty(0);
        assertTrue(descriptor.getIntOr("chunks", 0) > 256);
        try (var files = Files.list(root.resolve(id.toString()))) {
            for (var path : files.filter(path -> path.toString().endsWith(".nbt.gz")).toList()) {
                try (var gzip = new java.util.zip.GZIPInputStream(Files.newInputStream(path))) {
                    assertTrue(gzip.readAllBytes().length <= BuildingArchiveStore.CHUNK_BYTES);
                }
            }
        }
    }
    @Test void detailPagesDoNotReadOtherPagesAndManifestsPublishAtomically() throws Exception {
        var entries = new ArrayList<BuildingArchiveStore.Entry>();
        for (int i = 0; i < 130; i++) {
            var data = new CompoundTag(); data.putInt("page_value", i);
            entries.add(new BuildingArchiveStore.Entry(new BlockPos(i, 0, 0), Blocks.CHEST.defaultBlockState(), data));
        }
        var store = new BuildingArchiveStore(root); var id = UUID.randomUUID(); store.writeSnapshot(id, entries, REGISTRIES);
        assertFalse(store.exists(id));
        var state = new CompoundTag(); state.putString("state", "SEALED"); store.writeManifest(id, state);
        state.putString("state", "DEPLOYING"); store.writeManifest(id, state);
        assertEquals("DEPLOYING", new BuildingArchiveStore(root).readManifest(id).getStringOr("state", ""));
        Files.delete(root.resolve(id.toString()).resolve("entry-0-0.nbt.gz"));
        var page = store.readPage(id, 2, REGISTRIES);
        assertEquals(2, page.size()); assertEquals(128, page.getFirst().data().getIntOr("page_value", 0));
        assertThrows(java.io.IOException.class, () -> store.readPage(id, 0, REGISTRIES));
        assertThrows(IndexOutOfBoundsException.class, () -> store.readPage(id, 3, REGISTRIES));
    }
    @Test void corruptAndFutureArchivesFailWithoutReturningPartialNativeContents() throws Exception {
        var data = new CompoundTag(); data.putString("owned_item", "must-not-become-empty");
        var store = new BuildingArchiveStore(root); var id = UUID.randomUUID();
        store.writeSnapshot(id, List.of(new BuildingArchiveStore.Entry(BlockPos.ZERO, Blocks.CHEST.defaultBlockState(), data)), REGISTRIES);
        var indexFile = root.resolve(id.toString()).resolve("index.nbt"); var original = store.readIndex(id);
        var future = original.copy(); future.putInt("format", BuildingArchiveStore.FORMAT + 1);
        NbtIo.writeCompressed(future, indexFile); assertThrows(java.io.IOException.class, () -> store.readLayout(id, REGISTRIES));
        var incorrectLength = original.copy(); incorrectLength.getListOrEmpty("entries").getCompoundOrEmpty(0).putLong("bytes", 2);
        NbtIo.writeCompressed(incorrectLength, indexFile); assertThrows(java.io.IOException.class, () -> store.readEntry(id, 0, REGISTRIES));
        NbtIo.writeCompressed(original, indexFile);
        var chunk = root.resolve(id.toString()).resolve("entry-0-0.nbt.gz"); var encoded = Files.readAllBytes(chunk);
        Files.write(chunk, Arrays.copyOf(encoded, encoded.length - 5));
        assertThrows(java.io.IOException.class, () -> store.readEntry(id, 0, REGISTRIES));
        Files.write(chunk, encoded); assertEquals(data, store.readEntry(id, 0, REGISTRIES).data());
    }
    @Test void streamingCapturePublishesNoUsableArchiveUntilEveryPartIsDurable() throws Exception {
        var store = new BuildingArchiveStore(root); var id = UUID.randomUUID();
        var calls = new ArrayList<Integer>();
        assertThrows(java.io.IOException.class, () -> store.writeSnapshot(id, 3, index -> {
            calls.add(index);
            if (index == 2) throw new java.io.IOException("Injected native component serialization failure");
            var data = new CompoundTag(); data.putInt("part", index);
            return new BuildingArchiveStore.Entry(new BlockPos(index, 0, 0), Blocks.STONE.defaultBlockState(), data);
        }, REGISTRIES));
        assertEquals(List.of(0, 1, 2), calls, "Capture must request each native part exactly once and in order");
        assertFalse(store.exists(id));
        assertTrue(store.listArchives().isEmpty(), "Partial data is not a committed migration journal");
        assertThrows(java.io.IOException.class, () -> store.readIndex(id));
    }

    @Test void failedJournalCommitDoesNotAdvanceLiveOrDurableState() throws Exception {
        var store = new BuildingArchiveStore(root);
        for (var transition : List.of(List.of("SEALING", "SEALED"), List.of("DEPLOYING", "DEPLOYED"),
                List.of("DEPLOYING", "ROLLING_BACK"), List.of("ROLLING_BACK", "SEALED"), List.of("ROLLING_BACK", "CANCELLED"))) {
            var id = UUID.randomUUID(); var live = new CompoundTag();
            live.putString("state", transition.getFirst()); live.putInt("cursor", 17);
            store.writeManifest(id, live);
            assertFalse(live.contains("archive_format"), "Persisting must not modify the caller's live journal");
            var blockedWrite = root.resolve(id.toString()).resolve("manifest.nbt.writing");
            Files.createDirectory(blockedWrite);
            assertThrows(java.io.IOException.class, () -> store.updateManifest(id, live, next -> {
                next.putString("state", transition.getLast()); next.putInt("cursor", 200);
            }));
            assertEquals(transition.getFirst(), live.getStringOr("state", ""));
            assertEquals(17, live.getIntOr("cursor", 0));
            assertEquals(transition.getFirst(), store.readManifest(id).getStringOr("state", ""));
            Files.delete(blockedWrite);
            var committed = store.updateManifest(id, live, next -> next.putString("state", transition.getLast()));
            assertEquals(transition.getFirst(), live.getStringOr("state", ""));
            assertEquals(transition.getLast(), committed.getStringOr("state", ""));
            assertEquals(transition.getLast(), store.readManifest(id).getStringOr("state", ""));
        }
    }

    @Test void deployedOrReservedArchiveCannotAuthorizeAnotherBuilding() throws Exception {
        var manifest = new CompoundTag();
        manifest.putString("type", BuildingType.SEQUENCE_ARRAY.id);
        manifest.putInt("template", BuildingType.TEMPLATE_VERSION);
        for (String state : List.of("SEALING", "DEPLOYING", "DEPLOYED", "ROLLING_BACK", "CANCELLED", "")) {
            manifest.putString("state", state);
            assertThrows(java.io.IOException.class, () -> BuildingTransfer.requireSealed(manifest, BuildingType.SEQUENCE_ARRAY));
        }
        manifest.putString("state", "SEALED");
        assertDoesNotThrow(() -> BuildingTransfer.requireSealed(manifest, BuildingType.SEQUENCE_ARRAY));
        assertThrows(java.io.IOException.class, () -> BuildingTransfer.requireSealed(manifest, BuildingType.FABRICATION_WELL));
        manifest.putInt("template", BuildingType.TEMPLATE_VERSION + 1);
        assertThrows(java.io.IOException.class, () -> BuildingTransfer.requireSealed(manifest, BuildingType.SEQUENCE_ARRAY));
    }

    @Test void freshOwnershipCoversAePartsWithoutRewritingForeignComponentData() {
        var catalystData = new CompoundTag(); catalystData.putString("owner", "foreign-mod-owner");
        var manifest = new CompoundTag(); manifest.putInt("ae_owner", 71);
        manifest.putString("type", BuildingType.FABRICATION_WELL.id);
        manifest.store("placement_team", UUIDUtil.CODEC, UUID.randomUUID()); manifest.store("owner", UUIDUtil.CODEC, UUID.randomUUID());
        for (String blockEntity : List.of("molecularmanipulator:matter_fabrication_controller",
                "molecularmanipulator:matter_fabrication_pattern_assembly",
                "molecularmanipulator:matter_fabrication_port",
                "molecularmanipulator:omni_computation_core")) {
            var data = new CompoundTag(); data.putString("id", blockEntity);
            data.put("components", catalystData.copy());
            var owned = BuildingTransfer.freshOwnership(data, manifest, false);
            assertEquals(71, owned.getCompoundOrEmpty("proxy").getIntOr("p", 0), blockEntity);
            assertEquals(catalystData, owned.getCompoundOrEmpty("components"));
            assertFalse(data.contains("proxy"), "Template data must stay reusable by a different player");
        }
        var well = BuildingTransfer.freshOwnership(new CompoundTag(), manifest, true);
        assertTrue(well.getBooleanOr("fabrication_team_bound", false));
        assertEquals(manifest.read("placement_team", UUIDUtil.CODEC).orElseThrow(), well.read("fabrication_bound_team", UUIDUtil.CODEC).orElseThrow());
        for (var type : List.of(BuildingType.STAR_COMPUTATION_ENGINE, BuildingType.STAR_ORRERY_L1,
                BuildingType.STAR_ORRERY_L2, BuildingType.STAR_ORRERY_L3)) {
            manifest.putString("type", type.id);
            var team = manifest.read("placement_team", UUIDUtil.CODEC).orElseThrow();
            var engine = BuildingTransfer.freshOwnership(new CompoundTag(), manifest, true);
            assertEquals(team, engine.read("entropy_team", UUIDUtil.CODEC).orElseThrow(), type.id);
            manifest.remove("placement_team");
            assertEquals(manifest.read("owner", UUIDUtil.CODEC).orElseThrow(), BuildingTransfer.freshOwnership(new CompoundTag(), manifest, true).read("entropy_team", UUIDUtil.CODEC).orElseThrow(), type.id);
            manifest.store("placement_team", UUIDUtil.CODEC, team);
        }
    }

    @Test void nativeAeItemsCatalystsFluidComponentsAndLongAmountsRoundTrip() throws Exception {
        var catalyst = new ItemStack(Items.DIAMOND_PICKAXE);
        catalyst.set(DataComponents.DAMAGE, 117);
        var components = new CompoundTag(); components.store("foreign_owner", UUIDUtil.CODEC, UUID.randomUUID());
        components.putString("recipe_state", "native-component-payload");
        catalyst.set(DataComponents.CUSTOM_DATA, CustomData.of(components));
        var fluid = new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000);
        fluid.set(DataComponents.CUSTOM_DATA, CustomData.of(components));
        var resources = List.of(
                new appeng.api.stacks.GenericStack(appeng.api.stacks.AEItemKey.of(catalyst), 1),
                new appeng.api.stacks.GenericStack(appeng.api.stacks.AEItemKey.of(Items.PAPER), 8_000_000_000L),
                new appeng.api.stacks.GenericStack(appeng.api.stacks.AEFluidKey.of(fluid), 9_000_000_000L));
        var nativeResources = new ListTag();
        resources.forEach(stack -> nativeResources.add(TagIo.writeStack(REGISTRIES, stack)));
        var data = new CompoundTag(); data.put("native_ae_inventory", nativeResources);
        data.put("native_catalyst", ItemStack.CODEC.encodeStart(REGISTRIES.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), catalyst).getOrThrow().asCompound().orElseThrow());
        var store = new BuildingArchiveStore(root); var id = UUID.randomUUID();
        store.writeSnapshot(id, List.of(new BuildingArchiveStore.Entry(BlockPos.ZERO, Blocks.CHEST.defaultBlockState(), data)), REGISTRIES);
        var restored = store.readEntry(id, 0, REGISTRIES).data();
        assertEquals(data, restored);
        var restoredStacks = restored.getListOrEmpty("native_ae_inventory");
        for (int i = 0; i < resources.size(); i++)
            assertEquals(resources.get(i), appeng.api.stacks.GenericStack.readTag(TagIo.input(REGISTRIES, restoredStacks.getCompoundOrEmpty(i))));
        assertTrue(ItemStack.isSameItemSameComponents(catalyst, ItemStack.CODEC.parse(REGISTRIES.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), restored.getCompoundOrEmpty("native_catalyst")).getOrThrow()));
    }

    @Test void relocateOnlyChangesInfrastructureAndRotatesPortMasksWithoutTouchingForeignComponents() {
        var data = new CompoundTag(); data.putInt("x", 1); data.putInt("y", 2); data.putInt("z", 3);
        data.putLong("fabrication_controller", BlockPos.ZERO.asLong());
        data.putLong("molecular_center_controller_pos", BlockPos.ZERO.asLong());
        var proxy = new CompoundTag(); proxy.putInt("p", 123); proxy.putLong("g", 42);
        proxy.putDouble("e", 512.5); proxy.putString("cm", "INFINITE");
        var service = new CompoundTag(); service.putString("native_service_setting", "preserve-me");
        proxy.put("service_extension", service); data.put("proxy", proxy);
        var foreign = new CompoundTag(); foreign.putLong("fabrication_controller", 999); foreign.putString("custom_name", "foreign item");
        data.put("components", foreign);
        data.putInt("port_output_sides", 1 << Direction.NORTH.ordinal() | 1 << Direction.UP.ordinal());
        var position = new BlockPos(64, 80, -32); var controller = new BlockPos(48, 75, -40);
        var rotated = BuildingTransfer.rotatePorts(BuildingTransfer.relocated(data, position, controller, 900), Rotation.CLOCKWISE_90);
        assertEquals(position.getX(), rotated.getIntOr("x", 0)); assertEquals(controller.asLong(), rotated.getLongOr("fabrication_controller", 0L));
        assertEquals(foreign, rotated.getCompoundOrEmpty("components"));
        assertEquals(123, rotated.getCompoundOrEmpty("proxy").getIntOr("p", 0)); assertFalse(rotated.getCompoundOrEmpty("proxy").contains("g"));
        assertEquals(512.5, rotated.getCompoundOrEmpty("proxy").getDoubleOr("e", 0D));
        assertEquals("INFINITE", rotated.getCompoundOrEmpty("proxy").getStringOr("cm", ""));
        assertEquals(service, rotated.getCompoundOrEmpty("proxy").getCompoundOrEmpty("service_extension"));
        assertEquals(1 << Direction.EAST.ordinal() | 1 << Direction.UP.ordinal(), rotated.getIntOr("port_output_sides", 0));
        assertEquals(1, data.getIntOr("x", 0)); assertEquals(42, data.getCompoundOrEmpty("proxy").getLongOr("g", 0L));
    }
}
