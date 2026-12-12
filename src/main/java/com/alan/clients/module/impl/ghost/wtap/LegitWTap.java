package com.alan.clients.module.impl.ghost.wtap;

import com.alan.clients.module.impl.ghost.WTap;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.value.Mode;

public class LegitWTap extends Mode<WTap> {
    private boolean unsprint;
    private boolean wTap;
    @EventLink
    public final Listener<AttackEvent> onAttack = var1x -> {
        // 监听器链上游可能把 living 换成 null（其它模块取消/改写攻击），这里不能直接解引用
        if (var1x.getLiving() == null) {
            return;
        }
        this.wTap = Math.random() * 100.0 < this.getParent().chance.wo().doubleValue() && var1x.getLiving().hurtTime >= 6;
        if (this.wTap && !this.unsprint) {
            if (aEg.thePlayer.isSprinting() || aEg.gameSettings.cgG.isKeyDown()) {
                aEg.gameSettings.cgG.setPressed(true);
                this.unsprint = true;
            }
        }
    };
    @EventLink
    public final Listener<PreMotionEvent> onPreMotionEvent = var1x -> {
        if (this.wTap) {
            if (this.unsprint && Math.random() * 100.0 < this.getParent().chance.wo().doubleValue()) {
                aEg.gameSettings.cgG.setPressed(false);
                this.unsprint = false;
            }
        }
    };

    @Override
    public void onDisable() {
        // 关闭时如果还压在"松开疾跑"的状态上，必须按物理输入还回去，
        // 否则 cgG 会一直停留在模拟的 released，玩家手动按疾跑也失效
        if (this.unsprint && aEg.gameSettings != null && aEg.gameSettings.cgG != null) {
            aEg.gameSettings.cgG.setPressed(net.minecraft.client.settings.GameSettings.isKeyDown(aEg.gameSettings.cgG));
        }
        this.unsprint = false;
        this.wTap = false;
    }

    public LegitWTap(String var1, WTap wTap) {
        super(var1, wTap);
    }
}
