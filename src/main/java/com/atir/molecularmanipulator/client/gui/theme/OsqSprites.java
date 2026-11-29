package com.atir.molecularmanipulator.client.gui.theme;

import net.minecraft.resources.ResourceLocation;

/** 界面精灵路径解析与控件留白。OSQ 界面从 osq_light 图集读取贴图。 */
public final class OsqSprites {
    private OsqSprites() {}
    public static final String NS = "molecularmanipulator";

    public static ResourceLocation id(OsqPalette p, String name) {
        return ResourceLocation.fromNamespaceAndPath(NS, p.root() + "/" + p.id + "/" + name);
    }
    public static ResourceLocation common(OsqPalette p, String name) {
        return ResourceLocation.fromNamespaceAndPath(NS, p.root() + "/common/" + name);
    }
    /** 先看是否放在 common/（各家族像素一致的贴图），否则用家族目录。 */
    public static ResourceLocation resolve(OsqPalette p, String name) {
        return (p.dark ? COMMON_DARK : COMMON_LIGHT).contains(name) ? common(p, name) : id(p, name);
    }
    static final java.util.Set<String> COMMON_LIGHT = java.util.Set.of("bar_fill_ok", "bar_track_dark", "button_confirm",
            "button_normal", "dot_err", "dot_ok", "dot_warn", "edge_key", "glass_card", "glass_feature",
            "glass_feature_card", "glass_popup", "glass_reflection", "glass_window", "key13_disabled", "key13_normal",
            "row_normal", "tab_normal");
    static final java.util.Set<String> COMMON_DARK = java.util.Set.of("bar_fill_ok", "bar_track_dark", "button_confirm",
            "dot_err", "dot_ok", "dot_warn", "icons/back_white_8", "icons/play_white_8");

    /** 外扩留白 [左, 上, 右, 下]（GUI px）；path = 精灵路径，如 "osq_dark/sing/card" */
    public static int[] pad(String path) {
        String name = path.substring(path.lastIndexOf('/') + 1);
        if (name.startsWith("button_") || name.startsWith("tab_") || name.startsWith("row_")
                || name.startsWith("key13_") || name.startsWith("edge_key") || name.startsWith("field_")) return new int[4];
        return switch (path) {
            case "osq_light/common/glass_card", "osq_light/common/glass_feature_card" -> new int[]{3, 3, 3, 3};
            case "osq_light/common/glass_feature", "osq_light/common/glass_popup" -> new int[]{8, 6, 8, 10};
            case "osq_dark/fab/window", "osq_dark/omni/window", "osq_dark/seq/window", "osq_dark/sing/window" -> new int[]{0, 0, 3, 12};
            case "osq_light/seq/slot_selected", "osq_dark/seq/slot_selected" -> new int[]{1, 1, 1, 1};
            case "osq_light/common/button_normal", "osq_light/common/edge_key", "osq_light/fab/button_hover", "osq_light/fab/edge_key_active", "osq_light/fab/tooltip", "osq_light/omni/button_hover", "osq_light/omni/edge_key_active", "osq_light/omni/tooltip", "osq_light/seq/button_hover", "osq_light/seq/edge_key_active", "osq_light/seq/tooltip", "osq_light/sing/button_hover", "osq_light/sing/edge_key_active", "osq_dark/fab/button_hover", "osq_dark/fab/button_normal", "osq_dark/fab/card", "osq_dark/fab/card_dark", "osq_dark/fab/edge_key", "osq_dark/fab/edge_key_active", "osq_dark/fab/popup", "osq_dark/fab/tooltip", "osq_dark/omni/button_hover", "osq_dark/omni/button_normal", "osq_dark/omni/card", "osq_dark/omni/card_dark", "osq_dark/omni/edge_key", "osq_dark/omni/edge_key_active", "osq_dark/omni/popup", "osq_dark/omni/tooltip", "osq_dark/seq/button_hover", "osq_dark/seq/button_normal", "osq_dark/seq/card", "osq_dark/seq/card_dark", "osq_dark/seq/edge_key", "osq_dark/seq/edge_key_active", "osq_dark/seq/popup", "osq_dark/seq/tooltip", "osq_dark/sing/button_hover", "osq_dark/sing/button_normal", "osq_dark/sing/card", "osq_dark/sing/card_dark", "osq_dark/sing/edge_key", "osq_dark/sing/edge_key_active", "osq_dark/sing/popup", "osq_dark/sing/tooltip" -> new int[]{5, 3, 5, 7};
            default -> new int[]{0, 0, 0, 0};
        };
    }
}
