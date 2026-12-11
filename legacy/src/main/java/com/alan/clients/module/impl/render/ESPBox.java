package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * ESP Box：实体方框透视。
 * 合并自 8 个客户端移植版；颜色可调。旧 Tracers 的距离渐变外观并入 Gradient 选项。
 */
@ModuleInfo(aliases = {"ESP Box"}, description = "实体方框透视（8 个移植版本已合并）", category = Category.RENDER)
public final class ESPBox extends ESPBoxBase {
    public ESPBox() {
        super(0x7C9CFF);
    }
}