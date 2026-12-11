package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PushOutOfBlockEvent;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;

/**
 * NoPush 公用底座：取消实体被方块挤出的位移（PushOutOfBlockEvent 由 EntityPlayerSP 派发）。
 * 只拦方块挤压，不碰击退，避免和 Velocity 抢同一个 motion 来源。
 * Always = 永远生效；Ground = 仅落地时；Sneak = 仅潜行时。
 */
public abstract class NoPushBase extends Module {

    protected ModeValue mode;

    protected NoPushBase(String defaultMode) {
        this.mode = new ModeValue("Mode", this)
                .add(new SubMode("Always")).add(new SubMode("Ground")).add(new SubMode("Sneak"))
                .setDefault(defaultMode);
    }

    @EventLink
    public final Listener<PushOutOfBlockEvent> onPushOut = event -> {
        String current = this.mode.wo().getName();
        boolean active;
        if ("Ground".equals(current)) {
            active = aEg.thePlayer.onGround;
        } else if ("Sneak".equals(current)) {
            active = aEg.thePlayer.isSneaking();
        } else {
            active = true;
        }
        if (active) {
            event.setCancelled(true);
        }
    };
}
