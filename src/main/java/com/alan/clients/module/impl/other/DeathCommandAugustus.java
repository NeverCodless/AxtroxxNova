package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.StringValue;

/**
 * DeathCommand，移植自 Augustus：
 * 死亡后延迟指定毫秒执行一条命令（默认 /warp ffa），每次死亡只执行一次。
 */
@ModuleInfo(aliases = {"DeathCommand - Augustus"}, description = "死亡后执行命令（移植自 Augustus）", category = Category.PLAYER)
public final class DeathCommandAugustus extends Module {

    private final StringValue command = new StringValue("Command", this, "/warp ffa");
    private final NumberValue delay = new NumberValue("Delay (ms)", this, 0.0, 0.0, 2000.0, 50.0);

    private long diedAt;
    private boolean commandSent;
    private boolean wasDead;

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (aEg.thePlayer.getHealth() <= 0.0F || aEg.thePlayer.isDead) {
            if (!this.wasDead) {
                this.commandSent = false;
                this.diedAt = System.currentTimeMillis();
            }
            this.wasDead = true;
            String message = this.command.wo();
            if (!this.commandSent && message != null && !message.trim().isEmpty()
                    && System.currentTimeMillis() - this.diedAt >= this.delay.wo().longValue()) {
                aEg.thePlayer.sendChatMessage(message.trim());
                this.commandSent = true;
            }
        } else {
            this.wasDead = false;
        }
    };

    @Override
    public void onEnable() {
        this.commandSent = false;
        this.wasDead = false;
    }
}
