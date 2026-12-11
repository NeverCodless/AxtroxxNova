package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PostMotionEvent;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.util.MovingObjectPosition;
import org.lwjgl.input.Mouse;

/**
 * JumpReset，移植自 Raven：
 * 受击那一 tick 自动点一下空格，利用跳跃重置击退。
 * 高处落地后的第一下受击不触发，避免自己把自己弹飞。
 */
@ModuleInfo(aliases = {"JumpReset - Raven"}, description = "受击自动跳跃重置击退（移植自 Raven）", category = Category.COMBAT)
public final class JumpResetRaven extends Module {

    private final NumberValue chance = new NumberValue("Chance", this, 80.0, 0.0, 100.0, 1.0);
    private final BooleanValue requireMouseDown = new BooleanValue("Require Mouse Down", this, false);
    private final BooleanValue requireMovingForward = new BooleanValue("Require Moving Forward", this, true);
    private final BooleanValue requireAim = new BooleanValue("Require Aim", this, true);

    private boolean setJump;
    private boolean ignoreNext;
    private int lastHurtTime;
    private float lastFallDistance;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        int hurtTime = aEg.thePlayer.hurtTime;
        boolean onGround = aEg.thePlayer.onGround;
        // 高处落地后的第一下受击不做 jump reset
        if (onGround && this.lastFallDistance > 3.0F && !aEg.thePlayer.capabilities.isCreativeMode) {
            this.ignoreNext = true;
        }
        if (hurtTime > this.lastHurtTime) {
            boolean mouseOk = !this.requireMouseDown.wo() || Mouse.isButtonDown(0);
            boolean aimOk = !this.requireAim.wo() || this.aimingAtPlayer();
            boolean forwardOk = !this.requireMovingForward.wo()
                    || GameSettings.isKeyDown(aEg.gameSettings.keyBindForward);
            boolean chanceOk = this.chance.wo().doubleValue() >= 100.0
                    || ThreadLocalRandom.current().nextDouble(100.0) < this.chance.wo().doubleValue();
            boolean stateOk = onGround && !aEg.thePlayer.isBurning() && !this.hasBadEffect();
            if (!this.ignoreNext && stateOk && aimOk && forwardOk && mouseOk && chanceOk) {
                this.setJump = true;
                aEg.gameSettings.keyBindJump.setPressed(true);
            }
            this.ignoreNext = false;
        }
        this.lastHurtTime = hurtTime;
        this.lastFallDistance = aEg.thePlayer.fallDistance;
    };

    @EventLink
    public final Listener<PostMotionEvent> onPostMotion = event -> {
        // 只松开我们自己按下的跳跃，玩家自己按着就保持
        if (this.setJump && !GameSettings.isKeyDown(aEg.gameSettings.keyBindJump)) {
            this.setJump = false;
            aEg.gameSettings.keyBindJump.setPressed(false);
        }
    };

    private boolean aimingAtPlayer() {
        MovingObjectPosition over = aEg.objectMouseOver;
        return over != null && over.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY
                && over.entityHit instanceof EntityPlayer;
    }

    private boolean hasBadEffect() {
        return aEg.thePlayer.isPotionActive(Potion.jump)
                || aEg.thePlayer.isPotionActive(Potion.poison)
                || aEg.thePlayer.isPotionActive(Potion.wither);
    }

    @Override
    public void onEnable() {
        this.setJump = false;
        this.ignoreNext = false;
        this.lastHurtTime = 0;
        this.lastFallDistance = 0.0F;
    }

    @Override
    public void onDisable() {
        if (this.setJump && aEg.thePlayer != null && !GameSettings.isKeyDown(aEg.gameSettings.keyBindJump)) {
            aEg.gameSettings.keyBindJump.setPressed(false);
        }
        this.setJump = false;
        this.ignoreNext = false;
    }
}
