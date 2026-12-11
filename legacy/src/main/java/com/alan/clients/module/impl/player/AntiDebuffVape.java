package com.alan.clients.module.impl.player;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * AntiDebuff - Vape v4 移植。
 * 来源：Vape v4 的 免疫负面 模块，参数保留原客户端默认手感。
 */
@ModuleInfo(aliases = {"AntiDebuff - Vape"}, description = "Vape 风格 AntiDebuff（免疫负面）", category = Category.PLAYER)
public final class AntiDebuffVape extends AntiDebuffBase {
    public AntiDebuffVape() {
        super("Combat", false);
    }
}
