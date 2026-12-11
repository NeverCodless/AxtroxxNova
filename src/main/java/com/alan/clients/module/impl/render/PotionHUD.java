package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * Potion HUD：药水状态面板，List/Compact 两种布局。
 * 合并自 8 个客户端移植版，样式与颜色改为选项。
 */
@ModuleInfo(aliases = {"Potion HUD"}, description = "药水状态面板（8 个移植版本已合并）", category = Category.RENDER)
public final class PotionHUD extends PotionHUDBase {
    public PotionHUD() {
        super(0x7C9CFF);
    }
}