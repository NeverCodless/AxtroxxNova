package com.alan.clients.module.impl.other;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.util.chat.ChatUtil;

/**
 * Panic，移植自 Hydrogen：
 * 一键关闭所有模块并关掉当前界面，用于误触或需要立刻“装干净”的场合。
 * Hydrogen 原版关闭后要重启客户端；这里保留模块自身开启状态，方便再手动改配置。
 */
@ModuleInfo(aliases = {"Panic - Hydrogen"}, description = "一键关闭所有模块（移植自 Hydrogen）", category = Category.PLAYER)
public final class PanicHydrogen extends Module {

    @Override
    public void onEnable() {
        if (aEg == null) {
            return;
        }
        int disabled = 0;
        for (Module module : Client.a.g().getAll()) {
            if (module != this && module.isEnabled()) {
                module.setEnabled(false);
                disabled++;
            }
        }
        aEg.displayGuiScreen(null);
        ChatUtil.b("Panic: disabled %d modules", disabled);
    }
}
