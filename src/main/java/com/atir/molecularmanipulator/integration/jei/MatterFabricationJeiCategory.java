package com.atir.molecularmanipulator.integration.jei;

import appeng.client.api.AEKeyRendering;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import com.atir.molecularmanipulator.MolecularManipulator;
import com.atir.molecularmanipulator.client.AeUiTheme;
import com.atir.molecularmanipulator.client.DisplayNumbers;
import com.atir.molecularmanipulator.crafting.MatterFabricationRecipe;
import com.atir.molecularmanipulator.registry.ModContent;
import com.atir.molecularmanipulator.research.MatterResearchApi;
import java.util.*;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IJeiHelpers;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.api.ingredients.rendering.IIngredientRenderContext;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.runtime.IIngredientManager;
import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.fluids.FluidStack;

/** Compact AE recipe sheet with labeled reusable catalysts in the material flow. */
public final class MatterFabricationJeiCategory implements IRecipeCategory<MatterFabricationRecipe> {
    public static final IRecipeType<MatterFabricationRecipe> TYPE = IRecipeType.create(
            MolecularManipulator.id("matter_fabrication_processing"), MatterFabricationRecipe.class);
    private final IDrawable icon, slot;
    private final IIngredientManager ingredients;
    private final Map<MatterFabricationRecipe, StageInfo> stages = new WeakHashMap<>();
    private static final int FOOTER_TOP = 81;

    public MatterFabricationJeiCategory(IJeiHelpers helpers) {
        this.ingredients = helpers.getIngredientManager();
        var helper = helpers.getGuiHelper();
        icon = helper.createDrawableItemStack(new ItemStack(ModContent.MATTER_FABRICATION_CONTROLLER_ITEM.get()));
        slot = helper.createDrawable(Identifier.parse("ae2:textures/guis/terminal.png"), 7, 17, 18, 18);
    }
    @Override public IRecipeType<MatterFabricationRecipe> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("gui.molecularmanipulator.fabrication.jei_title"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return 184; }
    @Override public int getHeight() { return 100; }
    private static int inputColumns(int count) { return count > 9 ? 4 : count == 4 ? 2 : Math.min(3, count); }
    public static int inputX(int count, int index) {
        int columns = inputColumns(count), rowItems = Math.min(columns, count - index / columns * columns);
        return 8 + ((count > 9 ? 4 : 3) - rowItems) * 9 + index % columns * 18;
    }
    public static int inputY(int count, int index) {
        int columns = inputColumns(count), rows = (count + columns - 1) / columns;
        return 24 + (3 - rows) * 9 + index / columns * 18;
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
            addAeStack(builder.addInputSlot(inputX(inputCount, index), inputY(inputCount, index))
                    .setBackground(slot, -1, -1), recipe.aeInputs().get(i));
        }
        for (int i = 0; i < recipe.catalysts().size(); i++) {
            var counted = recipe.catalysts().get(i);
            int index = recipe.ingredients().size() + recipe.aeInputs().size() + i;
            addCountedItems(builder.addSlot(RecipeIngredientRole.CRAFTING_STATION, inputX(inputCount, index), inputY(inputCount, index))
                    .setSlotName("fabrication_catalyst_" + i).setBackground(slot, -1, -1), counted, true);
        }
        if (!recipe.fluidInput().isEmpty()) {
            addFluid(builder.addInputSlot(inputCount == 0 ? 35 : inputCount > 9 ? 80 : 72, 42)
                    .setBackground(slot, -1, -1), recipe.fluidInput());
        }
        int outputs = recipe.results().size() + (recipe.fluidResult().isEmpty() ? 0 : 1) + recipe.aeOutputs().size();
        for (int i = 0; i < recipe.results().size(); i++) {
            var result = recipe.results().get(i);
            addItem(builder.addOutputSlot(outputX(outputs, i), outputY(outputs, i))
                    .setBackground(slot, -1, -1).add(result), result.getCount(), false);
        }
        int outputIndex = recipe.results().size();
        if (!recipe.fluidResult().isEmpty()) {
            addFluid(builder.addOutputSlot(outputX(outputs, outputIndex), outputY(outputs, outputIndex))
                    .setBackground(slot, -1, -1), recipe.fluidResult());
            outputIndex++;
        }
        for (var output : recipe.aeOutputs()) {
            addAeStack(builder.addOutputSlot(outputX(outputs, outputIndex), outputY(outputs, outputIndex))
                    .setBackground(slot, -1, -1), output);
            outputIndex++;
        }
    }

    private void addAeStack(IRecipeSlotBuilder slot, GenericStack stack) {
        long amount = stack.amount();
        if (stack.what() instanceof AEItemKey item) {
            slot.setSlotName(JeiAeStackAmounts.slotName(amount));
            addItem(slot.add(item.toStack((int) Math.min(Integer.MAX_VALUE, amount))), amount, false);
        } else if (stack.what() instanceof AEFluidKey fluid) {
            slot.setSlotName(JeiAeStackAmounts.slotName(amount));
            if (amount <= Integer.MAX_VALUE) {
                addFluid(slot, fluid.toStack((int) amount));
            } else {
                // The typed ingredient still identifies the fluid; only the recipe metadata carries the long amount.
                slot.add(NeoForgeTypes.FLUID_STACK, fluid.toStack(Integer.MAX_VALUE))
                        .setCustomRenderer(NeoForgeTypes.FLUID_STACK, new LongFluidRenderer(fluid, amount));
                addLabels(slot, amount, false);
            }
        } else if (MatterFabricationJeiIngredients.add(slot, stack, ingredients)) {
            addLabels(slot, amount, false);
            addQuantityTooltip(slot, amount);
        }
    }

    private static void addCountedItems(IRecipeSlotBuilder slot, MatterFabricationRecipe.CountedIngredient counted,
            boolean catalyst) {
        int count = counted.count();
        for (var stack : counted.ingredient().display().resolveForStacks(slot.getContextMap())) {
            slot.add(VanillaTypes.ITEM_STACK, stack.getCount() == count ? stack : stack.copyWithCount(count));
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
        slot.add(NeoForgeTypes.FLUID_STACK, fluid).setFluidRenderer(fluid.getAmount(), false, 16, 16);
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

    /** JEI 29.54 still requires its old abstract methods alongside the context-aware overloads. */
    private interface SlotRenderer<T> extends IIngredientRenderer<T> {
        @Override void render(GuiGraphicsExtractor graphics, T ingredient, int x, int y, IIngredientRenderContext context);
        @Override List<Component> getTooltip(T ingredient, Item.TooltipContext context, Player player, TooltipFlag flag);

        @SuppressWarnings("removal")
        @Override default void render(GuiGraphicsExtractor graphics, T ingredient) {
            render(graphics, ingredient, 0, 0, IIngredientRenderContext.INGREDIENT);
        }

        @SuppressWarnings("removal")
        @Override default List<Component> getTooltip(T ingredient, TooltipFlag flag) {
            var mc = Minecraft.getInstance();
            return getTooltip(ingredient, Item.TooltipContext.of(mc.level), mc.player, flag);
        }
    }

    /** Retain the real ItemStack count for JEI lookups and transfer; the slot overlay owns the visible count. */
    private enum ItemIconRenderer implements SlotRenderer<ItemStack>, SelfDecoratedJeiRenderer {
        INSTANCE;

        @Override public void render(GuiGraphicsExtractor graphics, ItemStack ingredient, int x, int y,
                IIngredientRenderContext context) {
            graphics.fakeItem(ingredient, x, y);
            if (context.renderDecorations()) graphics.itemDecorations(Minecraft.getInstance().font, ingredient, x, y, "");
        }

        @Override public List<Component> getTooltip(ItemStack ingredient, Item.TooltipContext context,
                Player player, TooltipFlag flag) {
            return ingredient.getTooltipLines(context, player, flag);
        }
    }

    private record LongFluidRenderer(AEFluidKey key, long amount) implements SlotRenderer<FluidStack> {
        @Override public void render(GuiGraphicsExtractor graphics, FluidStack ingredient, int x, int y,
                IIngredientRenderContext context) {
            AEKeyRendering.drawInGui(Minecraft.getInstance(), graphics, x, y, key);
        }

        @Override public List<Component> getTooltip(FluidStack ingredient, Item.TooltipContext context,
                Player player, TooltipFlag flag) {
            return List.of(ingredient.getHoverName(), text("amount", DisplayNumbers.exact(amount) + " mB"));
        }
    }

    private record SlotLabels(SlotLabel bottom, SlotLabel top) implements IDrawable {
        @Override public int getWidth() { return 16; }
        @Override public int getHeight() { return 16; }

        @Override public void draw(GuiGraphicsExtractor graphics, int x, int y) {
            bottom.draw(graphics, x + 15, y + 15);
            if (top != null) top.draw(graphics, x + 15, y + 7);
        }
    }

    private record SlotLabel(String text, int width, float scale) {
        private static SlotLabel of(Font font, String text, float maxScale) {
            int width = font.width(text);
            return new SlotLabel(text, width, Math.min(maxScale, 15.0F / Math.max(1, width)));
        }

        private void draw(GuiGraphicsExtractor graphics, int right, int bottom) {
            var pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(right, bottom);
            pose.scale(scale, scale);
            graphics.text(Minecraft.getInstance().font, text, -width, -8, 0xFFFFFFFF, true);
            pose.popMatrix();
        }
    }

    private static int outputX(int count, int index) { return Math.min(2, count - index / 2 * 2) == 1 ? 146 : 136 + index % 2 * 20; }
    private static int outputY(int count, int index) {
        return count <= 2 ? 42 : count <= 4 ? 33 + index / 2 * 20 : 24 + index / 2 * 18;
    }

    @Override public void draw(MatterFabricationRecipe recipe, IRecipeSlotsView slots, GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
        var font = Minecraft.getInstance().font;
        AeUiTheme.panel(graphics, 0, 0, getWidth(), getHeight());
        AeUiTheme.insetPanel(graphics, 0, 0, 184, 19);
        var info = stages.getOrDefault(recipe, new StageInfo(text("unassigned"), List.of(), AeUiTheme.WARNING));
        graphics.fill(0, 0, 3, 19, info.color());
        var label = info.label();
        if (font.width(label) > 168) label = Component.literal(font.plainSubstrByWidth(label.getString(), 168 - font.width("…")) + "…");
        graphics.text(font, label, 8, 5, AeUiTheme.PRIMARY_TEXT, false);
        graphics.fill(98, 49, 117, 52, AeUiTheme.SHADOW);
        for (int i = 0; i < 4; i++) graphics.fill(115 + i, 46 + i, 116 + i, 55 - i, AeUiTheme.SHADOW);
        int duration = Math.max(20, recipe.processingTime());
        int progress = (int) (18 * (Util.getMillis() / 50 % duration) / duration);
        graphics.fill(98, 50, 98 + progress, 51, AeUiTheme.CYAN);
        graphics.fill(8, FOOTER_TOP, 176, FOOTER_TOP + 1, AeUiTheme.PANEL_INSET);
        AeUiTheme.label(graphics, font, text("time", format(recipe.processingTime() / 20.0)), 8, FOOTER_TOP + 6, 74, AeUiTheme.PRIMARY_TEXT);
        var power = Component.literal(format(recipe.aePerTick()) + " AE/t");
        AeUiTheme.label(graphics, font, power, 176 - Math.min(90, font.width(power)), FOOTER_TOP + 6, 90, AeUiTheme.PRIMARY_TEXT);
    }

    @Override public void getTooltip(ITooltipBuilder tooltip, MatterFabricationRecipe recipe, IRecipeSlotsView slots, double mouseX, double mouseY) {
        tooltip.addAll(tooltipLines(recipe, mouseY));
    }
    List<Component> tooltipLines(MatterFabricationRecipe recipe, double mouseY) {
        if (mouseY < 19) return stages.getOrDefault(recipe, resolveStage(recipe)).tooltip();
        if (mouseY >= FOOTER_TOP) return List.of(text("base_stats"), text("time", DisplayNumbers.exact(recipe.processingTime() / 20.0)),
                Component.literal(DisplayNumbers.exact(recipe.aePerTick()) + " AE/t"));
        return List.of();
    }
    @Override public boolean needsRecipeBorder() { return false; }

    private static StageInfo resolveStage(MatterFabricationRecipe recipe) {
        var level = Minecraft.getInstance().level;
        if (level != null) {
            var ids = com.atir.molecularmanipulator.crafting.MatterRecipeIndex.get(level).fabrication().stream()
                    .filter(holder -> holder.value() == recipe).map(holder -> holder.id().identifier()).toList();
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
                return new StageInfo(label, List.copyOf(tips), AeUiTheme.ACCENT);
            }
        }
        var label = text(recipe.requiresResearch() ? "unassigned" : "no_research");
        return new StageInfo(label, List.of(label), recipe.requiresResearch() ? AeUiTheme.WARNING : AeUiTheme.MUTED_TEXT);
    }
    private record StageInfo(Component label, List<Component> tooltip, int color) {}
    private static Component text(String key, Object... args) { return Component.translatable("gui.molecularmanipulator.fabrication.jei." + key, args); }
    private static String format(double value) {
        return DisplayNumbers.compact(value);
    }

}
