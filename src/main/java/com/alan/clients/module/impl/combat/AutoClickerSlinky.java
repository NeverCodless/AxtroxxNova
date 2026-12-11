package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.util.MovingObjectPosition;
import org.lwjgl.input.Mouse;

/**
 * AutoClicker，移植自 Slinky C++：
 * 按住左键时按 CPS 交替发按下/释放，Randomize 加 ±20% 噪声；Double 模式偶发 14ms 双击，
 * Burst 模式偶发 1–3 次 20ms 快击。可挖方块时停点、武器限定、使用物品时暂停。
 * 源的背包拖拽填充未复刻。
 */
@ModuleInfo(aliases = {"AutoClicker - Slinky"}, description = "随机节奏自动连点（移植自 Slinky）", category = Category.COMBAT)
public final class AutoClickerSlinky extends Module {

    private final NumberValue cps = new NumberValue("CPS", this, 12.0, 1.0, 20.0, 0.5);
    private final BooleanValue randomize = new BooleanValue("Randomize", this, true);
    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Even")).add(new SubMode("Double")).setDefault("Even");
    private final BooleanValue burst = new BooleanValue("Burst", this, true);
    private final BooleanValue breakBlocks = new BooleanValue("Break blocks", this, true);
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, false);
    private final BooleanValue pauseWhenUsing = new BooleanValue("Pause when using", this, true);

    private double timeToEdge;
    private double lastDelay;
    private boolean oursDown;
    private boolean doublePending;
    private int burstClicks;
    private long lastFrameNanos;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer != null && aEg.theWorld != null) {
            aEg.leftClickCounter = 0;
        }
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        long now = System.nanoTime();
        double dt = this.lastFrameNanos == 0L ? 0.05 : (now - this.lastFrameNanos) / 1.0E9;
        this.lastFrameNanos = now;
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null || !Mouse.isButtonDown(0)) {
            this.release();
            return;
        }
        if (this.breakBlocks.wo() && aEg.objectMouseOver != null
                && aEg.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK
                || this.requireWeapon.wo() && !this.holdingWeapon()
                || this.pauseWhenUsing.wo() && aEg.thePlayer.isUsingItem()) {
            this.release();
            this.timeToEdge = 0.0;
            return;
        }
        this.timeToEdge -= dt * aEg.timer.dzD;
        if (this.timeToEdge > 0.0) {
            return;
        }
        if (this.oursDown) {
            this.setDown(false);
            this.timeToEdge = this.lastDelay;
            return;
        }
        this.setDown(true);
        double delay = this.nextDelay();
        this.lastDelay = delay;
        this.timeToEdge = delay;
    };

    private double nextDelay() {
        double speed = this.cps.wo().doubleValue();
        if (this.randomize.wo()) {
            speed *= 0.8 + ThreadLocalRandom.current().nextDouble() * 0.4;
        }
        double delay;
        if ("Double".equals(this.mode.wo().getName())) {
            if (this.doublePending) {
                delay = 0.014;
                this.doublePending = false;
            } else {
                delay = Math.max(0.014, 1.0 / Math.max(0.1, speed) - 0.014);
                if (ThreadLocalRandom.current().nextDouble() < 0.06) {
                    this.doublePending = true;
                }
            }
        } else {
            delay = 0.5 / Math.max(0.1, speed);
        }
        if (this.burstClicks <= 0 && this.burst.wo() && ThreadLocalRandom.current().nextDouble() < 0.04) {
            this.burstClicks = 1 + ThreadLocalRandom.current().nextInt(3);
        }
        if (this.burstClicks > 0) {
            this.burstClicks--;
            delay = 0.02 + ThreadLocalRandom.current().nextDouble() * 0.01;
        }
        return delay;
    }

    private void setDown(boolean down) {
        KeyBinding.setKeyBindState(aEg.gameSettings.cgK.getKeyCode(), down);
        if (down) {
            KeyBinding.onTick(aEg.gameSettings.cgK.getKeyCode());
        }
        this.oursDown = down;
    }

    private boolean holdingWeapon() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && (held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe);
    }

    private void release() {
        if (this.oursDown && aEg.thePlayer != null) {
            KeyBinding.setKeyBindState(aEg.gameSettings.cgK.getKeyCode(), false);
        }
        this.oursDown = false;
        this.timeToEdge = 0.0;
        this.lastDelay = 0.0;
        this.doublePending = false;
        this.burstClicks = 0;
    }

    @Override
    public void onDisable() {
        this.release();
    }
}