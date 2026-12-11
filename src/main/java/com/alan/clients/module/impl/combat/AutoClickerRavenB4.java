package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.block.BlockLiquid;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemSword;
import net.minecraft.util.MovingObjectPosition;
import org.lwjgl.input.Mouse;

/**
 * AutoClicker，移植自 RavenB4：
 * 左右键独立 CPS 调度，带 20% 慢速阶段（1.1–1.25×）与 25% 额外 50–90ms 延迟；
 * 支持 click on damage、break blocks、weapon only、blocks only、jitter、block hit。
 * 用 KeyBinding.setKeyBindState/onTick 模拟点击，不调用系统 Robot。
 */
@ModuleInfo(aliases = {"AutoClicker - RavenB4"}, description = "人化自动连点（移植自 RavenB4）", category = Category.COMBAT)
public final class AutoClickerRavenB4 extends Module {

    private final NumberValue minCps = new NumberValue("Min CPS", this, 12.0, 1.0, 20.0, 0.5);
    private final NumberValue maxCps = new NumberValue("Max CPS", this, 16.0, 1.0, 20.0, 0.5);
    private final NumberValue blockHit = new NumberValue("Block hit", this, 0.0, 0.0, 100.0, 1.0);
    private final NumberValue jitter = new NumberValue("Jitter", this, 0.0, 0.0, 5.0, 0.1);
    private final BooleanValue leftClick = new BooleanValue("Left click", this, true);
    private final BooleanValue clickOnDamage = new BooleanValue("Click on damage", this, true);
    private final BooleanValue breakBlocks = new BooleanValue("Break blocks", this, false);
    private final BooleanValue weaponOnly = new BooleanValue("Weapon only", this, false);
    private final BooleanValue rightClick = new BooleanValue("Right click", this, true);
    private final BooleanValue blocksOnly = new BooleanValue("Blocks only", this, false);

    private long leftPress;
    private long leftRelease;
    private long rightPress;
    private long rightRelease;
    private long lastLeftDelay = 50L;
    private long lastRightDelay = 50L;
    private long phaseEnd;
    private long extraEnd;
    private boolean slowPhase;
    private double slowFactor = 1.15;
    private boolean breaking;
    private boolean blockHitDown;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            this.releaseAll();
            return;
        }
        long now = System.currentTimeMillis();
        if (now > this.phaseEnd) {
            this.slowPhase = ThreadLocalRandom.current().nextInt(100) >= 80;
            if (this.slowPhase) {
                this.slowFactor = 1.1 + ThreadLocalRandom.current().nextDouble() * 0.15;
            }
            this.phaseEnd = now + 700 + ThreadLocalRandom.current().nextInt(1501);
        }
        if (now > this.extraEnd) {
            if (ThreadLocalRandom.current().nextInt(100) >= 75 && this.leftPress > 0L) {
                this.leftPress += 50 + ThreadLocalRandom.current().nextInt(41);
            }
            this.extraEnd = now + 700 + ThreadLocalRandom.current().nextInt(1501);
        }
        if (Mouse.isButtonDown(0) && this.leftClick.wo() && this.leftAllowed()) {
            if (this.breakBlocks.wo() && this.lookingAtSolidBlock()) {
                this.breaking = true;
                KeyBinding.setKeyBindState(aEg.gameSettings.cgK.getKeyCode(), true);
                return;
            }
            this.breaking = false;
            this.processLeft(now);
        } else {
            this.breaking = false;
            KeyBinding.setKeyBindState(aEg.gameSettings.cgK.getKeyCode(), false);
            this.leftPress = 0L;
            this.leftRelease = 0L;
        }
        if (Mouse.isButtonDown(1) && this.rightClick.wo() && this.rightAllowed()) {
            this.processRight(now);
        } else {
            KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), false);
            this.rightPress = 0L;
            this.rightRelease = 0L;
        }
        if (this.blockHitDown) {
            KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), false);
            this.blockHitDown = false;
        }
    };

    private boolean leftAllowed() {
        if (this.weaponOnly.wo()) {
            net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
            if (held == null || !(held.getItem() instanceof ItemSword)) {
                return false;
            }
        }
        return !this.clickOnDamage.wo() || aEg.thePlayer.hurtTime > 0 || this.targetJustHit();
    }

    private boolean targetJustHit() {
        return aEg.objectMouseOver != null && aEg.objectMouseOver.entityHit instanceof net.minecraft.entity.EntityLivingBase
                && ((net.minecraft.entity.EntityLivingBase) (aEg.objectMouseOver.entityHit)).hurtTime == 10;
    }

    private boolean rightAllowed() {
        if (!this.blocksOnly.wo()) {
            return true;
        }
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && held.getItem() instanceof net.minecraft.item.ItemBlock;
    }

    private void processLeft(long now) {
        if (this.leftPress == 0L) {
            this.scheduleLeft(now);
            return;
        }
        if (now >= this.leftPress) {
            if (this.jitter.wo().doubleValue() > 0.0) {
                double amount = this.jitter.wo().doubleValue() * 0.45;
                aEg.thePlayer.pl += (ThreadLocalRandom.current().nextFloat() * 2.0F - 1.0F) * (float)amount;
                aEg.thePlayer.rotationPitch += (ThreadLocalRandom.current().nextFloat() * 2.0F - 1.0F) * (float)(amount * 0.45);
            }
            KeyBinding.setKeyBindState(aEg.gameSettings.cgK.getKeyCode(), true);
            KeyBinding.onTick(aEg.gameSettings.cgK.getKeyCode());
            this.leftRelease = now + this.lastLeftDelay / 2L - ThreadLocalRandom.current().nextInt(10);
            this.leftPress = Long.MAX_VALUE;
            this.maybeBlockHit();
        } else if (this.leftRelease > 0L && now >= this.leftRelease) {
            KeyBinding.setKeyBindState(aEg.gameSettings.cgK.getKeyCode(), false);
            this.leftRelease = 0L;
            this.scheduleLeft(now);
        }
    }

    private void processRight(long now) {
        if (this.rightPress == 0L) {
            this.scheduleRight(now);
            return;
        }
        if (now >= this.rightPress) {
            KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), true);
            KeyBinding.onTick(aEg.gameSettings.cgI.getKeyCode());
            this.rightRelease = now + this.lastRightDelay / 2L - ThreadLocalRandom.current().nextInt(10);
            this.rightPress = Long.MAX_VALUE;
        } else if (this.rightRelease > 0L && now >= this.rightRelease) {
            KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), false);
            this.rightRelease = 0L;
            this.scheduleRight(now);
        }
    }

    private void scheduleLeft(long now) {
        long delay = this.nextDelay();
        this.lastLeftDelay = delay;
        this.leftPress = now + delay;
        this.leftRelease = 0L;
    }

    private void scheduleRight(long now) {
        long delay = this.nextDelay();
        this.lastRightDelay = delay;
        this.rightPress = now + delay;
        this.rightRelease = 0L;
    }

    private long nextDelay() {
        double min = Math.min(this.minCps.wo().doubleValue(), this.maxCps.wo().doubleValue());
        double max = Math.max(this.minCps.wo().doubleValue(), this.maxCps.wo().doubleValue());
        double cps = min + ThreadLocalRandom.current().nextDouble() * (max - min) + ThreadLocalRandom.current().nextDouble() * 0.7 - 0.3;
        long delay = Math.max(1L, Math.round(1000.0 / Math.max(0.1, cps)));
        if (this.slowPhase) {
            delay = (long)(delay * this.slowFactor);
        }
        return delay;
    }

    private void maybeBlockHit() {
        if (this.blockHit.wo().doubleValue() <= 0.0 || !Mouse.isButtonDown(1)) {
            return;
        }
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        if (held == null || !(held.getItem() instanceof ItemSword)) {
            return;
        }
        if (ThreadLocalRandom.current().nextDouble(100.0) < this.blockHit.wo().doubleValue()) {
            KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), true);
            KeyBinding.onTick(aEg.gameSettings.cgI.getKeyCode());
            this.blockHitDown = true;
        }
    }

    private boolean lookingAtSolidBlock() {
        return aEg.objectMouseOver != null && aEg.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK
                && aEg.objectMouseOver.getBlockPos() != null
                && aEg.theWorld.getBlockState(aEg.objectMouseOver.getBlockPos()).getBlock() != Blocks.air
                && !(aEg.theWorld.getBlockState(aEg.objectMouseOver.getBlockPos()).getBlock() instanceof BlockLiquid);
    }

    private void releaseAll() {
        KeyBinding.setKeyBindState(aEg.gameSettings.cgK.getKeyCode(), false);
        KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), false);
        this.leftPress = 0L;
        this.leftRelease = 0L;
        this.rightPress = 0L;
        this.rightRelease = 0L;
        this.breaking = false;
        this.blockHitDown = false;
    }

    @Override
    public void onDisable() {
        this.releaseAll();
    }
}