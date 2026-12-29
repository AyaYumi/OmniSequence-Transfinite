package com.atir.molecularmanipulator.blockentity;

import com.atir.molecularmanipulator.util.TagIo;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.function.Consumer;

/** The same compound layout is used for machine saves, packed drops and recovery queues. */
final class MachineData {
    private MachineData() {}

    @SuppressWarnings("deprecation")
    static CompoundTag read(ValueInput input) {
        return input.read(MapCodec.assumeMapUnsafe(CompoundTag.CODEC)).orElseGet(CompoundTag::new);
    }

    static CompoundTag write(HolderLookup.Provider registries, Consumer<ValueOutput> writer) {
        var output = TagIo.output(registries);
        writer.accept(output);
        return output.buildResult();
    }

    static CompoundTag saveStack(HolderLookup.Provider registries, ItemStack stack) {
        return (CompoundTag) ItemStack.OPTIONAL_CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), stack).getOrThrow();
    }

    static ItemStack loadStack(HolderLookup.Provider registries, CompoundTag tag) {
        return ItemStack.OPTIONAL_CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag).result().orElse(ItemStack.EMPTY);
    }
}
