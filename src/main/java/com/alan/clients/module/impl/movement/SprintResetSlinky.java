package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 移植自 Slinky（src/logic/combat/sprint_reset.cpp）。
 * 逻辑：命中后等待 delay tick，再松开按键 duration tick 触发击退重置。
 * mode: ReleaseForward（松 W）/ Sneak（按潜行）/ ReleaseSprint（停疾跑）。
 */
@ModuleInfo(aliases = {"SprintReset - Slinky"}, description = "Slinky 风格 SprintReset（击退重置）", category = Category.MOVEMENT)
public final class SprintResetSlinky extends Module {

    private final ModeValue mode = new ModeValue("mode", this)
            .add(new SubMode("ReleaseForward")).add(new SubMode("Sneak")).add(new SubMode("ReleaseSprint"))
            .setDefault("ReleaseForward");
    private final NumberValue delay = new NumberValue("delay", this, 0.0, 0.0, 5.0, 1.0);
    private final NumberValue duration = new NumberValue("duration", this, 1.0, 1.0, 5.0, 1.0);
    private final BooleanValue randomize = new BooleanValue("randomize", this, true);
    private final BooleanValue waitForDamage = new BooleanValue("wait_for_damage", this, false);
    private final BooleanValue requireWeapon = new BooleanValue("require_weapon", this, false);

    private int stage; // 0 idle, 1 waiting, 2 released
    private int countdown;
    private boolean hitSeen;
    private boolean savedForward;
    private boolean savedSneak;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (this.requireWeapon.wo() && !(aEg.thePlayer.getHeldItem() != null
                && aEg.thePlayer.getHeldItem().getItem() instanceof net.minecraft.item.ItemSword)) {
            return;
        }
        if (this.waitForDamage.wo() && aEg.thePlayer.hurtTime == 0) {
            return;
        }
        this.hitSeen = true;
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.countdown > 0) {
            this.countdown--;
            if (this.stage == 2) {
                this.releaseKeys();
            }
            return;
        }

        if (this.stage == 2) {
            this.restoreKeys();
            this.stage = 0;
            return;
        }

        if (this.stage == 1) {
            if (this.randomize.wo() && ThreadLocalRandom.current().nextBoolean()) {
                // 随机化时偶尔延后一 tick
                this.countdown = 1;
                return;
            }
            this.stage = 2;
            this.savedForward = aEg.gameSettings.keyBindForward.isPressed();
            this.savedSneak = aEg.gameSettings.keyBindSneak.isPressed();
            this.releaseKeys();
            this.countdown = Math.max(1, this.duration.wo().intValue());
            return;
        }

        if (!this.hitSeen) {
            return;
        }
        this.hitSeen = false;
        this.stage = 1;
        this.countdown = Math.max(0, this.delay.wo().intValue());
    };

    private void releaseKeys() {
        switch (this.mode.wo().getName()) {
            case "Sneak":
                aEg.gameSettings.keyBindSneak.setPressed(true);
                break;
            case "ReleaseSprint":
                aEg.thePlayer.setSprinting(false);
                break;
            default:
                aEg.gameSettings.keyBindForward.setPressed(false);
                break;
        }
    }

    private void restoreKeys() {
        aEg.gameSettings.keyBindForward.setPressed(this.savedForward);
        aEg.gameSettings.keyBindSneak.setPressed(this.savedSneak);
    }

    @Override
    public void onDisable() {
        this.stage = 0;
        this.countdown = 0;
        this.hitSeen = false;
        this.restoreKeys();
    }
}
