package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * Chest ESP Box：箱子/末影箱方框透视。合并自 8 个客户端移植版，颜色可调。
 * 发光版（Rise 原生 ChestESP）保留为独立模块。
 */
@ModuleInfo(aliases = {"Chest ESP Box"}, description = "箱子方框透视（8 个移植版本已合并）", category = Category.RENDER)
public final class ChestESPBox extends ChestESPBase {
    public ChestESPBox() {
        super(0x7C9CFF, 64.0, true);
    }
}