package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.player.Scaffold;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;

/**
 * NoJumpDelay，移植自 Augustus：
 * 每个 update 把 jumpTicks 清零以去除跳跃冷却；支持「搭桥时也生效」与触发概率。
 * （Axtroxx 自带 NoJumpDelay 专注 Telly，本变体保留 Augustus 原版语义）
 */
@ModuleInfo(aliases = {"NoJumpDelay - Augustus"}, description = "去除跳跃冷却（移植自 Augustus）", category = Category.MOVEMENT)
public final class NoJumpDelayAugustus extends Module {

    private final BooleanValue whileScaffold = new BooleanValue("While Scaffold", this, true);
    private final NumberValue chance = new NumberValue("Chance (%)", this, 100.0, 0.0, 100.0, 1.0);

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        Scaffold scaffold = this.e(Scaffold.class);
        boolean scaffolding = scaffold != null && scaffold.isEnabled();
        if ((!scaffolding || this.whileScaffold.wo())
                && Math.random() <= this.chance.wo().doubleValue() / 100.0) {
            aEg.thePlayer.jumpTicks = 0;
        }
    };
}