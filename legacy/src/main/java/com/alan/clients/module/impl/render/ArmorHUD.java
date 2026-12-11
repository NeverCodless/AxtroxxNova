package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * Armor HUD：护甲耐久面板，Vertical/Horizontal 两种布局。
 * 合并自 8 个客户端移植版，样式与颜色改为选项。
 */
@ModuleInfo(aliases = {"Armor HUD"}, description = "护甲耐久面板（8 个移植版本已合并）", category = Category.RENDER)
public final class ArmorHUD extends ArmorHUDBase {
    public ArmorHUD() {
        super(0x7C9CFF);
    }
}