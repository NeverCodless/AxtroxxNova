package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.combat.KillAura;
import com.alan.clients.module.impl.ghost.AutoClicker;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.input.ClickEvent;
import com.alan.clients.value.impl.BooleanValue;
import org.lwjgl.input.Mouse;

/**
 * MoreSwing，移植自 Augustus：
 * 在 KillAura / AutoClicker / 左键点击触发时，额外补一次挥拳动画，让攻击手感更连贯。
 */
@ModuleInfo(aliases = {"MoreSwing - Augustus"}, description = "补挥拳动画（移植自 Augustus）", category = Category.RENDER)
public final class MoreSwingAugustus extends Module {

    private final BooleanValue whileKillAura = new BooleanValue("While KillAura", this, true);
    private final BooleanValue whileAutoClicker = new BooleanValue("While AutoClicker", this, true);
    private final BooleanValue whileLeftClick = new BooleanValue("While Left Click", this, false);

    @EventLink
    public final Listener<ClickEvent> onClick = event -> {
        if (aEg.thePlayer == null || !this.shouldTriggerExtraSwing()) {
            return;
        }
        if (!aEg.thePlayer.isSwingInProgress
                || aEg.thePlayer.swingProgressInt >= aEg.thePlayer.getArmSwingAnimationEnd() / 2
                || aEg.thePlayer.swingProgressInt < 0) {
            aEg.thePlayer.swingProgressInt = -1;
            aEg.thePlayer.isSwingInProgress = true;
        }
    };

    private boolean shouldTriggerExtraSwing() {
        if (aEg.currentScreen != null || aEg.thePlayer.isBlocking()) {
            return false;
        }
        KillAura killAura = this.e(KillAura.class);
        if (this.whileKillAura.wo() && killAura != null && killAura.isEnabled() && killAura.target != null) {
            return true;
        }
        AutoClicker autoClicker = this.e(AutoClicker.class);
        if (this.whileAutoClicker.wo() && autoClicker != null && autoClicker.isEnabled()) {
            return true;
        }
        return this.whileLeftClick.wo() && Mouse.isButtonDown(0);
    }
}
