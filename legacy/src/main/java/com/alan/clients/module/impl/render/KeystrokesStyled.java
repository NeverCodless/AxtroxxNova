package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * Keystrokes（Styled）：WASD + 左右键按键显示，Keycap/Outline/Flat 三种样式。
 * 合并自 8 个客户端移植版，样式与颜色改为选项。
 */
@ModuleInfo(aliases = {"Keystrokes - Styled"}, description = "按键显示·样式版（8 个移植版本已合并）", category = Category.RENDER)
public final class KeystrokesStyled extends KeystrokesBase {
    public KeystrokesStyled() {
        super(0x7C9CFF);
    }
}