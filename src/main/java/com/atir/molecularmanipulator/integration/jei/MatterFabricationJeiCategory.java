package com.atir.molecularmanipulator.integration.jei;

import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import net.minecraft.client.gui.Font;
import net.minecraftforge.fluids.FluidStack;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.IIngredientRenderer;
import net.minecraft.world.item.TooltipFlag;
import com.atir.molecularmanipulator.MolecularManipulator;
import com.atir.molecularmanipulator.client.OmniUiTheme;
import com.atir.molecularmanipulator.client.DisplayNumbers;
import com.atir.molecularmanipulator.crafting.MatterFabricationRecipe;
import com.atir.molecularmanipulator.registry.ModContent;
import com.atir.molecularmanipulator.research.MatterResearchApi;
import java.util.*;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.forge.ForgeTypes;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Compact AE recipe sheet with labeled reusable catalysts in the material flow. */
public final class MatterFabricationJeiCategory implements IRecipeCategory<MatterFabricationRecipe> {
    public static final RecipeType<MatterFabricationRecipe> TYPE = new RecipeType<>(
            MolecularManipulator.id("matter_fabrication_processing"), MatterFabricationRecipe.class);
    private final IDrawable icon, slot;
    private final MatterFabricationJeiIngredients aeIngredients;
    private final Map<MatterFabricationRecipe, StageInfo> stages = new WeakHashMap<>();
    private static final int FOOTER_TOP = 99;

    public MatterFabricationJeiCategory(IGuiHelper helper, IIngredientManager ingredientManager) {
        icon = helper.createDrawableItemStack(new ItemStack(ModContent.MATTER_FABRICATION_CONTROLLER_ITEM.get()));
        slot = ConsoleSlotBackground.INPUT;
        aeIngredients = new MatterFabricationJeiIngredients(ingredientManager);
    }
    @Override public RecipeType<MatterFabricationRecipe> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("gui.molecularmanipulator.fabrication.jei_title"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return 202; }
    @Override public int getHeight() { return FOOTER_TOP + 19; }
    private static int inputColumns(int count) { return count > 9 ? 4 : count == 4 ? 2 : Math.min(3, count); }
    private static int inputX(int count, int index) {
        int columns = inputColumns(count), rowItems = Math.min(columns, count - index / columns * columns);
        return 8 + ((count > 9 ? 4 : 3) - rowItems) * 9 + index % columns * 18;
    }
    private static int inputY(int count, int index) {
        int columns = inputColumns(count), rows = (count + columns - 1) / columns;
        return 33 + (3 - rows) * 9 + index / columns * 18;
    }

    @Override public void setRecipe(IRecipeLayoutBuilder builder, MatterFabricationRecipe recipe, IFocusGroup focuses) {
        stages.put(recipe, resolveStage(recipe));
        int inputCount = recipe.ingredients().size() + recipe.aeInputs().size() + recipe.catalysts().size();
        for (int i = 0; i < recipe.ingredients().size(); i++) {
            var counted = recipe.ingredients().get(i);
            addCountedItems(builder.addInputSlot(inputX(inputCount, i), inputY(inputCount, i))
                    .setSlotName("fabrication_input_" + i).setBackground(slot, -1, -1), counted, false);
        }
        for (int i = 0; i < recipe.aeInputs().size(); i++) {
            int index = recipe.ingredients().size() + i;
            aeIngredients.add(builder.addInputSlot(inputX(inputCount, index), inputY(inputCount, index))
                    .setBackground(slot, -1, -1), recipe.aeInputs().get(i));
        }
        for (int i = 0; i < recipe.catalysts().size(); i++) {
            var counted = recipe.catalysts().get(i);
            int index = recipe.ingredients().size() + recipe.aeInputs().size() + i;
            addCountedItems(builder.addSlot(RecipeIngredientRole.CATALYST, inputX(inputCount, index), inputY(inputCount, index))
                    .setSlotName("fabrication_catalyst_" + i).setBackground(slot, -1, -1), counted, true);
        }
        if (!recipe.fluidInput().isEmpty()) {
            addFluid(builder.addInputSlot(inputCount == 0 ? 35 : inputCount > 9 ? 80 : 72, 51)
                    .setBackground(slot, -1, -1), recipe.fluidInput());
        }
        int outputs = recipe.results().size() + (recipe.fluidResult().isEmpty() ? 0 : 1) + recipe.aeOutputs().size();
        for (int i = 0; i < recipe.results().size(); i++) {
            var result = recipe.results().get(i);
            addItem(builder.addOutputSlot(outputX(outputs, i), outputY(outputs, i))
                    .setBackground(slot, -1, -1).addItemStack(result), result.getCount(), false);
        }
        int outputIndex = recipe.results().size();
        if (!recipe.fluidResult().isEmpty()) {
            addFluid(builder.addOutputSlot(outputX(outputs, outputIndex), outputY(outputs, outputIndex))
                    .setBackground(slot, -1, -1), recipe.fluidResult());
            outputIndex++;
        }
        for (var output : recipe.aeOutputs()) {
            aeIngredients.add(builder.addOutputSlot(outputX(outputs, outputIndex), outputY(outputs, outputIndex))
                    .setBackground(slot, -1, -1), output);
            outputIndex++;
        }
    }

    /** Keep ordinary counted ingredients readable after large recipe-cost increases. */
    private static void addCountedItems(IRecipeSlotBuilder slot, MatterFabricationRecipe.CountedIngredient counted,
            boolean catalyst) {
        int count = counted.count();
        for (var stack : counted.ingredient().getItems()) {
            slot.addIngredient(VanillaTypes.ITEM_STACK, stack.getCount() == count ? stack : stack.copyWithCount(count));
        }
        addItem(slot, count, catalyst);
    }

    private static void addItem(IRecipeSlotBuilder slot, long amount, boolean catalyst) {
        slot.setCustomRenderer(VanillaTypes.ITEM_STACK, ItemIconRenderer.INSTANCE);
        addLabels(slot, amount, catalyst);
        addQuantityTooltip(slot, amount);
        if (catalyst) slot.addRichTooltipCallback((view, tooltip) -> tooltip.add(text("catalyst")));
    }

    private static void addFluid(IRecipeSlotBuilder slot, FluidStack fluid) {
        slot.addIngredient(ForgeTypes.FLUID_STACK, fluid).setFluidRenderer(fluid.getAmount(), false, 16, 16);
        addLabels(slot, fluid.getAmount(), false);
    }

    private static void addQuantityTooltip(IRecipeSlotBuilder slot, long amount) {
        var quantity = text("amount", DisplayNumbers.exact(amount));
        slot.addRichTooltipCallback((view, tooltip) -> tooltip.add(quantity));
    }

    private static void addLabels(IRecipeSlotBuilder slot, long amount, boolean catalyst) {
        String count = amount > 1 ? DisplayNumbers.compact(amount) : "";
        if (catalyst || !count.isEmpty()) {
            var font = Minecraft.getInstance().font;
            slot.setOverlay(catalyst ? new SlotLabels(SlotLabel.of(font, text("catalysts").getString(), 0.6F),
                    count.isEmpty() ? null : SlotLabel.of(font, count, 0.75F))
                    : new SlotLabels(SlotLabel.of(font, count, 1), null), 0, 0);
        }
    }

    /** Retain the real ItemStack count for JEI lookups and transfer; the slot overlay owns the visible count. */
    private enum ItemIconRenderer implements IIngredientRenderer<ItemStack>, SelfDecoratedJeiRenderer {
        INSTANCE;

        @Override public void render(GuiGraphics graphics, ItemStack ingredient) {
            graphics.renderFakeItem(ingredient, 0, 0);
            graphics.renderItemDecorations(Minecraft.getInstance().font, ingredient, 0, 0, "");
        }

        @Override public List<Component> getTooltip(ItemStack ingredient, TooltipFlag flag) {
            var mc = Minecraft.getInstance();
            return ingredient.getTooltipLines(mc.player, flag);
        }
    }

    private record SlotLabels(SlotLabel bottom, SlotLabel top) implements IDrawable {
        @Override public int getWidth() { return 16; }
        @Override public int getHeight() { return 16; }

        @Override public void draw(GuiGraphics graphics, int x, int y) {
            bottom.draw(graphics, x + 15, y + 15);
            if (top != null) top.draw(graphics, x + 15, y + 7);
        }
    }

    private record SlotLabel(String text, int width, float scale) {
        private static SlotLabel of(Font font, String text, float maxScale) {
            int width = font.width(text);
            return new SlotLabel(text, width, Math.min(maxScale, 15.0F / Math.max(1, width)));
        }

        private void draw(GuiGraphics graphics, int right, int bottom) {
            var pose = graphics.pose();
            pose.pushPose();
            pose.translate(right, bottom, 0);
            pose.scale(scale, scale, 1);
            graphics.drawString(Minecraft.getInstance().font, text, -width, -8, 0xFFFFFF, true);
            pose.popPose();
        }
    }

    private static int outputColumns(int count) {
        return count > 9 ? 4 : count > 6 ? 3 : 2;
    }

    private static int outputX(int count, int index) {
        int columns = outputColumns(count);
        int rowItems = Math.min(columns, count - index / columns * columns);
        return 151 - (rowItems - 1) * 9 + index % columns * 18;
    }

    private static int outputY(int count, int index) {
        int columns = outputColumns(count);
        int rows = (count + columns - 1) / columns;
        return 24 + (4 - rows) * 9 + index / columns * 18;
    }

    @Override public void draw(MatterFabricationRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        var font = Minecraft.getInstance().font;
        OmniUiTheme.panel(graphics, 0, 0, getWidth(), getHeight());
        graphics.fill(1, 1, getWidth() - 1, 19, OmniUiTheme.PANEL_INSET);
        var info = stages.getOrDefault(recipe, new StageInfo(text("unassigned"), List.of(), OmniUiTheme.WARNING));
        graphics.fill(0, 0, 3, 19, info.color());
        var label = info.label();
        int labelWidth = getWidth() - 16;
        if (font.width(label) > labelWidth) label = Component.literal(font.plainSubstrByWidth(label.getString(), labelWidth - font.width("…")) + "…");
        graphics.drawString(font, label, 8, 5, OmniUiTheme.PRIMARY_TEXT, false);
        graphics.fill(98, 58, 117, 61, OmniUiTheme.SHADOW);
        for (int i = 0; i < 4; i++) graphics.fill(115 + i, 55 + i, 122 - i, 64 - i, OmniUiTheme.SHADOW);
        int duration = Math.max(20, recipe.processingTime());
        int progress = (int) (18 * (Util.getMillis() / 50 % duration) / duration);
        graphics.fill(98, 59, 98 + progress, 60, OmniUiTheme.CYAN);
        graphics.fill(8, FOOTER_TOP, getWidth() - 8, FOOTER_TOP + 1, OmniUiTheme.PANEL_INSET);
        OmniUiTheme.label(graphics, font, text("time", format(recipe.processingTime() / 20.0)), 8, FOOTER_TOP + 6, 74, OmniUiTheme.PRIMARY_TEXT);
        var power = Component.literal(format(recipe.aePerTick()) + " AE/t");
        OmniUiTheme.label(graphics, font, power, getWidth() - 8 - Math.min(90, font.width(power)), FOOTER_TOP + 6, 90, OmniUiTheme.PRIMARY_TEXT);
    }

    @Override public void getTooltip(ITooltipBuilder tooltip, MatterFabricationRecipe recipe, IRecipeSlotsView slots, double mouseX, double mouseY) {
        tooltip.addAll(tooltipLines(recipe, mouseY));
    }
    List<Component> tooltipLines(MatterFabricationRecipe recipe, double mouseY) {
        if (mouseY < 19) return stages.computeIfAbsent(recipe, MatterFabricationJeiCategory::resolveStage).tooltip();
        if (mouseY >= FOOTER_TOP) return List.of(text("base_stats"), text("time", DisplayNumbers.exact(recipe.processingTime() / 20.0)),
                Component.literal(DisplayNumbers.exact(recipe.aePerTick()) + " AE/t"));
        return List.of();
    }
    @Override public boolean needsRecipeBorder() { return false; }

    private static StageInfo resolveStage(MatterFabricationRecipe recipe) {
        var level = Minecraft.getInstance().level;
        if (level != null) {
            var ids = com.atir.molecularmanipulator.crafting.MatterRecipeIndex.get(level).fabrication().stream()
                    .filter(holder -> holder.value() == recipe).map(holder -> holder.id()).toList();
            var owners = MatterResearchApi.definitions(level).stream()
                    .filter(holder -> holder.value().unlocks().stream().anyMatch(ids::contains)).toList();
            if (!owners.isEmpty()) {
                var label = Component.empty(); var tips = new ArrayList<Component>(); tips.add(text("unlock_heading"));
                for (var holder : owners) {
                    var name = Component.translatable(holder.value().title());
                    if (!label.getSiblings().isEmpty()) label.append(" / ");
                    label.append(name);
                    tips.add(holder.value().stage() > 0
                            ? text("stage_detail", holder.value().stage(), name) : name);
                }
                tips.add(text("initial_unlock")); tips.add(text("base_stats"));
                return new StageInfo(label, List.copyOf(tips), OmniUiTheme.ACCENT);
            }
        }
        var label = text(recipe.requiresResearch() ? "unassigned" : "no_research");
        return new StageInfo(label, List.of(label), recipe.requiresResearch() ? OmniUiTheme.WARNING : OmniUiTheme.MUTED_TEXT);
    }
    private record StageInfo(Component label, List<Component> tooltip, int color) {}
    private static Component text(String key, Object... args) { return Component.translatable("gui.molecularmanipulator.fabrication.jei." + key, args); }
    private static String format(double value) {
        return DisplayNumbers.compact(value);
    }

}
