package com.alan.clients.ui.vision;

import java.awt.Color;

/**
 * Nova Vision 视觉系统的独立配色。
 * 与旧 ClickGUI 框架无关：深空玻璃底 + 青紫渐变主色 + 三层文本层级。
 */
public final class VisionTheme {

    private VisionTheme() {
    }

    public static final Color BACKDROP = new Color(4, 6, 10, 205);
    public static final Color WINDOW = new Color(13, 16, 23, 248);
    public static final Color WINDOW_TOP = new Color(18, 22, 32, 250);
    public static final Color SURFACE = new Color(20, 25, 38, 245);
    public static final Color SURFACE_HOVER = new Color(28, 34, 50, 250);
    public static final Color SURFACE_ENABLED = new Color(26, 36, 52, 250);
    public static final Color RAIL = new Color(9, 12, 18, 235);
    public static final Color BORDER = new Color(94, 234, 212, 38);
    public static final Color TEXT = new Color(232, 236, 248);
    public static final Color SUBTEXT = new Color(136, 146, 168);
    public static final Color MUTED = new Color(88, 96, 116);
    public static final Color ACCENT = new Color(94, 234, 212);
    public static final Color ACCENT_ALT = new Color(167, 139, 250);
    public static final Color ACCENT_GLOW = new Color(94, 234, 212, 26);
    public static final Color TRACK = new Color(40, 47, 64, 220);
    public static final Color SUCCESS = new Color(94, 234, 212);
    public static final Color DANGER = new Color(248, 113, 113);
}
