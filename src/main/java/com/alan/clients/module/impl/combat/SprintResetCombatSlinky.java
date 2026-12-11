package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;

/**
 * SprintReset，移植自 Slinky C++：
 * 命中后等 Delay tick，再按 Mode 松开前进键 / 按住潜行键 / 松开疾跑键 Duration tick。
 * 支持 Randomize、Wait for damage（只在受击当 tick 启动）、Require weapon。
 */
@ModuleInfo(aliases = {"SprintReset Combat - Slinky"}, description = "命中后重置疾跑（移植自 Slinky，PreMotion 版）", category = Category.COMBAT)
public final class SprintResetCombatSlinky extends Module {

    private static final int IDLE = 0;
    private static final int WAITING = 1;
    private static final int RELEASED = 2;

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Forward")).add(new SubMode("Sneak")).add(new SubMode("Sprint")).setDefault("Forward");
    private final NumberValue delay = new NumberValue("Delay", this, 2.0, 0.0, 10.0, 0.5);
    private final NumberValue duration = new NumberValue("Duration", this, 2.0, 0.0, 10.0, 0.5);
    private final BooleanValue randomize = new BooleanValue("Randomize", this, false);
    private final BooleanValue waitForDamage = new BooleanValue("Wait for damage", this, false);
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, true);

    private int stage;
    private float countdown;
    private boolean hitSeen;
    private long lastOwnHit;
    private int ticksSinceHurt;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (aEg.thePlayer == null || event.getLiving() == null || event.getLiving().isDead) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.lastOwnHit >= 500L) {
            this.lastOwnHit = now;
            this.hitSeen = true;
        }
    };

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        this.ticksSinceHurt++;
        if (aEg.thePlayer.hurtTime == 10) {
            this.ticksSinceHurt = 0;
        }
        if (this.countdown > 0.0F) {
            this.countdown--;
            if (this.countdown > 0.0F) {
                if (this.stage == RELEASED) {
                    this.applyReset(true);
                }
                return;
            }
        }
        if (this.stage == RELEASED) {
            this.applyReset(false);
            this.stage = IDLE;
            return;
        }
        if (this.stage == WAITING) {
            this.applyReset(true);
            this.stage = RELEASED;
            this.hitSeen = false;
            float value = this.duration.wo().floatValue();
            if (this.randomize.wo()) {
                value = Math.max(0.0F, value - ThreadLocalRandom.current().nextFloat());
                if (ThreadLocalRandom.current().nextDouble() < 0.075) {
                    value += 1.0F + ThreadLocalRandom.current().nextFloat();
                }
            }
            this.countdown = value;
            return;
        }
        if (!this.hitSeen) {
            return;
        }
        if (this.waitForDamage.wo() && this.ticksSinceHurt != 0) {
            return;
        }
        if (this.requireWeapon.wo()) {
            net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
            if (held == null || !(held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe)) {
                return;
            }
        }
        float value = this.delay.wo().floatValue();
        if (this.randomize.wo()) {
            value += ThreadLocalRandom.current().nextFloat() * 2.0F;
        }
        this.countdown = value;
        this.stage = WAITING;
    };

    private KeyBinding resetKey() {
                KeyBinding axtroxx$switch0;
        switch ((this.mode.wo().getName())) {
            case "Sneak":
                axtroxx$switch0 = aEg.gameSettings.keyBindSneak;
                break;
            case "Sprint":
                axtroxx$switch0 = aEg.gameSettings.cgG;
                break;
            default:
                axtroxx$switch0 = aEg.gameSettings.keyBindForward;
                break;
        }
return axtroxx$switch0;
    }

    private void applyReset(boolean on) {
        KeyBinding key = this.resetKey();
        if ("Sprint".equals(this.mode.wo().getName())) {
            aEg.thePlayer.setSprinting(!on);
        }
        key.setPressed(on ? "Sneak".equals(this.mode.wo().getName()) : GameSettings.isKeyDown(key));
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.resetState();

    @Override
    public void onDisable() {
        this.resetState();
    }

    private void resetState() {
        if (this.stage == RELEASED && aEg.thePlayer != null) {
            this.applyReset(false);
        }
        this.stage = IDLE;
        this.countdown = 0.0F;
        this.hitSeen = false;
        this.lastOwnHit = 0L;
        this.ticksSinceHurt = 0;
    }
}