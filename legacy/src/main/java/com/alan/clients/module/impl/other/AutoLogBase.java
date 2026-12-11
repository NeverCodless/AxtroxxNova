package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.entity.player.EntityPlayer;

/**
 * AutoLog 公用底座：低血或附近出现真人时自动断线。
 * Health = 只看血量；Player = 只看附近玩家；Both = 任一满足即断。
 */
public abstract class AutoLogBase extends Module {

    protected ModeValue mode;
    protected NumberValue health;
    protected NumberValue range;
    private boolean triggered;

    protected AutoLogBase(String defaultMode, double healthDefault, double rangeDefault) {
        this.mode = new ModeValue("Mode", this)
                .add(new SubMode("Health")).add(new SubMode("Player")).add(new SubMode("Both"))
                .setDefault(defaultMode);
        this.health = new NumberValue("Health", this, healthDefault, 1.0, 20.0, 0.5);
        this.range = new NumberValue("Range", this, rangeDefault, 4.0, 64.0, 1.0);
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || this.triggered) {
            return;
        }
        String current = this.mode.wo().getName();
        boolean lowHealth = aEg.thePlayer.getHealth() <= this.health.wo().floatValue();

        boolean playerNear = false;
        for (EntityPlayer player : aEg.theWorld.playerEntities) {
            if (player != aEg.thePlayer && !player.isDead
                    && aEg.thePlayer.getDistanceToEntity(player) <= this.range.wo().doubleValue()) {
                playerNear = true;
                break;
            }
        }

        boolean trigger = "Health".equals(current) ? lowHealth
                : "Player".equals(current) ? playerNear
                : lowHealth || playerNear;
        if (trigger) {
            this.triggered = true;
            aEg.theWorld.sendQuittingDisconnectingPacket();
        }
    };

    @Override
    public void onEnable() {
        this.triggered = false;
    }
}
