package com.alan.clients.module.impl.player;

import com.alan.clients.component.impl.render.NotificationComponent;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.NumberValue;

/**
 * HealthWarn：血量首次低于阈值时提醒一次，回血后重置。
 */
@ModuleInfo(aliases = {"HealthWarn"}, description = "低血量提醒（FDPClient 参考）", category = Category.PLAYER)
public final class HealthWarn extends Module {
    private final NumberValue health = new NumberValue("Health", this, 7.0, 1.0, 20.0, 1.0);
    private final NumberValue duration = new NumberValue("Duration", this, 3000.0, 1000.0, 10000.0, 500.0);
    private boolean canWarn = true;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (aEg.thePlayer.getHealth() <= this.health.wo().doubleValue()) {
            if (this.canWarn) {
                NotificationComponent.a("HP Warning", "YOU ARE AT LOW HP!", this.duration.wo().intValue());
                this.canWarn = false;
            }
        } else {
            this.canWarn = true;
        }
    };

    @Override
    public void onEnable() {
        this.canWarn = true;
    }

    @Override
    public void onDisable() {
        this.canWarn = true;
    }
}