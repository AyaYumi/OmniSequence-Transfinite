package com.atir.molecularmanipulator.crafting;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import com.google.common.base.Suppliers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidStackTemplate;

/** Component defaults are bound after recipe decoding. Resolve stacks once, on first use. */
record RecipeStacks(List<ItemStack> results, FluidStack fluidInput, FluidStack fluidResult,
        List<GenericStack> aeInputs, List<GenericStack> aeOutputs) {
    record Plan(int aeInputCount, boolean hasFluidInput, boolean hasOutput, Supplier<RecipeStacks> values) {
        static Plan fixed(RecipeStacks stacks) {
            return new Plan(stacks.aeInputs.size(), !stacks.fluidInput.isEmpty(),
                    !stacks.results.isEmpty() || !stacks.fluidResult.isEmpty() || !stacks.aeOutputs.isEmpty(), () -> stacks);
        }
    }

    private static final Codec<FluidStackTemplate> AE_FLUID = FluidStackTemplate.fixedAmountCodec(1);
    private static final Codec<Long> POSITIVE_AMOUNT = Codec.LONG.validate(value -> value > 0
            ? DataResult.success(value) : DataResult.error(() -> "AE stack amounts must be positive"));

    private static DataResult<Supplier<GenericStack>> decodeKey(Dynamic<?> raw) {
        var type = raw.get("#t").asString("");
        return raw.get("#").read(POSITIVE_AMOUNT).flatMap(amount -> {
            if (type.equals("ae2:i")) {
                return raw.read(ItemStackTemplate.CODEC).map(template ->
                        () -> new GenericStack(AEItemKey.of(template.withCount(1)), amount));
            }
            if (type.equals("ae2:f")) {
                return raw.read(AE_FLUID).map(template -> () -> new GenericStack(AEFluidKey.of(template.create()), amount));
            }
            return raw.read(GenericStack.CODEC).map(stack -> () -> stack);
        });
    }

    private static final Codec<Supplier<GenericStack>> AE_STACK = Codec.of(
            GenericStack.CODEC.comap(Supplier::get), Codec.PASSTHROUGH.flatMap(RecipeStacks::decodeKey));

    static final MapCodec<Plan> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ItemStackTemplate.CODEC.listOf(0, MatterFabricationRecipe.MAX_OUTPUTS).optionalFieldOf("results", List.of())
                    .forGetter(stacks -> stacks.values.get().results.stream().map(ItemStackTemplate::fromNonEmptyStack).toList()),
            FluidStackTemplate.CODEC.optionalFieldOf("fluid_input").forGetter(stacks -> template(stacks.values.get().fluidInput)),
            FluidStackTemplate.CODEC.optionalFieldOf("fluid_result").forGetter(stacks -> template(stacks.values.get().fluidResult)),
            AE_STACK.listOf(0, MatterFabricationRecipe.MAX_INPUTS).optionalFieldOf("ae_inputs", List.of())
                    .forGetter(stacks -> suppliers(stacks.values.get().aeInputs)),
            AE_STACK.listOf(0, MatterFabricationRecipe.MAX_OUTPUTS).optionalFieldOf("ae_outputs", List.of())
                    .forGetter(stacks -> suppliers(stacks.values.get().aeOutputs))
    ).apply(instance, (items, input, output, aeInputs, aeOutputs) -> new Plan(aeInputs.size(), input.isPresent(),
            !items.isEmpty() || output.isPresent() || !aeOutputs.isEmpty(), Suppliers.memoize(() -> new RecipeStacks(
                    items.stream().map(item -> new ItemStack(item.item(), item.count(), item.components())).toList(),
                    input.map(FluidStackTemplate::create).orElse(FluidStack.EMPTY),
                    output.map(FluidStackTemplate::create).orElse(FluidStack.EMPTY),
                    aeInputs.stream().map(Supplier::get).toList(), aeOutputs.stream().map(Supplier::get).toList())))));

    private static List<Supplier<GenericStack>> suppliers(List<GenericStack> stacks) {
        return stacks.stream().<Supplier<GenericStack>>map(stack -> () -> stack).toList();
    }

    private static Optional<FluidStackTemplate> template(FluidStack stack) {
        return stack.isEmpty() ? Optional.empty() : Optional.of(FluidStackTemplate.fromNonEmptyStack(stack));
    }
}
