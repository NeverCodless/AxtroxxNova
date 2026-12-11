package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * AntiShuffle，移植自 RavenB4：
 * 供聊天渲染路径查询，关闭后不再对 §k 混淆文本做反混淆处理。
 */
@ModuleInfo(aliases = {"AntiShuffle - RavenB4"}, description = "关闭聊天混淆文本处理（移植自 RavenB4）", category = Category.RENDER)
public final class AntiShuffleRavenB4 extends Module {
    public static AntiShuffleRavenB4 instance;
    public static final String OBFUSCATED = "\u00a7k";

    public AntiShuffleRavenB4() {
        instance = this;
    }
}
