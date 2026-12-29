package com.atir.molecularmanipulator.integration.guideme;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import com.atir.molecularmanipulator.client.DisplayNumbers;
import com.atir.molecularmanipulator.crafting.MatterFabricationRecipe;
import com.atir.molecularmanipulator.registry.ModContent;
import com.atir.molecularmanipulator.research.MatterResearchApi;
import guideme.compiler.tags.RecipeTypeMappingSupplier;
import guideme.document.DefaultStyles;
import guideme.document.block.LytBlock;
import guideme.document.block.LytParagraph;
import guideme.document.block.LytSlotGrid;
import guideme.document.block.recipes.LytStandardRecipeBox;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.RecipeHolder;

/** GuideME's shared recipe extension also supports RecipeFor in the AE2 guide. */
public final class MatterFabricationGuideRecipes implements RecipeTypeMappingSupplier {
    @Override
    public void collect(RecipeTypeMappings mappings) {
        mappings.add(ModContent.MATTER_FABRICATION_RECIPE_TYPE.get(), MatterFabricationGuideRecipes::create);
    }

    public static LytBlock create(RecipeHolder<MatterFabricationRecipe> holder) {
        var recipe = holder.value();
        var box = LytStandardRecipeBox.builder()
                .icon(ModContent.MATTER_FABRICATION_CONTROLLER_ITEM.get())
                .title(Component.translatable("gui.molecularmanipulator.fabrication.jei_title").getString());
        int inputCount = recipe.ingredients().size()
                + (int) recipe.aeInputs().stream().filter(input -> input.what() instanceof AEItemKey).count();
        if (inputCount > 0) {
            int columns = Math.min(3, inputCount);
            var inputs = new LytSlotGrid(columns, Math.ceilDiv(inputCount, columns));
            inputs.setRenderEmptySlots(false);
            for (int i = 0; i < recipe.ingredients().size(); i++) {
                var counted = recipe.ingredients().get(i);
                var choices = counted.ingredient().items().<SlotDisplay>map(item ->
                        new SlotDisplay.ItemStackSlotDisplay(ItemStackTemplate.fromNonEmptyStack(GenericStack.wrapInItemStack(
                                new GenericStack(AEItemKey.of(item.value()), counted.count()))))).toList();
                inputs.setDisplay(i % columns, i / columns, new SlotDisplay.Composite(choices));
            }
            int index = recipe.ingredients().size();
            for (var input : recipe.aeInputs()) {
                if (input.what() instanceof AEItemKey item) {
                    inputs.setItem(index % columns, index / columns,
                            ItemStackTemplate.fromNonEmptyStack(GenericStack.wrapInItemStack(input)));
                    index++;
                }
            }
            box.input(inputs);
        }
        if (!recipe.results().isEmpty()) {
            var outputs = new LytSlotGrid(recipe.results().size(), 1);
            for (int i = 0; i < recipe.results().size(); i++) outputs.setItem(i, 0, ItemStackTemplate.fromNonEmptyStack(recipe.results().get(i)));
            box.output(outputs);
        }
        var level = Minecraft.getInstance().level;
        String owners = level == null ? "" : MatterResearchApi.definitions(level).stream()
                .filter(research -> research.value().unlocks().contains(holder.id().identifier()))
                .map(research -> Component.translatable(research.value().title()).getString())
                .collect(Collectors.joining(" / "));
        box.addTop(paragraph(owners.isEmpty()
                ? Component.translatable("gui.molecularmanipulator.fabrication.jei."
                        + (recipe.requiresResearch() ? "unassigned" : "no_research")).getString()
                : text("unlock", owners)));
        if (!recipe.fluidInput().isEmpty()) box.addBottom(paragraph(text("fluid_input",
                recipe.fluidInput().getHoverName().getString(), DisplayNumbers.exact(recipe.fluidInput().getAmount()))));
        for (var input : recipe.aeInputs()) box.addBottom(paragraph(text("ae_input",
                input.what().getDisplayName().getString(), DisplayNumbers.compact(input.amount()))));
        for (var catalyst : recipe.catalysts()) box.addBottom(paragraph(text("catalyst",
                catalyst.ingredient().items().map(item -> item.value().getDefaultInstance().getHoverName().getString())
                        .collect(Collectors.joining(" / ")),
                DisplayNumbers.exact(catalyst.count()))));
        if (!recipe.fluidResult().isEmpty()) box.addBottom(paragraph(text("fluid_output",
                recipe.fluidResult().getHoverName().getString(), DisplayNumbers.exact(recipe.fluidResult().getAmount()))));
        for (var output : recipe.aeOutputs()) box.addBottom(paragraph(text("ae_output",
                output.what().getDisplayName().getString(), DisplayNumbers.exact(output.amount()))));
        box.addBottom(paragraph(text("stats", DisplayNumbers.exact(recipe.processingTime() / 20.0),
                DisplayNumbers.exact(recipe.aePerTick()))));
        return box.build(holder);
    }

    private static String text(String key, Object... args) {
        return Component.translatable("guide.molecularmanipulator.fabrication." + key, args).getString();
    }

    private static LytParagraph paragraph(String text) {
        var paragraph = new LytParagraph();
        paragraph.setStyle(DefaultStyles.CRAFTING_RECIPE_TYPE);
        paragraph.appendText(text);
        return paragraph;
    }
}
