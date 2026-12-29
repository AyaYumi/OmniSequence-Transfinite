package com.atir.molecularmanipulator.client;

import appeng.client.gui.WidgetContainer;
import appeng.client.gui.style.ScreenStyle;
import appeng.menu.AEBaseMenu;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.network.chat.Component;
import sun.misc.Unsafe;

/** Exercises screen coordinate and event code without creating a Minecraft window or a live menu. */
public final class ResponsiveScreenTestFixture {
    public static ProbeScreen create(int width, int height, int imageWidth, int imageHeight) throws Exception {
        Class.forName(UiRenderRecorder.class.getName());
        var screen = allocate(ProbeScreen.class);
        set(screen, "children", new ArrayList<>());
        set(screen, "renderables", new ArrayList<>());
        set(screen, "narratables", new ArrayList<>());
        set(screen, "screenWidgets", new ArrayList<>());
        set(screen, "screenContent", new ResponsiveScreenWidgets());
        set(screen, "drag_click", new HashSet<>());
        set(screen, "widgets", new WidgetContainer(new ScreenStyle()));
        screen.viewport(width, height, imageWidth, imageHeight);
        return screen;
    }

    static void initEngineControls(StarComputationEngineScreen screen) throws Exception {
        // These screens run without NeoForge loading the client config.
        var setting = com.atir.molecularmanipulator.config.ModConfig.DYNAMIC_EFFECT_LEVEL;
        var cached = net.neoforged.neoforge.common.ModConfigSpec.ConfigValue.class.getDeclaredField("cachedValue");
        cached.setAccessible(true);
        var saved = cached.get(setting);
        try {
            cached.set(setting, 2);
            var init = StarComputationEngineScreen.class.getDeclaredMethod("initControls");
            init.setAccessible(true);
            init.invoke(screen);
        } finally {
            cached.set(setting, saved);
        }
    }

    static <T> T allocate(Class<T> type) throws Exception {
        Field field = Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        var instance = type.cast(((Unsafe) field.get(null)).allocateInstance(type));
        if (instance instanceof net.minecraft.client.gui.screens.Screen screen) {
            set(screen, "minecraft", net.minecraft.client.Minecraft.getInstance());
        }
        return instance;
    }

    public static void set(Object target, String name, Object value) throws Exception {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            try {
                var field = type.getDeclaredField(name);
                field.setAccessible(true);
                field.set(target, value);
                return;
            } catch (NoSuchFieldException ignored) { }
        }
        throw new NoSuchFieldException(name);
    }

    public static final class ProbeScreen extends ResponsiveContainerScreen<AEBaseMenu> {
        private ProbeScreen() { super(null, null, Component.empty(), null); }

        public void viewport(int width, int height, int imageWidth, int imageHeight) {
            this.width = width;
            this.height = height;
            this.imageWidth = imageWidth;
            this.imageHeight = imageHeight;
            leftPos = (width - imageWidth) / 2;
            topPos = (height - imageHeight) / 2;
        }

        <W extends GuiEventListener & Renderable & NarratableEntry> void own(W widget) { addScreenWidget(widget); }
        <W extends GuiEventListener & Renderable & NarratableEntry> void inject(W widget) { addRenderableWidget(widget); }
    }
}
