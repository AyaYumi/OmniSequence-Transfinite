package com.atir.molecularmanipulator.building;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class BuildingPackageTest {
    @BeforeAll static void bootstrap() {
        net.neoforged.testframework.junit.EphemeralTestServerProvider.grabServer();
    }

    @Test void sealedPackageContainsOnlyIdentityVersionAndSummaryEvenForHugeBuildings() throws Exception {
        var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        for (var type : BuildingType.values()) {
            var id = UUID.randomUUID();
            var stack = BuildingPackage.sealed(type, id, Integer.MAX_VALUE);
            assertEquals(type, BuildingPackage.type(stack));
            assertEquals(id, BuildingPackage.archive(stack));
            assertNull(BuildingPackage.reservation(stack));
            assertEquals(Set.of("type", "template", "archive", "blocks"), BuildingPackage.data(stack).keySet());
            assertEquals(Set.of("folded_building"), stack.get(DataComponents.CUSTOM_DATA).copyTag().keySet());
            var bytes = new ByteArrayOutputStream();
            var ops = registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
            var encoded = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
            try (var output = new DataOutputStream(bytes)) { NbtIo.write(encoded.asCompound().orElseThrow(), output); }
            assertTrue(bytes.size() < 512, "Package size must not depend on archived inventories or building size");
            var restored = ItemStack.CODEC.parse(ops, encoded).getOrThrow();
            assertEquals(id, BuildingPackage.archive(restored));
            assertEquals(Integer.MAX_VALUE, BuildingPackage.data(restored).getIntOr("blocks", 0));
        }
    }

    @Test void reservationAddsOnlyAReceiptAndClearingItPreservesArchiveIdentity() {
        var id = UUID.randomUUID();
        var stack = BuildingPackage.sealed(BuildingType.SEQUENCE_ARRAY, id, 42);
        var summary = BuildingPackage.data(stack);
        BuildingPackage.reserve(stack, id);
        assertEquals(id, BuildingPackage.reservation(stack));
        assertEquals(id, BuildingPackage.archive(stack));
        assertEquals(5, BuildingPackage.data(stack).size());
        BuildingPackage.clearReservation(stack);
        assertNull(BuildingPackage.reservation(stack));
        assertEquals(summary, BuildingPackage.data(stack));
    }

    @Test void orderablePackagesReplaceTheLegacyCubeWithoutChangingItsArchiveIdentity() {
        assertEquals(List.of(BuildingType.FABRICATION_WELL, BuildingType.SEQUENCE_ARRAY,
                BuildingType.OMNI_COMPUTATION, BuildingType.EVENT_HORIZON_SINGULARITY, BuildingType.STAR_ORRERY_L1,
                BuildingType.STAR_ORRERY_L2, BuildingType.STAR_ORRERY_L3), BuildingType.orderable());
        assertSame(BuildingType.STAR_COMPUTATION_ENGINE, BuildingType.byId("star_computation_engine"));
        assertThrows(IllegalStateException.class, BuildingType.STAR_COMPUTATION_ENGINE::template);
        for (var type : BuildingType.orderable()) {
            var stack = BuildingPackage.fresh(type);
            assertSame(type, BuildingPackage.type(stack));
            assertSame(type, BuildingType.byId(BuildingPackage.data(stack).getStringOr("type", "")));
            assertNull(BuildingPackage.archive(stack));
            assertNull(BuildingPackage.reservation(stack));
        }
    }

    @Test void eachActualOrreryGradeHasAStableArchiveIdentityWithoutAddingOrders() {
        for (int level = 0; level <= 9; level++) {
            var type = BuildingType.starOrrery(level);
            assertEquals("star_orrery_l" + level, type.id);
            assertSame(type, BuildingType.byId(type.id));
            assertTrue(type.isStarOrrery());
            assertEquals(level, type.orreryLevel());
            assertEquals(level >= 1 && level <= 3, BuildingType.orderable().contains(type));
            var stack = BuildingPackage.sealed(type, UUID.randomUUID(), 955);
            assertSame(type, BuildingPackage.type(stack));
            if (level == 0 || level > 3) assertThrows(IllegalStateException.class, type::template);
        }
        assertThrows(IllegalArgumentException.class, () -> BuildingType.starOrrery(-1));
        assertThrows(IllegalArgumentException.class, () -> BuildingType.starOrrery(10));
    }

    @Test void freshTemplatesHaveNoArchiveUntilTheirOwnDeploymentReservation() {
        var stack = BuildingPackage.fresh(BuildingType.FABRICATION_WELL);
        assertNull(BuildingPackage.archive(stack));
        assertEquals(Set.of("type", "template"), BuildingPackage.data(stack).keySet());
        var id = UUID.randomUUID();
        BuildingPackage.reserve(stack, id);
        assertEquals(id, BuildingPackage.reservation(stack));
        assertNull(BuildingPackage.archive(stack), "A fresh template is not a handle to a sealed machine");
    }
}
