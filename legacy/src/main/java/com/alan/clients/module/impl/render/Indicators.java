package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * Indicators：实体血条/护甲指示。合并自 8 个客户端移植版，护甲显示为选项。
 */
@ModuleInfo(aliases = {"Indicators"}, description = "血条/护甲指示（8 个移植版本已合并）", category = Category.RENDER)
public final class Indicators extends IndicatorsBase {
    public Indicators() {
        super(true);
    }
}