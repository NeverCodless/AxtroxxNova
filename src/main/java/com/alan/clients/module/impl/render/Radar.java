package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * Radar：附近实体相对位置小地图，Circle/Square 两种底盘。
 * 合并自 7 个客户端移植版（Raven 版是独立实现，保留为 Radar - Raven）。
 */
@ModuleInfo(aliases = {"Radar"}, description = "实体小地图（7 个移植版本已合并）", category = Category.RENDER)
public final class Radar extends RadarBase {
    public Radar() {
        super(0x7C9CFF);
    }
}