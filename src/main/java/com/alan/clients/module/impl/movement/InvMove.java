package com.alan.clients.module.impl.movement;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * InvMove：合并自 8 个客户端移植版，参数收敛为默认值（取自 Zen）。
 * 原各客户端预设差异均已作为模块内的可调 Value 暴露。
 */
@ModuleInfo(aliases = {"InvMove"}, description = "InvMove（8 个移植版本已合并）", category = Category.MOVEMENT)
public final class InvMove extends InvMoveBase {
    public InvMove() {
        super("Normal", true, false, true);
    }
}
