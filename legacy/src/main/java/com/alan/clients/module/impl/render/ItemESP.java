package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * Item ESP：掉落物透视。合并自 8 个客户端移植版，颜色可调。
 */
@ModuleInfo(aliases = {"Item ESP"}, description = "掉落物透视（8 个移植版本已合并）", category = Category.RENDER)
public final class ItemESP extends ItemESPBase {
    public ItemESP() {
        super(0x7C9CFF, 32.0, true);
    }
}