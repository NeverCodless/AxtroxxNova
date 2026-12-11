package com.alan.clients.module.impl.combat;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * BedBreaker：合并自 8 个客户端移植版，参数收敛为默认值（取自 Zen）。
 * 原各客户端预设差异均已作为模块内的可调 Value 暴露。
 */
@ModuleInfo(aliases = {"BedBreaker"}, description = "BedBreaker（8 个移植版本已合并）", category = Category.COMBAT)
public final class BedBreaker extends BedBreakerBase {
    public BedBreaker() {
        super(5.0, 30.0);
    }
}
