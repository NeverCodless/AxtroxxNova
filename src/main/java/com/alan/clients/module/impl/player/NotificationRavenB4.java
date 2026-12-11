package com.alan.clients.module.impl.player;

import com.alan.clients.component.impl.render.NotificationComponent;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.ModuleToggleEvent;
import com.alan.clients.value.impl.NumberValue;

/**
 * Notification，移植自 RavenB4：
 * 模块开关时显示通知；展示复用客户端的 NotificationComponent。
 */
@ModuleInfo(aliases = {"Notification - RavenB4"}, description = "模块开关通知（移植自 RavenB4）", category = Category.PLAYER)
public final class NotificationRavenB4 extends Module {

    private final NumberValue duration = new NumberValue("Duration", this, 2200.0, 500.0, 5000.0, 100.0);

    @EventLink
    public final Listener<ModuleToggleEvent> onModuleToggle = event -> {
        Module module = event.getModule();
        if (module == null || module == this) {
            return;
        }
        boolean enabled = module.isEnabled();
        NotificationComponent.a(enabled ? "Module Enabled" : "Module Disabled",
                module.getName() + (enabled ? " enabled" : " disabled"),
                this.duration.wo().intValue());
    };
}
