package com.atir.molecularmanipulator.blockentity;

import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.menu.ISubMenu;
import appeng.menu.locator.MenuHostLocator;
import net.minecraft.world.entity.player.Player;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Ensures custom PatternProviderBlockEntity subclasses override AE2's default
 * PatternProviderLogicHost menu entrypoints so external callers (such as EAEP's
 * crafting-monitor jump) open the custom menu instead of vanilla AE2's 9-slot UI.
 */
class PatternProviderMenuOverrideTest {
    private static final List<Class<? extends PatternProviderBlockEntity>> CUSTOM_PROVIDERS = List.of(
            MatterFabricationPatternAssemblyBlockEntity.class,
            MolecularAutoCrafterBlockEntity.class,
            MolecularCenterBlockEntity.class,
            MolecularManipulatorBlockEntity.class);

    @Test
    void everyCustomPatternProviderOverridesOpenMenuAndReturnToMainMenu() throws NoSuchMethodException {
        for (var providerClass : CUSTOM_PROVIDERS) {
            var openMenu = providerClass.getMethod("openMenu", Player.class, MenuHostLocator.class);
            var returnToMainMenu = providerClass.getMethod("returnToMainMenu", Player.class, ISubMenu.class);
            assertEquals(providerClass, openMenu.getDeclaringClass(),
                    () -> providerClass.getSimpleName() + " must override openMenu(Player, MenuHostLocator)");
            assertEquals(providerClass, returnToMainMenu.getDeclaringClass(),
                    () -> providerClass.getSimpleName() + " must override returnToMainMenu(Player, ISubMenu)");
        }
    }
}
