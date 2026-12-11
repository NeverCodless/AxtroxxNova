package com.alan.clients.ui.click.styled.theme;

import com.alan.clients.ui.click.styled.ClickGuiTheme;
import java.awt.Color;

/**
 * 各客户端 ClickGUI 主题。
 * 参数来自对应客户端源码：Vape 400x240/40px 头、LB 100 宽面板/17px 黑头/0.8235 缩放、
 * Zen 118 宽面板/128 间距、Myau 92 宽、Loftily 430x270、Onyx Material 紫 #6750A4。
 */
public final class ClickGuiThemes {

    private ClickGuiThemes() {
    }

    private static Color c(int rgb) {
        return new Color(rgb);
    }

    public static final ClickGuiTheme VAPE = new ClickGuiTheme(
            "VAPE", false, 400, 240, 40, 0, 0, 0, 0,
            c(0xEC812C), c(0x141416), c(0x1B1B1E), c(0x1F1F22), c(0x26262A),
            c(0x2E2D2F), c(0xEDEDED), c(0x8A8A90), false, true, true,
            1.0, -1.0, false);

    public static final ClickGuiTheme LIQUID_BOUNCE = new ClickGuiTheme(
            "LiquidBounce", true, 0, 0, 18, 100, 111, 30, 0,
            c(0x8E45AE), c(0x1A1A1A), c(0x000000), c(0x121212), c(0x202020),
            c(0x1D1D1D), c(0xC8C8C8), c(0x777777), true, false, false,
            0.8235, 253.0, true);

    public static final ClickGuiTheme ZEN = new ClickGuiTheme(
            "Zen", true, 0, 0, 20, 118, 128, 36, 6,
            c(0x2DE8CA), c(0x121216), c(0x17171C), c(0x16161A), c(0x1F1F26),
            c(0x1B2A28), c(0xEDEDED), c(0x8A8A90), false, false, false,
            1.0, -1.0, true);

    public static final ClickGuiTheme RAVEN = new ClickGuiTheme(
            "Raven", true, 0, 0, 18, 105, 116, 34, 4,
            c(0x9B59B6), c(0x101014), c(0x15151A), c(0x141418), c(0x1E1E24),
            c(0x1E1725), c(0xE6E6E6), c(0x8A8A90), false, false, false,
            1.0, -1.0, true);

    public static final ClickGuiTheme MYAU = new ClickGuiTheme(
            "Myau", true, 0, 0, 16, 92, 100, 30, 3,
            c(0xFF9FF3), c(0x0A0A0A), c(0x000000), c(0x0F0F0F), c(0x1A1A1A),
            c(0x1C141A), c(0xFFFFFF), c(0x9A9A9A), false, false, false,
            1.0, -1.0, true);

    public static final ClickGuiTheme ONYX = new ClickGuiTheme(
            "Onyx", false, 380, 250, 34, 0, 0, 0, 12,
            c(0x6750A4), c(0x1B1B1F), c(0x232329), c(0x24242A), c(0x2C2C34),
            c(0x322A3F), c(0xEDEDED), c(0x9A9AA0), false, false, false,
            1.0, -1.0, false);

    public static final ClickGuiTheme EXPO = new ClickGuiTheme(
            "Expo", true, 0, 0, 20, 110, 120, 40, 8,
            c(0x00C8EB), c(0x191919), c(0x202020), c(0x1D1D1D), c(0x262626),
            c(0x10303A), c(0xE8E8E8), c(0x8A8A90), false, false, false,
            1.0, -1.0, true);

    public static final ClickGuiTheme LOFTILY = new ClickGuiTheme(
            "Loftily", false, 430, 270, 20, 0, 0, 0, 3,
            c(0x4891F8), c(0x0A0A0A), c(0x151515), c(0x151515), c(0x202020),
            c(0x1B2638), c(0xEFEFEF), c(0x6D6D6D), false, false, false,
            1.0, -1.0, false);
}
