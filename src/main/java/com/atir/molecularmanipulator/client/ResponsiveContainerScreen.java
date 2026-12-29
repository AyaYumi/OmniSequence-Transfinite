package com.atir.molecularmanipulator.client;

import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.StackWithBounds;
import appeng.util.Icon;
import appeng.client.gui.widgets.TabButton;
import appeng.menu.AEBaseMenu;
import com.atir.molecularmanipulator.menu.BuildingMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Keeps oversized controller screens usable at high GUI scales without moving
 * their slots away from the matching server-side menu coordinates.
 */
public abstract class ResponsiveContainerScreen<T extends AEBaseMenu>
        extends RestorableContainerScreen<T> {
    private static final int SCREEN_MARGIN = 4;
    private static final int TERMINAL_BUTTON_SPACE = 24;
    private static final int BLOCKED_MOUSE = -10000;
    private boolean renderingScaledContent;
    private boolean dispatchingLogicalInput;
    private int rawMouseX;
    private int rawMouseY;
    private TabButton terminalButton;
    private net.minecraft.client.gui.components.Button wirelessButton;
    private SequenceWirelessPanel wirelessPanel;

    protected ResponsiveContainerScreen(T menu, Inventory playerInventory, Component title,
            ScreenStyle style) {
        super(menu, playerInventory, title, style);
    }

    @Override
    protected boolean shouldAddToolbar() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        addTerminalButton();
        addWirelessButton();
        positionWirelessPanel();
        if (wirelessPanel != null) {
            addWidget(wirelessPanel);
            setFocused(wirelessPanel);
        }
    }

    private void addWirelessButton() {
        wirelessButton = null;
        if (!(menu instanceof BuildingMenu building)) return;
        wirelessButton = SequenceWirelessPanel.sideButton(leftPos + imageWidth + SequenceWirelessPanel.EDGE_GAP,
                topPos + 72, this::wirelessPanelOpen, () -> openWirelessPanel(building));
        wirelessButton.visible = hasWirelessHost(building);
        addScreenWidget(wirelessButton);
    }

    private boolean hasWirelessHost(BuildingMenu building) {
        return building.wirelessAvailable
                || com.atir.molecularmanipulator.integration.ae2.SequenceWirelessAccess.host(menu.getBlockEntity()) != null;
    }

    private void openWirelessPanel(BuildingMenu building) {
        wirelessPanel = new SequenceWirelessPanel(building, font, this::closeWirelessPanel);
        positionWirelessPanel();
        addWidget(wirelessPanel);
        setFocused(wirelessPanel);
        setDragging(false);
        hoveredSlot = null;
        building.requestWirelessOpen(true);
    }

    private void closeWirelessPanel() {
        if (wirelessPanel != null) removeWidget(wirelessPanel);
        wirelessPanel = null;
        setFocused(null);
        setDragging(false);
        if (menu instanceof BuildingMenu building) building.requestWirelessOpen(false);
    }

    private void positionWirelessPanel() {
        if (wirelessPanel != null) wirelessPanel.position(leftPos + (imageWidth - SequenceWirelessPanel.WIDTH) / 2,
                topPos + (imageHeight - SequenceWirelessPanel.HEIGHT) / 2);
    }

    protected final boolean wirelessPanelOpen() { return wirelessPanel != null; }

    private void renderWirelessPanel(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (wirelessPanel == null) return;
        graphics.pose().pushMatrix();
        try {
            graphics.nextStratum();
            graphics.fill(0, 0, width, height, 0x66211E2E);
            float scale = responsiveScale();
            if (scale < 1) applyResponsiveTransform(graphics, scale);
            wirelessPanel.extractRenderState(graphics, (int) logicalMouseX(mouseX), (int) logicalMouseY(mouseY), partialTick);
        } finally {
            graphics.pose().popMatrix();
        }
    }

    private void addTerminalButton() {
        terminalButton = null;
        if (menu instanceof BuildingMenu building) {
            // Native AE navigation, docked to the panel's upper-left edge without covering its title.
            terminalButton = new TabButton(Icon.BACK,
                    Component.translatable("gui.molecularmanipulator.building_terminal.return"),
                    button -> building.requestTerminal());
            terminalButton.setPosition(leftPos - TERMINAL_BUTTON_SPACE, topPos);
            terminalButton.visible = building.terminalAccess;
            addScreenWidget(terminalButton);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        restoreScreenWidgets();
        if (terminalButton != null && menu instanceof BuildingMenu building) {
            terminalButton.visible = building.terminalAccess;
        }
        if (wirelessButton != null && menu instanceof BuildingMenu building) wirelessButton.visible = hasWirelessHost(building);
        // Hover is recomputed by widget rendering, not just mouseMoved. The modal
        // alone receives the real pointer.
        rawMouseX = wirelessPanel == null ? mouseX : BLOCKED_MOUSE;
        rawMouseY = wirelessPanel == null ? mouseY : BLOCKED_MOUSE;
        if (wirelessPanel != null) {
            // The opening button's click dispatcher may restore its focus after onPress.
            if (getFocused() != wirelessPanel) setFocused(wirelessPanel);
            setDragging(false);
            hoveredSlot = null;
        }
        float scale = responsiveScale();
        if (scale >= 1.0F) {
            super.extractRenderState(graphics, rawMouseX, rawMouseY, partialTick);
            renderWirelessPanel(graphics, mouseX, mouseY, partialTick);
            return;
        }

        int logicalMouseX = (int) Math.floor(toLogicalX(rawMouseX, scale));
        int logicalMouseY = (int) Math.floor(toLogicalY(rawMouseY, scale));
        screenContent.render(graphics, renderables, rawMouseX, rawMouseY, partialTick, () -> {
            renderingScaledContent = true;
            graphics.pose().pushMatrix();
            try {
                applyResponsiveTransform(graphics, scale);
                super.extractRenderState(graphics, logicalMouseX, logicalMouseY, partialTick);
            } finally {
                graphics.pose().popMatrix();
                renderingScaledContent = false;
            }
        });
        renderWirelessPanel(graphics, mouseX, mouseY, partialTick);
    }

    /** Native AE2 slot silhouettes, without the opaque tile behind them. */
    @Override
    public void extractSlot(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY) {
        if (!(slot instanceof appeng.menu.slot.AppEngSlot nativeSlot) || !slot.getItem().isEmpty()
                || !slot.isActive() || !nativeSlot.isSlotEnabled()) {
            super.extractSlot(graphics, slot, mouseX, mouseY);
            return;
        }
        var icon=nativeSlot.getIcon();
        if (!com.atir.molecularmanipulator.client.gui.theme.OsqSlotGhosts.supports(icon)) {
            super.extractSlot(graphics, slot, mouseX, mouseY); return;
        }
        nativeSlot.setIcon(null);
        try { super.extractSlot(graphics, slot, mouseX, mouseY); }
        finally { nativeSlot.setIcon(icon); }
        com.atir.molecularmanipulator.client.gui.theme.OsqSlotGhosts.draw(graphics,icon,slot.x,slot.y);
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        if (wirelessPanel != null) {
            wirelessPanel.mouseMoved(logicalMouseX(mouseX), logicalMouseY(mouseY));
            return;
        }
        if (responsiveScale() < 1.0F) {
            for (var child : externalChildren()) child.mouseMoved(mouseX, mouseY);
        }
        withLogicalInput(() -> {
            super.mouseMoved(logicalMouseX(mouseX), logicalMouseY(mouseY));
            return true;
        });
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x(), mouseY = event.y();
        int button = event.button();
        if (wirelessPanel != null) return wirelessPanel.mouseClicked(new MouseButtonEvent(logicalMouseX(mouseX), logicalMouseY(mouseY), event.buttonInfo()), doubleClick);
        restoreScreenWidgets();
        if (responsiveScale() < 1.0F) {
            for (var child : externalChildren()) {
                if (child.mouseClicked(event, doubleClick)) {
                    setFocused(child);
                    if (button == 0) setDragging(true);
                    return true;
                }
            }
        }
        return withLogicalInput(() -> super.mouseClicked(new MouseButtonEvent(logicalMouseX(mouseX), logicalMouseY(mouseY), event.buttonInfo()), doubleClick));
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        double mouseX = event.x(), mouseY = event.y();
        if (wirelessPanel != null) {
            wirelessPanel.mouseReleased(new MouseButtonEvent(logicalMouseX(mouseX), logicalMouseY(mouseY), event.buttonInfo()));
            setDragging(false);
            return true;
        }
        if (hasExternalFocus()) {
            setDragging(false);
            return getFocused().mouseReleased(event);
        }
        return withLogicalInput(() -> super.mouseReleased(new MouseButtonEvent(logicalMouseX(mouseX), logicalMouseY(mouseY), event.buttonInfo())));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event,
            double dragX, double dragY) {
        double mouseX = event.x(), mouseY = event.y();
        int button = event.button();
        if (wirelessPanel != null) return true;
        float scale = responsiveScale();
        if (hasExternalFocus()) {
            return isDragging() && button == 0 && getFocused().mouseDragged(event, dragX, dragY);
        }
        return withLogicalInput(() -> super.mouseDragged(new MouseButtonEvent(logicalMouseX(mouseX), logicalMouseY(mouseY), event.buttonInfo()),
                dragX / scale,
                dragY / scale));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (wirelessPanel != null) return wirelessPanel.mouseScrolled(logicalMouseX(mouseX), logicalMouseY(mouseY), scrollX, scrollY);
        if (responsiveScale() < 1.0F) {
            for (var child : externalChildren()) {
                if (child.isMouseOver(mouseX, mouseY) && child.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;
            }
        }
        return withLogicalInput(() -> super.mouseScrolled(
                logicalMouseX(mouseX),
                logicalMouseY(mouseY),
                scrollX,
                scrollY));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return wirelessPanel != null ? wirelessPanel.keyPressed(event) : super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        return wirelessPanel != null || super.keyReleased(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return wirelessPanel != null || super.charTyped(event);
    }

    @Override
    public List<? extends GuiEventListener> children() {
        var children = super.children();
        return dispatchingLogicalInput ? children.stream().filter(screenContent::owns).toList() : children;
    }

    private List<? extends GuiEventListener> externalChildren() {
        return super.children().stream().filter(child -> !screenContent.owns(child)).toList();
    }

    private boolean hasExternalFocus() {
        return responsiveScale() < 1.0F && getFocused() != null && !screenContent.owns(getFocused());
    }

    private boolean withLogicalInput(BooleanSupplier action) {
        dispatchingLogicalInput = responsiveScale() < 1.0F;
        try {
            return action.getAsBoolean();
        } finally {
            dispatchingLogicalInput = false;
        }
    }

    public final Rect2i responsiveBounds() {
        return responsiveArea(new Rect2i(leftPos, topPos, imageWidth, imageHeight));
    }

    /** Container render events run inside the fitted panel, but JEI draws in screen space. */
    public final void renderExternalOverlay(GuiGraphicsExtractor graphics, int mouseX, int mouseY, Renderable overlay) {
        if (wirelessPanel != null) return;
        if (!renderingScaledContent) {
            overlay.extractRenderState(graphics, mouseX, mouseY, 0);
            return;
        }
        graphics.pose().pushMatrix();
        renderingScaledContent = false;
        try {
            graphics.pose().identity();
            overlay.extractRenderState(graphics, rawMouseX, rawMouseY, 0);
        } finally {
            graphics.pose().popMatrix();
            renderingScaledContent = true;
        }
    }

    public final Rect2i responsiveSlotBounds(Slot slot) {
        return responsiveArea(new Rect2i(leftPos + slot.x, topPos + slot.y, 16, 16));
    }

    /** Finds a menu slot from raw screen coordinates, accounting for the fitted panel scale. */
    public final Slot responsiveSlotAt(double mouseX, double mouseY) {
        if (wirelessPanel != null) return null;
        if (menu == null) return getSlotUnderMouse();
        int x = (int) mouseX;
        int y = (int) mouseY;
        for (var slot : menu.slots) {
            if (!slot.isActive() || slot.getItem().isEmpty()) continue;
            var area = responsiveSlotBounds(slot);
            if (area.contains(x, y)) return slot;
        }
        return null;
    }

    final Rect2i responsiveArea(Rect2i area) {
        int left = responsiveScreenX(area.getX());
        int top = responsiveScreenY(area.getY());
        return new Rect2i(left, top,
                Math.max(1, responsiveScreenX(area.getX() + area.getWidth()) - left),
                Math.max(1, responsiveScreenY(area.getY() + area.getHeight()) - top));
    }

    @Override
    public List<Rect2i> getExclusionZones() {
        var areas = super.getExclusionZones();
        if (terminalButton != null && terminalButton.visible) {
            areas.add(new Rect2i(terminalButton.getX(), terminalButton.getY(),
                    terminalButton.getWidth(), terminalButton.getHeight()));
        }
        if (wirelessButton != null && wirelessButton.visible) {
            areas.add(new Rect2i(wirelessButton.getX(), wirelessButton.getY(), wirelessButton.getWidth(), wirelessButton.getHeight()));
        }
        if (wirelessPanel != null) areas.add(new Rect2i(leftPos + (imageWidth - SequenceWirelessPanel.WIDTH) / 2,
                topPos + (imageHeight - SequenceWirelessPanel.HEIGHT) / 2, SequenceWirelessPanel.WIDTH, SequenceWirelessPanel.HEIGHT));
        return renderingScaledContent || responsiveScale() >= 1.0F
                ? areas : areas.stream().map(this::responsiveArea).toList();
    }

    @Override
    public StackWithBounds getStackUnderMouse(double mouseX, double mouseY) {
        if (wirelessPanel != null) return null;
        var stack = super.getStackUnderMouse(mouseX, mouseY);
        return stack == null || responsiveScale() >= 1.0F
                ? stack : new StackWithBounds(stack.stack(), responsiveArea(stack.bounds()));
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (wirelessPanel == null) super.extractTooltip(graphics, rawMouseX, rawMouseY);
    }

    /** Pose-aware widgets already undo the panel transform when rendering. */
    protected final <W extends GuiEventListener & Renderable & net.minecraft.client.gui.narration.NarratableEntry>
            void addResponsiveModularWidget(W widget) {
        addScreenWidget(widget, (graphics, ignoredMouseX, ignoredMouseY, partialTick) ->
                widget.extractRenderState(graphics, rawMouseX, rawMouseY, partialTick));
    }

    private float responsiveScale() {
        float availableWidth = Math.max(1, width - SCREEN_MARGIN * 2);
        float availableHeight = Math.max(1, height - SCREEN_MARGIN * 2);
        // Keep the panel centered while fitting its attached return button inside the viewport.
        int sideSpace = terminalButton != null && terminalButton.visible ? TERMINAL_BUTTON_SPACE : 0;
        if (wirelessButton != null && wirelessButton.visible) sideSpace = Math.max(sideSpace,
                SequenceWirelessPanel.EDGE_WIDTH + SequenceWirelessPanel.EDGE_GAP);
        int contentWidth = imageWidth + sideSpace * 2;
        int contentHeight = imageHeight;
        if (wirelessPanel != null) {
            contentWidth = Math.max(contentWidth, SequenceWirelessPanel.WIDTH + 6);
            contentHeight = Math.max(contentHeight, SequenceWirelessPanel.HEIGHT + 6);
        }
        return Math.min(1.0F, Math.min(availableWidth / contentWidth, availableHeight / contentHeight));
    }

    private float visualLeft(float scale) {
        return (width - imageWidth * scale) * 0.5F;
    }

    private float visualTop(float scale) {
        return (height - imageHeight * scale) * 0.5F;
    }

    private double toLogicalX(double mouseX, float scale) {
        return leftPos + (mouseX - visualLeft(scale)) / scale;
    }

    private double toLogicalY(double mouseY, float scale) {
        return topPos + (mouseY - visualTop(scale)) / scale;
    }

    protected final double logicalMouseX(double mouseX) {
        float scale = responsiveScale();
        return scale >= 1.0F ? mouseX : toLogicalX(mouseX, scale);
    }

    protected final double logicalMouseY(double mouseY) {
        float scale = responsiveScale();
        return scale >= 1.0F ? mouseY : toLogicalY(mouseY, scale);
    }

    public final int responsiveScreenX(int logicalX) {
        float scale = responsiveScale();
        return scale >= 1.0F
                ? logicalX
                : Math.round(visualLeft(scale) + (logicalX - leftPos) * scale);
    }

    public final int responsiveScreenY(int logicalY) {
        float scale = responsiveScale();
        return scale >= 1.0F
                ? logicalY
                : Math.round(visualTop(scale) + (logicalY - topPos) * scale);
    }

    public final int responsiveScreenLength(int logicalLength) {
        return Math.max(1, Math.round(logicalLength * responsiveScale()));
    }

    private void applyResponsiveTransform(GuiGraphicsExtractor graphics, float scale) {
        graphics.pose().translate(visualLeft(scale), visualTop(scale));
        graphics.pose().scale(scale, scale);
        graphics.pose().translate(-leftPos, -topPos);
    }
}
