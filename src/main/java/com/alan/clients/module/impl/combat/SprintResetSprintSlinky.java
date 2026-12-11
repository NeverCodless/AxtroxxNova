package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;

/**
 * SprintReset Sprint，移植自 Slinky sprint_reset 的 Sprint 模式：
 * 命中后延迟松开疾跑键并 setSprinting(false) Duration tick，再还原物理键并恢复疾跑。
 * 与 SprintReset - Slinky、SprintReset Combat - Slinky、SprintReset Sneak 独立。
 */
@ModuleInfo(aliases = {"SprintReset Sprint - Slinky"}, description = "疾跑键重置（Slinky Sprint 变体）", category = Category.COMBAT)
public final class SprintResetSprintSlinky extends Module {

    private final NumberValue delay = new NumberValue("Delay", this, 2.0, 0.0, 10.0, 0.5);
    private final NumberValue duration = new NumberValue("Duration", this, 2.0, 0.0, 10.0, 0.5);
    private final BooleanValue randomize = new BooleanValue("Randomize", this, false);
    private final BooleanValue waitForDamage = new BooleanValue("Wait for damage", this, false);
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, true);

    private int stage;
    private float countdown;
    private boolean hitSeen;
    private long lastHit;
    private int ticksSinceHurt;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (aEg.thePlayer == null || event.getLiving() == null || event.getLiving().isDead) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.lastHit >= 500L) {
            this.lastHit = now;
            this.hitSeen = true;
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        this.ticksSinceHurt++;
        if (aEg.thePlayer.hurtTime == 10) {
            this.ticksSinceHurt = 0;
        }
        if (this.countdown > 0.0F) {
            if (--this.countdown > 0.0F) {
                if (this.stage == 2) {
                    this.releaseSprint(true);
                }
                return;
            }
        }
        if (this.stage == 2) {
            this.releaseSprint(false);
            this.stage = 0;
            return;
        }
        if (this.stage == 1) {
            this.releaseSprint(true);
            this.stage = 2;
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
        if (!this.hitSeen || this.waitForDamage.wo() && this.ticksSinceHurt != 0) {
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
        this.stage = 1;
    };

    private void releaseSprint(boolean release) {
        KeyBinding key = aEg.gameSettings.cgG;
        if (release) {
            aEg.thePlayer.setSprinting(false);
            key.setPressed(false);
        } else {
            key.setPressed(GameSettings.isKeyDown(key));
            aEg.thePlayer.setSprinting(true);
        }
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.reset();

    @Override
    public void onDisable() {
        this.reset();
    }

    private void reset() {
        if (this.stage == 2 && aEg.thePlayer != null) {
            this.releaseSprint(false);
        }
        this.stage = 0;
        this.countdown = 0.0F;
        this.hitSeen = false;
        this.lastHit = 0L;
        this.ticksSinceHurt = 0;
    }
}