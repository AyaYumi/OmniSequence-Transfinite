package com.atir.molecularmanipulator.client;

import com.atir.molecularmanipulator.MolecularManipulator;
import com.atir.molecularmanipulator.registry.ModFluids;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;

public final class SingularityFluidClient {
    public static final Identifier STILL = MolecularManipulator.id("block/singularity_sequence_matter_still");
    public static final Identifier FLOWING = MolecularManipulator.id("block/singularity_sequence_matter_flow");

    public static void registerExtensions(RegisterFluidModelsEvent event) {
        event.register(new FluidModel.Unbaked(new Material(STILL, true), new Material(FLOWING, true), null, null, null),
                ModFluids.SEQUENCE_MATTER, ModFluids.FLOWING_SEQUENCE_MATTER);
    }

    private SingularityFluidClient() {}
}
