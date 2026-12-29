package com.atir.molecularmanipulator.crafting;

import appeng.api.stacks.GenericStack;
import com.atir.molecularmanipulator.registry.ModContent;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public record MatterFabricationRecipe(
        List<CountedIngredient> ingredients,
        List<CountedIngredient> catalysts,
        RecipeStacks.Plan stacks,
        int processingTime,
        double aePerTick,
        boolean requiresResearch,
        @Nullable Identifier sourceRecipeId) implements MachineRecipe {
    public static final int DEFAULT_PROCESSING_TIME = 20 * 20;
    public static final int MAX_INPUTS = 12;
    public static final int MAX_OUTPUTS = 6;

    /** Native/decoded recipes have no external identity; only runtime imports attach one. */
    public MatterFabricationRecipe(List<CountedIngredient> ingredients, List<CountedIngredient> catalysts,
            List<ItemStack> results, FluidStack fluidInput, FluidStack fluidResult, List<GenericStack> aeInputs,
            List<GenericStack> aeOutputs, int processingTime, double aePerTick, boolean requiresResearch) {
        this(ingredients, catalysts, results, fluidInput, fluidResult, aeInputs, aeOutputs,
                processingTime, aePerTick, requiresResearch, null);
    }

    /** Exact source holder ID, never inferred from the internal ID or the output item. Not a JSON field. */
    public MatterFabricationRecipe withSourceRecipeId(Identifier sourceRecipeId) {
        return new MatterFabricationRecipe(ingredients, catalysts, results(), fluidInput(), fluidResult(), aeInputs(),
                aeOutputs(), processingTime, aePerTick, requiresResearch, java.util.Objects.requireNonNull(sourceRecipeId));
    }

    public MatterFabricationRecipe(List<CountedIngredient> ingredients, List<ItemStack> results,
            FluidStack fluidInput, FluidStack fluidResult, List<GenericStack> aeInputs,
            List<GenericStack> aeOutputs, int processingTime, double aePerTick, boolean requiresResearch) {
        this(ingredients, List.of(), results, fluidInput, fluidResult, aeInputs, aeOutputs,
                processingTime, aePerTick, requiresResearch);
    }

    public MatterFabricationRecipe(List<CountedIngredient> ingredients, List<ItemStack> results,
            FluidStack fluidInput, FluidStack fluidResult, int processingTime, double aePerTick) {
        this(ingredients, results, fluidInput, fluidResult, processingTime, aePerTick, false);
    }

    public MatterFabricationRecipe(List<CountedIngredient> ingredients, List<ItemStack> results,
            FluidStack fluidInput, FluidStack fluidResult, int processingTime, double aePerTick, boolean requiresResearch) {
        this(ingredients, results, fluidInput, fluidResult, List.of(), List.of(), processingTime, aePerTick, requiresResearch);
    }

    public MatterFabricationRecipe(List<CountedIngredient> ingredients, List<ItemStack> results,
            FluidStack fluidInput, FluidStack fluidResult, List<GenericStack> aeInputs,
            int processingTime, double aePerTick, boolean requiresResearch) {
        this(ingredients, results, fluidInput, fluidResult, aeInputs, List.of(), processingTime, aePerTick, requiresResearch);
    }

    public List<ItemStack> results() { return stacks.values().get().results(); }
    public FluidStack fluidInput() { return stacks.values().get().fluidInput(); }
    public FluidStack fluidResult() { return stacks.values().get().fluidResult(); }
    public List<GenericStack> aeInputs() { return stacks.values().get().aeInputs(); }
    public List<GenericStack> aeOutputs() { return stacks.values().get().aeOutputs(); }

    public MatterFabricationRecipe(List<CountedIngredient> ingredients, List<CountedIngredient> catalysts,
            List<ItemStack> results, FluidStack fluidInput, FluidStack fluidResult, List<GenericStack> aeInputs,
            List<GenericStack> aeOutputs, int processingTime, double aePerTick, boolean requiresResearch,
            @Nullable Identifier sourceRecipeId) {
        this(ingredients, catalysts, RecipeStacks.Plan.fixed(new RecipeStacks(results.stream().map(ItemStack::copy).toList(),
                fluidInput.copy(), fluidResult.copy(), List.copyOf(aeInputs), List.copyOf(aeOutputs))),
                processingTime, aePerTick, requiresResearch, sourceRecipeId);
        validate().getOrThrow(IllegalArgumentException::new);
        if (aeInputs.stream().anyMatch(stack -> stack.amount() <= 0)
                || aeOutputs.stream().anyMatch(stack -> stack.amount() <= 0)) {
            throw new IllegalArgumentException("AE stack amounts must be positive");
        }
        if (results.size() > MAX_OUTPUTS || aeOutputs.size() > MAX_OUTPUTS) {
            throw new IllegalArgumentException("Too many matter fabrication outputs");
        }
    }

    public MatterFabricationRecipe {
        ingredients = List.copyOf(ingredients);
        catalysts = List.copyOf(catalysts);
        processingTime = Math.max(1, processingTime);
        aePerTick = Math.max(0.0, aePerTick);
    }

    // Validate the recipe shape at reload time, before component defaults are bound.
    private DataResult<MatterFabricationRecipe> validate() {
        if (ingredients.size() + catalysts.size() + stacks.aeInputCount() > MAX_INPUTS
                || ingredients.isEmpty() && !stacks.hasFluidInput() && stacks.aeInputCount() == 0) {
            return DataResult.error(() -> "Matter fabrication recipes require between 1 and 12 item/AE inputs or a fluid input");
        }
        if (!stacks.hasOutput()) {
            return DataResult.error(() -> "Matter fabrication recipes require at least one item, fluid or AE result");
        }
        return DataResult.success(this);
    }

    @Override
    public boolean matches(MatterFabricationRecipeInput input, Level level) {
        return consumptionPlan(input) != null;
    }

    public int[] consumptionPlan(MatterFabricationRecipeInput input) {
        return consumptionPlan(input, 1);
    }

    public int[] consumptionPlan(MatterFabricationRecipeInput input, long crafts) {
        // Manual ports have no generic AE storage; these recipes must be supplied by an assembly.
        if (!aeInputs().isEmpty() || !aeOutputs().isEmpty() || crafts < 1 || !fluidMatches(input.fluid(), crafts)) {
            return null;
        }
        int[] available = new int[input.size()];
        int[] consumed = new int[input.size()];
        for (int slot = 0; slot < input.size(); slot++) {
            available[slot] = input.getItem(slot).getCount();
        }

        for (var counted : ingredients) {
            if (crafts > Long.MAX_VALUE / counted.count()) return null;
            long remaining = counted.count() * crafts;
            for (int slot = 0; slot < input.size() && remaining > 0; slot++) {
                var stack = input.getItem(slot);
                if (available[slot] <= 0 || !counted.ingredient().test(stack)) {
                    continue;
                }
                int used = (int) Math.min(remaining, available[slot]);
                available[slot] -= used;
                consumed[slot] += used;
                remaining -= used;
            }
            if (remaining > 0) {
                return null;
            }
        }

        for (int slot = 0; slot < input.size(); slot++) {
            var stack = input.getItem(slot);
            if (!stack.isEmpty() && ingredients.stream().noneMatch(counted -> counted.ingredient().test(stack))) {
                return null;
            }
        }
        return consumed;
    }

    public boolean fluidMatches(FluidStack available) {
        return fluidMatches(available, 1);
    }

    private boolean fluidMatches(FluidStack available, long crafts) {
        if (fluidInput().isEmpty()) {
            return available.isEmpty();
        }
        return !available.isEmpty()
                && FluidStack.isSameFluidSameComponents(fluidInput(), available)
                && crafts <= Integer.MAX_VALUE / (long) fluidInput().getAmount()
                && available.getAmount() >= fluidInput().getAmount() * crafts;
    }

    public List<ItemStack> resultCopies() {
        return results().stream().map(ItemStack::copy).toList();
    }

    @Override
    public ItemStack assemble(MatterFabricationRecipeInput input) {
        return results().isEmpty() ? ItemStack.EMPTY : results().getFirst().copy();
    }


    @Override
    public RecipeSerializer<MatterFabricationRecipe> getSerializer() {
        return ModContent.MATTER_FABRICATION_RECIPE_SERIALIZER.get();
    }

    @Override
    public RecipeType<MatterFabricationRecipe> getType() {
        return ModContent.MATTER_FABRICATION_RECIPE_TYPE.get();
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    public record CountedIngredient(Ingredient ingredient, int count) {
        public static final MapCodec<CountedIngredient> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC.fieldOf("ingredient").forGetter(CountedIngredient::ingredient),
                Codec.INT.optionalFieldOf("count", 1).forGetter(CountedIngredient::count))
                .apply(instance, CountedIngredient::new));

        public CountedIngredient {
            if (count < 1) {
                throw new IllegalArgumentException("Ingredient count must be positive");
            }
        }
    }

    private static final MapCodec<MatterFabricationRecipe> CODEC = RecordCodecBuilder.<MatterFabricationRecipe>mapCodec(instance ->
            instance.group(
                    CountedIngredient.CODEC.codec().listOf(0, MAX_INPUTS)
                            .optionalFieldOf("ingredients", List.of()).forGetter(MatterFabricationRecipe::ingredients),
                    CountedIngredient.CODEC.codec().listOf(0, MAX_INPUTS)
                            .optionalFieldOf("catalysts", List.of()).forGetter(MatterFabricationRecipe::catalysts),
                    RecipeStacks.CODEC.forGetter(MatterFabricationRecipe::stacks),
                    Codec.INT.optionalFieldOf("processing_time", DEFAULT_PROCESSING_TIME)
                            .forGetter(MatterFabricationRecipe::processingTime),
                    Codec.DOUBLE.optionalFieldOf("ae_per_tick", 64.0)
                            .forGetter(MatterFabricationRecipe::aePerTick),
                    Codec.BOOL.optionalFieldOf("requires_research", false)
                            .forGetter(MatterFabricationRecipe::requiresResearch))
                    .apply(instance, (inputs, catalysts, stacks, time, power, research) ->
                            new MatterFabricationRecipe(inputs, catalysts, stacks, time, power, research, null)))
            .validate(MatterFabricationRecipe::validate);

    private static final StreamCodec<RegistryFriendlyByteBuf, MatterFabricationRecipe> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public MatterFabricationRecipe decode(RegistryFriendlyByteBuf buffer) {
                    int ingredientCount = buffer.readVarInt();
                    if (ingredientCount < 0 || ingredientCount > MAX_INPUTS) throw new IllegalArgumentException("Invalid ingredient count");
                    var ingredients = new ArrayList<CountedIngredient>(ingredientCount);
                    for (int index = 0; index < ingredientCount; index++) {
                        var ingredient = Ingredient.CONTENTS_STREAM_CODEC.decode(buffer);
                        ingredients.add(new CountedIngredient(ingredient, buffer.readVarInt()));
                    }
                    int catalystCount = buffer.readVarInt();
                    if (catalystCount < 0 || catalystCount > MAX_INPUTS) throw new IllegalArgumentException("Invalid catalyst count");
                    var catalysts = new ArrayList<CountedIngredient>(catalystCount);
                    for (int index = 0; index < catalystCount; index++) {
                        catalysts.add(new CountedIngredient(Ingredient.CONTENTS_STREAM_CODEC.decode(buffer), buffer.readVarInt()));
                    }
                    int resultCount = buffer.readVarInt();
                    if (resultCount < 0 || resultCount > MAX_OUTPUTS) throw new IllegalArgumentException("Invalid result count");
                    var results = new ArrayList<ItemStack>(resultCount);
                    for (int index = 0; index < resultCount; index++) {
                        results.add(ItemStack.STREAM_CODEC.decode(buffer));
                    }
                    var fluidInput = FluidStack.OPTIONAL_STREAM_CODEC.decode(buffer);
                    var fluidResult = FluidStack.OPTIONAL_STREAM_CODEC.decode(buffer);
                    int aeInputCount = buffer.readVarInt();
                    if (aeInputCount < 0 || aeInputCount > MAX_INPUTS) throw new IllegalArgumentException("Invalid AE input count");
                    var aeInputs = new ArrayList<GenericStack>(aeInputCount);
                    for (int index = 0; index < aeInputCount; index++) aeInputs.add(GenericStack.STREAM_CODEC.decode(buffer));
                    int aeOutputCount = buffer.readVarInt();
                    if (aeOutputCount < 0 || aeOutputCount > MAX_OUTPUTS) throw new IllegalArgumentException("Invalid AE output count");
                    var aeOutputs = new ArrayList<GenericStack>(aeOutputCount);
                    for (int index = 0; index < aeOutputCount; index++) aeOutputs.add(GenericStack.STREAM_CODEC.decode(buffer));
                    return new MatterFabricationRecipe(ingredients, catalysts, results, fluidInput, fluidResult, aeInputs, aeOutputs,
                            buffer.readVarInt(), buffer.readDouble(), buffer.readBoolean());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buffer, MatterFabricationRecipe recipe) {
                    buffer.writeVarInt(recipe.ingredients.size());
                    for (var counted : recipe.ingredients) {
                        Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, counted.ingredient);
                        buffer.writeVarInt(counted.count);
                    }
                    buffer.writeVarInt(recipe.catalysts.size());
                    for (var counted : recipe.catalysts) {
                        Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, counted.ingredient);
                        buffer.writeVarInt(counted.count);
                    }
                    buffer.writeVarInt(recipe.results().size());
                    for (var result : recipe.results()) {
                        ItemStack.STREAM_CODEC.encode(buffer, result);
                    }
                    FluidStack.OPTIONAL_STREAM_CODEC.encode(buffer, recipe.fluidInput());
                    FluidStack.OPTIONAL_STREAM_CODEC.encode(buffer, recipe.fluidResult());
                    buffer.writeVarInt(recipe.aeInputs().size());
                    for (var input : recipe.aeInputs()) GenericStack.STREAM_CODEC.encode(buffer, input);
                    buffer.writeVarInt(recipe.aeOutputs().size());
                    for (var output : recipe.aeOutputs()) GenericStack.STREAM_CODEC.encode(buffer, output);
                    buffer.writeVarInt(recipe.processingTime);
                    buffer.writeDouble(recipe.aePerTick);
                    buffer.writeBoolean(recipe.requiresResearch);
                }
            };

    public static RecipeSerializer<MatterFabricationRecipe> serializer() {
        return new RecipeSerializer<>(CODEC, STREAM_CODEC);
    }
}
