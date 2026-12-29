package com.atir.molecularmanipulator.client;

import static org.junit.jupiter.api.Assertions.*;

import appeng.util.Icon;
import appeng.client.gui.widgets.TabButton;
import com.atir.molecularmanipulator.menu.BuildingMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

class ResponsiveContainerScreenTest {
    @Test
    void screenshotViewportReportsTheFittedPanelAndKeepsLogicalMenuCoordinates() throws Exception {
        var screen = ResponsiveScreenTestFixture.create(567, 240, 430, 286);
        var bounds = screen.responsiveBounds();
        assertEquals(109, bounds.getX());
        assertEquals(4, bounds.getY());
        assertEquals(349, bounds.getWidth());
        assertEquals(232, bounds.getHeight());
        assertEquals(68, screen.getLeftPos());
        assertEquals(-23, screen.getTopPos());
        for (String style : new String[] {"molecular_center", "omni_computation", "matter_fabrication",
                "matter_fabrication_port", "matter_fabrication_pattern_assembly",
                "molecular_auto_crafter", "molecular_auto_crafter_config"}) {
            try (var stream = getClass().getResourceAsStream("/assets/ae2/screens/" + style + ".json")) {
                assertNotNull(stream);
                var json = com.google.gson.JsonParser.parseString(new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                var background = json.getAsJsonObject("generatedBackground");
                int w = background.get("width").getAsInt(), h = background.get("height").getAsInt();
                for (int[] viewport : new int[][] {{320, 240}, {567, 240}, {680, 288}, {854, 480}}) {
                    screen.viewport(viewport[0], viewport[1], w, h);
                    var area = screen.responsiveBounds();
                    assertTrue(area.getX() >= 4 && area.getY() >= 4);
                    assertTrue(area.getX() + area.getWidth() <= screen.width - 4);
                    assertTrue(area.getY() + area.getHeight() <= screen.height - 4);
                    for (int[] point : new int[][] {{10, 20}, {w / 2, h / 2}, {w - 9, h - 9}}) {
                        int x = screen.getLeftPos() + point[0], y = screen.getTopPos() + point[1];
                        assertEquals(x, screen.logicalMouseX(screen.responsiveScreenX(x)), 0.9);
                        assertEquals(y, screen.logicalMouseY(screen.responsiveScreenY(y)), 0.9);
                    }
                }
            }
        }
    }

    @Test
    void terminalReturnUsesTheNativeAeButtonAtThePanelsUpperLeftAndFitsWithItsScale() throws Exception {
        for (int[] view : new int[][] {{320, 240, 430, 286}, {320, 240, 400, 120},
                {567, 240, 430, 286}, {854, 480, 176, 278}}) {
            var screen = ResponsiveScreenTestFixture.create(view[0], view[1], view[2], view[3]);
            var localBounds = screen.responsiveBounds();
            var menu = ResponsiveScreenTestFixture.allocate(TerminalMenuProbe.class);
            menu.terminalAccess = true;
            ResponsiveScreenTestFixture.set(screen, "menu", menu);
            var addButton = ResponsiveContainerScreen.class.getDeclaredMethod("addTerminalButton");
            addButton.setAccessible(true);
            addButton.invoke(screen);
            assertEquals(1, screen.children().size());
            var button = assertInstanceOf(TabButton.class, screen.children().getFirst());
            assertEquals(TabButton.Style.BOX, button.getStyle());
            var icon = TabButton.class.getDeclaredField("icon"); icon.setAccessible(true);
            assertSame(Icon.BACK, icon.get(button));
            assertEquals(screen.getLeftPos() - 24, button.getX());
            assertEquals(screen.getTopPos(), button.getY());
            assertEquals(22, button.getWidth()); assertEquals(22, button.getHeight());
            assertTrue(button.visible);
            assertTrue(screen.screenContent.owns(button), "Return navigation must scale and restore with the panel");
            var bounds = screen.responsiveBounds();
            var area = screen.responsiveArea(button.getTooltipArea());
            assertTrue(area.getX() >= 4 && area.getY() >= 4, "The attached button must not be clipped");
            assertTrue(area.getX() + area.getWidth() <= bounds.getX(), "Do not cover the machine title");
            assertEquals(bounds.getY(), area.getY());
            assertEquals(List.of(rect(area)), screen.getExclusionZones().stream().map(ResponsiveContainerScreenTest::rect).toList(),
                    "Recipe viewers must avoid the attached button");
            int x = area.getX() + area.getWidth() / 2, y = area.getY() + area.getHeight() / 2;
            assertTrue(button.isMouseOver(screen.logicalMouseX(x), screen.logicalMouseY(y)));
            button.onPress(UiRenderRecorder.mouse(0, 0)); assertEquals(1, menu.returns);
            button.visible = false;
            assertTrue(screen.getExclusionZones().isEmpty());
            assertEquals(rect(localBounds), rect(screen.responsiveBounds()), "Local access keeps the existing fitted geometry");
        }
    }

    @Test
    void localBuildingAccessDoesNotExposeTerminalNavigationOrReserveExtraSpace() throws Exception {
        var screen = ResponsiveScreenTestFixture.create(320, 240, 400, 120);
        var before = screen.responsiveBounds();
        var menu = ResponsiveScreenTestFixture.allocate(TerminalMenuProbe.class);
        ResponsiveScreenTestFixture.set(screen, "menu", menu);
        var addButton = ResponsiveContainerScreen.class.getDeclaredMethod("addTerminalButton");
        addButton.setAccessible(true); addButton.invoke(screen);
        var button = assertInstanceOf(TabButton.class, screen.children().getFirst());
        assertFalse(button.visible); assertFalse(button.isMouseOver(button.getX() + 5, button.getY() + 5));
        assertEquals(rect(before), rect(screen.responsiveBounds())); assertTrue(screen.getExclusionZones().isEmpty());
    }

    @Test
    void injectedControlsRenderOnceInScreenSpaceAndRestoreWidgetOrder() {
        var content = new ResponsiveScreenWidgets();
        var machine = new ProbeControl(80, 20);
        var sidebar = new ProbeControl(1, 1);
        var darkMode = new ProbeControl(8, 136);
        content.own(machine);
        List<Renderable> renderables = new ArrayList<>(List.of(sidebar, machine, darkMode));
        var before = List.copyOf(renderables);
        var graphics = new UiRenderRecorder();
        var outerPose = new Matrix4f(UiRenderRecorder.matrix(graphics));
        content.render(graphics, renderables, 8, 9, 0, () -> {
            assertEquals(List.of(machine), renderables);
            graphics.pose().pushMatrix();
            try {
                graphics.pose().translate(54, 22);
                graphics.pose().scale(0.81F, 0.81F);
                for (var renderer : renderables) renderer.extractRenderState(graphics, -56, -16, 0);
            } finally { graphics.pose().popMatrix(); }
        });
        assertEquals(before, renderables);
        assertEquals(1, machine.renders);
        assertEquals(1, sidebar.renders);
        assertEquals(1, darkMode.renders);
        assertNotEquals(outerPose, machine.pose);
        assertEquals(outerPose, sidebar.pose);
        assertEquals(outerPose, darkMode.pose);
        assertEquals(8, sidebar.mouseX);
        assertEquals(9, sidebar.mouseY);
        assertEquals(outerPose, UiRenderRecorder.matrix(graphics));
        assertThrows(IllegalStateException.class, () -> content.render(graphics, renderables, 0, 0, 0, () -> {
            throw new IllegalStateException("render failure");
        }));
        assertEquals(before, renderables);
    }

    @Test
    void thirdPartyClickHoverDragScrollReleaseAndKeyboardKeepScreenCoordinates() throws Exception {
        var screen = ResponsiveScreenTestFixture.create(567, 240, 430, 286);
        var sidebar = new ProbeControl(1, 1);
        screen.inject(sidebar);
        screen.mouseMoved(8, 9);
        assertEquals(8, sidebar.mouseX);
        assertEquals(9, sidebar.mouseY);
        assertTrue(screen.mouseClicked(UiRenderRecorder.mouse(8, 9), false));
        assertSame(sidebar, screen.getFocused());
        assertTrue(screen.mouseDragged(UiRenderRecorder.mouse(12, 11), 4, 2));
        assertEquals(12, sidebar.mouseX);
        assertEquals(11, sidebar.mouseY);
        assertEquals(4, sidebar.dragX);
        assertEquals(2, sidebar.dragY);
        assertTrue(screen.mouseScrolled(8, 9, 0, -1));
        assertEquals(-1, sidebar.scroll);
        assertTrue(screen.charTyped(new net.minecraft.client.input.CharacterEvent('a')));
        assertEquals('a', sidebar.typed);
        assertTrue(screen.mouseReleased(UiRenderRecorder.mouse(200, 150)));
        assertEquals(200, sidebar.mouseX);
        assertFalse(screen.isDragging());
    }

    @Test
    void machineButtonReceivesLogicalCoordinatesWithoutRedispatchingToExternalControls() throws Exception {
        var screen = ResponsiveScreenTestFixture.create(567, 240, 430, 286);
        var machine = new ProbeControl(screen.getLeftPos() + 20, screen.getTopPos() + 30);
        var sidebar = new ProbeControl(1, 1);
        screen.inject(sidebar);
        screen.own(machine);
        int x = screen.responsiveScreenX(machine.x + 8);
        int y = screen.responsiveScreenY(machine.y + 8);
        assertTrue(screen.mouseClicked(UiRenderRecorder.mouse(x, y), false));
        assertSame(machine, screen.getFocused());
        assertEquals(machine.x + 8, machine.mouseX, 0.7);
        assertEquals(machine.y + 8, machine.mouseY, 0.7);
        assertEquals(1, sidebar.clickAttempts);
        assertEquals(List.of(sidebar, machine), screen.children());
    }

    @Test
    void ingredientBoundsFollowTheRenderedSlot() throws Exception {
        var screen = ResponsiveScreenTestFixture.create(567, 240, 430, 286);
        var inventory = new SimpleContainer(new ItemStack(Items.STONE));
        var slot = new Slot(inventory, 0, 20, 30);
        ResponsiveScreenTestFixture.set(screen, "hoveredSlot", slot);
        var bounds = screen.responsiveSlotBounds(slot);
        assertEquals(screen.responsiveScreenX(screen.getLeftPos() + slot.x), bounds.getX());
        assertEquals(screen.responsiveScreenY(screen.getTopPos() + slot.y), bounds.getY());
        assertTrue(bounds.getWidth() < 16);
        assertTrue(bounds.getHeight() < 16);
    }

    @Test
    void nativeExclusionAreasAreConvertedOnlyForExternalConsumers() throws Exception {
        var screen = ResponsiveScreenTestFixture.create(567, 240, 430, 286);
        var logicalArea = new net.minecraft.client.renderer.Rect2i(48, -13, 18, 18);
        ResponsiveScreenTestFixture.set(screen, "widgets", new appeng.client.gui.WidgetContainer(new appeng.client.gui.style.ScreenStyle()) {
            @Override
            public void addExclusionZones(List<net.minecraft.client.renderer.Rect2i> areas, net.minecraft.client.renderer.Rect2i bounds) {
                areas.add(logicalArea);
            }
        });
        var visualArea = screen.getExclusionZones().get(0);
        assertEquals(screen.responsiveScreenX(48), visualArea.getX());
        assertEquals(screen.responsiveScreenY(-13), visualArea.getY());
        assertTrue(visualArea.getWidth() < 18);
        ResponsiveScreenTestFixture.set(screen, "renderingScaledContent", true);
        assertSame(logicalArea, screen.getExclusionZones().get(0));
    }

    private static List<Integer> rect(net.minecraft.client.renderer.Rect2i bounds) {
        return List.of(bounds.getX(), bounds.getY(), bounds.getWidth(), bounds.getHeight());
    }

    private static final class TerminalMenuProbe extends BuildingMenu {
        int returns;
        private TerminalMenuProbe() { super(null, 0, null, null); }
        @Override public void requestTerminal() { returns++; }
    }

    private static final class ProbeControl implements GuiEventListener, Renderable, NarratableEntry {
        final int x, y;
        int renders, clickAttempts;
        double mouseX, mouseY, dragX, dragY, scroll;
        boolean focused;
        char typed;
        Matrix4f pose;
        ProbeControl(int x, int y) { this.x = x; this.y = y; }
        @Override public void extractRenderState(GuiGraphicsExtractor graphics, int x, int y, float tick) {
            renders++; mouseX = x; mouseY = y; pose = new Matrix4f(UiRenderRecorder.matrix(graphics));
        }
        @Override public boolean isMouseOver(double x, double y) { return x >= this.x && y >= this.y && x < this.x + 16 && y < this.y + 16; }
        @Override public void mouseMoved(double x, double y) { mouseX = x; mouseY = y; }
        @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) { double x = event.x(), y = event.y();  clickAttempts++; mouseMoved(x, y); return isMouseOver(x, y); }
        @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) { double x = event.x(), y = event.y();  mouseMoved(x, y); return true; }
        @Override public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dx, double dy) { double x = event.x(), y = event.y();  mouseMoved(x, y); dragX = dx; dragY = dy; return true; }
        @Override public boolean mouseScrolled(double x, double y, double horizontal, double delta) { mouseMoved(x, y); scroll = delta; return true; }
        @Override public boolean charTyped(net.minecraft.client.input.CharacterEvent event) { typed = (char) event.codepoint(); return true; }
        @Override public void setFocused(boolean focused) { this.focused = focused; }
        @Override public boolean isFocused() { return focused; }
        @Override public NarrationPriority narrationPriority() { return NarrationPriority.NONE; }
        @Override public void updateNarration(NarrationElementOutput output) { }
    }
}
