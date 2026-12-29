package com.atir.molecularmanipulator.util;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;

/** Registry-aware bridge for compound-based device and crafting checkpoints. */
public final class TagIo {
    private TagIo() {}

    public static ValueInput input(HolderLookup.Provider registries, CompoundTag tag) {
        return TagValueInput.create(ProblemReporter.DISCARDING, registries, tag);
    }

    public static TagValueOutput output(HolderLookup.Provider registries) {
        return TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
    }

    public static CompoundTag read(ValueInput input, String... keys) {
        var data = new CompoundTag();
        for (String key : keys) {
            input.read(key, net.minecraft.util.ExtraCodecs.NBT).ifPresent(tag -> data.put(key, tag));
        }
        return data;
    }

    public static CompoundTag writeKey(HolderLookup.Provider registries, AEKey key) {
        var output = output(registries);
        key.toTagGeneric(output);
        return output.buildResult();
    }

    public static CompoundTag writeStack(HolderLookup.Provider registries, GenericStack stack) {
        var output = output(registries);
        GenericStack.writeTag(output, stack);
        return output.buildResult();
    }
}
