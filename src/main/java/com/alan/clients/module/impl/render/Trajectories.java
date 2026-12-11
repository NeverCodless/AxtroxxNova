package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * Trajectories：投掷物弹道预测。合并自 8 个客户端移植版，颜色可调。
 */
@ModuleInfo(aliases = {"Trajectories"}, description = "投掷物弹道预测（8 个移植版本已合并）", category = Category.RENDER)
public final class Trajectories extends TrajectoriesBase {
    public Trajectories() {
        super(0x7C9CFF, true);
    }
}