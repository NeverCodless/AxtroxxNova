package com.alan.clients.module.impl.combat;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * AutoProjectiles：合并自 8 个客户端移植版，参数收敛为默认值（取自 Zen）。
 * 原各客户端预设差异均已作为模块内的可调 Value 暴露。
 */
@ModuleInfo(aliases = {"AutoProjectiles"}, description = "AutoProjectiles（8 个移植版本已合并）", category = Category.COMBAT)
public final class AutoProjectiles extends AutoProjectilesBase {
    public AutoProjectiles() {
        super(8.0, 1, true, true, true);
    }
}
