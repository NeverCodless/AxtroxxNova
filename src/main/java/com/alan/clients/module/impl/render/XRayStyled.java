package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * XRay Ores：矿物透视与追踪（按矿物开关）。
 * 合并自 8 个客户端移植版；矿石开关/范围/追踪均为选项（OreESP 的方块 ID XRay 是另一功能，保留原名）。
 */
@ModuleInfo(aliases = {"XRay Ores"}, description = "矿物透视（8 个移植版本已合并）", category = Category.RENDER)
public final class XRayStyled extends XRayBase {
    public XRayStyled() {
        super(24.0, 13, true);
    }
}