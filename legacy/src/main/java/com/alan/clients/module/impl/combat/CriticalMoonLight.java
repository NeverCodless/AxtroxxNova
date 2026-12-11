package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.movement.FreezeMoonLight;
import com.alan.clients.module.impl.movement.Speed;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.motion.StrafeEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.util.player.MoveUtil;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.entity.EntityLivingBase;

/**
 * Critical，移植自 MoonLight：
 * Jump：攻击后在 Strafe 阶段起跳，下一刀暴击。
 * AutoFreeze：有目标时起跳，下落阶段开 Freeze 锁住滞空，目标消失后关闭。
 * AutoSpeed：有目标时强制开 Speed，没目标时强制关（与源行为一致，会覆盖手动开关）。
 * 另外源在 hurtTime==9 时补一次暴击粒子，这里保留。
 */
@ModuleInfo(aliases = {"Critical - MoonLight"}, description = "暴击辅助（移植自 MoonLight）", category = Category.COMBAT)
public final class CriticalMoonLight extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Jump")).add(new SubMode("AutoFreeze")).add(new SubMode("AutoSpeed"))
            .setDefault("Jump");

    private boolean attacking;
    private boolean stuckEnabled;

    @Override
    public void onEnable() {
        this.stuckEnabled = false;
        this.attacking = false;
    }

    @Override
    public void onDisable() {
        if (this.stuckEnabled) {
            FreezeMoonLight freeze = this.e(FreezeMoonLight.class);
            if (freeze != null && freeze.isEnabled()) {
                freeze.setEnabled(false);
            }
            this.stuckEnabled = false;
        }
    }

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        EntityLivingBase living = event.getLiving();
        if (aEg.thePlayer.onGround && living != null) {
            if (living.hurtTime == 9) {
                aEg.thePlayer.onCriticalHit(living);
            }
            this.attacking = true;
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        KillAura aura = this.e(KillAura.class);
        boolean hasTarget = aura != null && aura.jE != null && !aura.jE.isDead;
        switch (this.mode.wo().getName()) {
            case "AutoFreeze": {
                FreezeMoonLight freeze = this.e(FreezeMoonLight.class);
                if (freeze == null) {
                    break;
                }
                if (hasTarget && aEg.thePlayer.onGround) {
                    aEg.thePlayer.jump();
                }
                if (aEg.thePlayer.fallDistance > 0.0F) {
                    if (!freeze.isEnabled()) {
                        freeze.setEnabled(true);
                    }
                    this.stuckEnabled = true;
                }
                if (!hasTarget && this.stuckEnabled) {
                    freeze.setEnabled(false);
                    this.stuckEnabled = false;
                }
                break;
            }
            case "AutoSpeed": {
                Speed speed = this.e(Speed.class);
                if (speed == null) {
                    break;
                }
                if (hasTarget) {
                    if (!speed.isEnabled()) {
                        speed.setEnabled(true);
                    } else if (!MoveUtil.isMoving() && aEg.thePlayer.onGround) {
                        aEg.thePlayer.jump();
                    }
                } else if (speed.isEnabled()) {
                    speed.setEnabled(false);
                }
                break;
            }
            default:
                break;
        }
    };

    @EventLink
    public final Listener<StrafeEvent> onStrafe = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if ("Jump".equals(this.mode.wo().getName()) && this.attacking && aEg.thePlayer.onGround) {
            aEg.thePlayer.jump();
            this.attacking = false;
        }
    };
}