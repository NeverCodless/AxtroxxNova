package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * Chams：穿墙高亮实体。
 * 合并自 8 个客户端移植版（Zen/Vape/Expo/Raven/Myau/Onyx/LiquidBounce/Loftily），
 * 原来只有颜色/扩张默认值不同，现在统一为 Color/Expand/Through Walls 选项。
 */
@ModuleInfo(aliases = {"Chams"}, description = "穿墙高亮实体（8 个移植版本已合并）", category = Category.RENDER)
public final class Chams extends ChamsBase {
    public Chams() {
        super(0x7C9CFF, 0.08, true);
    }
}