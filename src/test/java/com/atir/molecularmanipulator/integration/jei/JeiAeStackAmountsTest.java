package com.atir.molecularmanipulator.integration.jei;

import static org.junit.jupiter.api.Assertions.*;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.forge.ForgeTypes;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.runtime.IIngredientManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

class JeiAeStackAmountsTest {
    static {
        if (net.minecraftforge.fml.loading.LoadingModList.get() == null) {
            net.minecraftforge.fml.loading.LoadingModList.of(List.of(), List.of(), null);
        }
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test
    void nativeFluidKeepsItsTagAndFullRecipeQuantity() {
        long amount = 3_000_000_001L;
        var tag = new CompoundTag();
        tag.putString("variant", "well");
        var key = AEFluidKey.of(new FluidStack(Fluids.WATER, 1, tag));
        var ingredients = new MatterFabricationJeiIngredients((IIngredientManager) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[] {IIngredientManager.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getRegisteredIngredientTypes")) return List.of(ForgeTypes.FLUID_STACK);
                    if (method.getName().equals("getIngredientRenderer")) return null;
                    throw new UnsupportedOperationException(method.getName());
                }));
        String[] name = {null};
        FluidStack[] ingredient = {null};
        var slotBuilder = (IRecipeSlotBuilder) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] {IRecipeSlotBuilder.class}, (proxy, method, args) -> {
                    if (method.getName().equals("setSlotName")) name[0] = (String) args[0];
                    if (method.getName().equals("addIngredient")) {
                        assertSame(ForgeTypes.FLUID_STACK, args[0]);
                        ingredient[0] = (FluidStack) args[1];
                    }
                    return proxy;
                });

        ingredients.add(slotBuilder, new GenericStack(key, amount));
        var restored = JeiAeStackAmounts.restore(slot(name[0]), GenericStack.fromFluidStack(ingredient[0]));
        assertEquals(key, restored.what());
        assertEquals(amount, restored.amount());
    }

    @Test
    void unrelatedSlotsAndInvalidMetadataRetainTheOriginalQuantity() {
        var stack = new GenericStack(AEItemKey.of(Items.DIAMOND), 16);
        for (var name : new String[] {"", "othermod:amount/128", "molecularmanipulator:ae_stack_amount/0",
                "molecularmanipulator:ae_stack_amount/-4", "molecularmanipulator:ae_stack_amount/not_a_number",
                "molecularmanipulator:ae_stack_amount/9223372036854775808"}) {
            assertSame(stack, JeiAeStackAmounts.restore(slot(name), stack));
            assertEquals(16, JeiAeStackAmounts.amount(slot(name), 16));
        }
        assertSame(stack, JeiAeStackAmounts.restore(slot(null), stack));
        assertNull(JeiAeStackAmounts.restore(slot(JeiAeStackAmounts.slotName(128)), null));
    }

    private static IRecipeSlotView slot(String name) {
        return (IRecipeSlotView) Proxy.newProxyInstance(JeiAeStackAmountsTest.class.getClassLoader(),
                new Class<?>[] { IRecipeSlotView.class }, (proxy, method, args) -> {
                    if (method.getName().equals("getSlotName")) return Optional.ofNullable(name);
                    throw new UnsupportedOperationException(method.getName());
                });
    }
}
