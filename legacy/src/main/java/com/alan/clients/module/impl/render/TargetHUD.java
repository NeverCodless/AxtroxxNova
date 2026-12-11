package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * Target HUD：目标信息面板，Minimal/Bar/Rounded 三种样式。
 * 合并自 8 个客户端移植版，样式与颜色改为选项。
 */
@ModuleInfo(aliases = {"Target HUD"}, description = "目标信息面板（8 个移植版本已合并）", category = Category.RENDER)
public final class TargetHUD extends TargetHUDBased {
    public TargetHUD() {
        super(0x7C9CFF);
    }
}