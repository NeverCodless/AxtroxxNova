package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.client.gui.GuiGameOver;

/**
 * AutoRespawn，移植自 NightX：
 * 死亡后自动复活并关掉死亡界面。
 * 原版的 enableButtonsTimer 在这个 jar 里被移除，所以非 Instant 模式改用“界面打开多久”判断。
 */
@ModuleInfo(aliases = {"AutoRespawn"}, description = "自动复活（移植自 NightX）", category = Category.PLAYER)
public final class AutoRespawn extends Module {

    private static final long MIN_INTERVAL = 500L;

    private final BooleanValue instant = new BooleanValue("Instant", this, true);
    private final NumberValue delay = new NumberValue("Delay", this, 300.0, 0.0, 2000.0, 50.0,
            () -> !this.instant.wo());

    private long screenSince;
    private long lastAttempt;
    private boolean wasOnDeathScreen;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            this.wasOnDeathScreen = false;
            return;
        }
        boolean deathScreen = aEg.currentScreen instanceof GuiGameOver;
        long now = System.currentTimeMillis();
        if (deathScreen && !this.wasOnDeathScreen) {
            this.screenSince = now;
        }
        this.wasOnDeathScreen = deathScreen;

        if (now - this.lastAttempt < MIN_INTERVAL) {
            return;
        }
        if (this.instant.wo()) {
            // 只认真实的死亡状态；残留的死亡界面不该反复发复活包
            if (aEg.thePlayer.getHealth() > 0.0F && !aEg.thePlayer.isDead) {
                return;
            }
        } else {
            if (!deathScreen || now - this.screenSince < this.delay.wo().doubleValue()) {
                return;
            }
        }
        this.lastAttempt = now;
        aEg.thePlayer.respawnPlayer();
        aEg.displayGuiScreen(null);
    };

    @Override
    public void onEnable() {
        this.screenSince = 0L;
        this.lastAttempt = 0L;
        this.wasOnDeathScreen = false;
    }

    @Override
    public void onDisable() {
        this.wasOnDeathScreen = false;
    }
}
