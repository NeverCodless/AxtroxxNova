package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * ArmorStatus，移植自 Augustus：
 * 复用现有 ArmorHUD 基座，按护甲件显示剩余耐久。
 */
@ModuleInfo(aliases = {"ArmorStatus - Augustus"}, description = "护甲状态显示（移植自 Augustus）", category = Category.RENDER)
public final class ArmorStatusAugustus extends ArmorHUDBase {
    public ArmorStatusAugustus() {
        super(0x7DFFCB);
    }
}
