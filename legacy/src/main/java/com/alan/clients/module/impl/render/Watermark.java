package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * Watermark：顶部水印。
 * 合并自 8 个客户端移植版；客户端标签改为 Label 选项，颜色可调。
 */
@ModuleInfo(aliases = {"Watermark"}, description = "水印（8 个移植版本已合并）", category = Category.RENDER)
public final class Watermark extends WatermarkBase {
    public Watermark() {
        super(0x7C9CFF);
    }
}