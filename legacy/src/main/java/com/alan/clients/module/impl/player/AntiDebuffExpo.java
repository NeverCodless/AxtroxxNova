package com.alan.clients.module.impl.player;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * AntiDebuff - Expo 移植。
 * 来源：Expo 的 免疫负面 模块，参数保留原客户端默认手感。
 */
@ModuleInfo(aliases = {"AntiDebuff - Expo"}, description = "Expo 风格 AntiDebuff（免疫负面）", category = Category.PLAYER)
public final class AntiDebuffExpo extends AntiDebuffBase {
    public AntiDebuffExpo() {
        super("All", true);
    }
}
