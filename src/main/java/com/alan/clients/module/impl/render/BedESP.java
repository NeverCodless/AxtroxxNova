package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * Bed ESP：床方块透视与危险提示。合并自 8 个客户端移植版，颜色可调。
 */
@ModuleInfo(aliases = {"Bed ESP"}, description = "床透视（8 个移植版本已合并）", category = Category.RENDER)
public final class BedESP extends BedESPBase {
    public BedESP() {
        super(0x7C9CFF, 32.0);
    }
}