package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * Tracers：从视线到实体的连线。
 * 合并自 8 个客户端移植版与旧 Tracers 模块；旧版的「主题双色按距离渐变」保留为 Gradient 选项。
 */
@ModuleInfo(aliases = "module.render.tracers.name", description = "module.render.tracers.description", category = Category.RENDER)
public final class Tracers extends TracersBase {
    public Tracers() {
        super(0x7C9CFF);
    }
}