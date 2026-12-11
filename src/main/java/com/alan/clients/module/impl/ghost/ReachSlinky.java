package com.alan.clients.module.impl.ghost;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.MouseOverEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;

/**
 * 移植自 Slinky（src/logic/combat/reach.cpp）。
 * 设置：distance / activate_time / require_sprint，达到激活时间后才放大判定距离。
 */
@ModuleInfo(aliases = {"Reach - Slinky"}, description = "Slinky 风格 Reach（延迟激活 + 冲刺条件）", category = Category.GHOST)
public final class ReachSlinky extends Module {

    private final NumberValue distance = new NumberValue("distance", this, 3.5, 3.0, 6.0, 0.01);
    private final NumberValue activateTime = new NumberValue("activate_time", this, 100.0, 0.0, 2000.0, 50.0);
    private final BooleanValue requireSprint = new BooleanValue("require_sprint", this, false);

    private long enabledAt;

    @Override
    public void onEnable() {
        this.enabledAt = System.currentTimeMillis();
    }

    @EventLink
    public final Listener<MouseOverEvent> onMouseOver = event -> {
        if (System.currentTimeMillis() - this.enabledAt < this.activateTime.wo().longValue()) {
            return;
        }
        if (this.requireSprint.wo() && !aEg.thePlayer.isSprinting()) {
            return;
        }
        event.setRange(this.distance.wo().doubleValue());
    };
}
