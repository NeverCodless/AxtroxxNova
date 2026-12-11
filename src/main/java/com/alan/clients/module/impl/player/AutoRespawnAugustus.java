package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.client.gui.GuiGameOver;

/**
 * AutoRespawn，移植自 Augustus：
 * 死亡界面出现后随机延迟一段时间自动重生，并关闭死亡界面。
 */
@ModuleInfo(aliases = {"AutoRespawn - Augustus"}, description = "死亡自动重生（移植自 Augustus）", category = Category.PLAYER)
public final class AutoRespawnAugustus extends Module {

    private final NumberValue delay = new NumberValue("Delay", this, 1.5, 0.0, 5.0, 0.1);

    private long deathAt;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.currentScreen instanceof GuiGameOver) {
            if (this.deathAt == 0L) {
                this.deathAt = System.currentTimeMillis();
            }
            long elapsed = System.currentTimeMillis() - this.deathAt;
            if (aEg.thePlayer != null && aEg.thePlayer.isDead
                    && elapsed >= (long)(this.delay.wo().floatValue() * 1000.0F)) {
                aEg.thePlayer.respawnPlayer();
                aEg.displayGuiScreen(null);
                this.deathAt = 0L;
            }
        } else {
            this.deathAt = 0L;
        }
    };

    @Override
    public void onDisable() {
        this.deathAt = 0L;
    }
}
