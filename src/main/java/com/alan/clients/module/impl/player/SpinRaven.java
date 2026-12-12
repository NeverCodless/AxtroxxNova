package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.NumberValue;

/**
 * Spin，移植自 Raven：
 * 开启后按指定速度把视角旋转固定角度，转完自动关闭。
 * 纯娱乐模块，转的时候移动方向会跟着视角走。
 */
@ModuleInfo(aliases = {"Spin - Raven"}, description = "视角旋转指定角度（移植自 Raven）", category = Category.PLAYER)
public final class SpinRaven extends Module {

    private final NumberValue rotation = new NumberValue("Rotation", this, 360.0, 30.0, 360.0, 5.0);
    private final NumberValue speed = new NumberValue("Speed", this, 25.0, 1.0, 60.0, 1.0);

    private float targetYaw;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.currentScreen != null) {
            return;
        }
        float current = aEg.thePlayer.pl;
        float remaining = this.targetYaw - current;
        float step = this.speed.wo().floatValue();
        if (Math.abs(remaining) <= step) {
            aEg.thePlayer.pl = this.targetYaw;
            this.setEnabled(false);
            return;
        }
        aEg.thePlayer.pl = current + Math.copySign(step, remaining);
    };

    @Override
    public void onEnable() {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        this.targetYaw = aEg.thePlayer.pl + this.rotation.wo().floatValue();
    }
}
