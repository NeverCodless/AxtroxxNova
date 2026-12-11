package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;

/**
 * StopMotion，移植自 Raven：
 * 开启时按勾选轴把速度清零，然后自动关闭。
 * 进入世界后的第一 tick 执行，避免菜单里开启时拿不到玩家。
 */
@ModuleInfo(aliases = {"StopMotion - Raven"}, description = "一键清零速度（移植自 Raven）", category = Category.MOVEMENT)
public final class StopMotionRaven extends Module {

    private final BooleanValue stopX = new BooleanValue("Stop X", this, true);
    private final BooleanValue stopY = new BooleanValue("Stop Y", this, true);
    private final BooleanValue stopZ = new BooleanValue("Stop Z", this, true);

    private boolean pending;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (!this.pending || aEg.thePlayer == null) {
            return;
        }
        this.pending = false;
        if (this.stopX.wo()) {
            aEg.thePlayer.motionX = 0.0;
        }
        if (this.stopY.wo()) {
            aEg.thePlayer.motionY = 0.0;
        }
        if (this.stopZ.wo()) {
            aEg.thePlayer.motionZ = 0.0;
        }
        this.setEnabled(false);
    };

    @Override
    public void onEnable() {
        this.pending = true;
    }

    @Override
    public void onDisable() {
        this.pending = false;
    }
}
