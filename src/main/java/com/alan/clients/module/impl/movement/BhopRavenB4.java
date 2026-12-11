package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.player.MoveUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

/**
 * Bhop，移植自 RavenB4：
 * 地面起跳后按模式修正 motionY 与水平速度。Mode 数值对应原模块顺序：
 * 0 Vanilla、1 Strafe、2 Ground、3 Glide、4 7 tick、5 8 tick strafe、6 9 tick、7 9 tick strafe、8 Hurt time。
 */
@ModuleInfo(aliases = {"Bhop - RavenB4"}, description = "跳跃加速（移植自 RavenB4）", category = Category.MOVEMENT)
public final class BhopRavenB4 extends Module {

    private final NumberValue mode = new NumberValue("Mode", this, 2.0, 0.0, 8.0, 1.0);
    private final NumberValue speed = new NumberValue("Speed", this, 1.0, 0.0, 2.0, 0.05);
    private final NumberValue speedBoost = new NumberValue("Speed boost", this, 1.0, 0.0, 3.0, 0.1);
    private final NumberValue offset = new NumberValue("Offset", this, 0.0, -10.0, 10.0, 0.1);
    private final NumberValue strafeDecay = new NumberValue("Strafe decay", this, 0.01, 0.0, 0.2, 0.01);
    private final BooleanValue autoJump = new BooleanValue("Auto jump", this, true);
    private final BooleanValue disableInInventory = new BooleanValue("Disable in inventory", this, true);
    private final BooleanValue disableInLiquid = new BooleanValue("Disable in liquid", this, true);
    private final BooleanValue disableWithJumpPotion = new BooleanValue("Disable with jump potion", this, true);
    private final BooleanValue disableWhileCollided = new BooleanValue("Disable while collided", this, true);
    private final BooleanValue disableWhileSneaking = new BooleanValue("Disable while sneaking", this, true);
    private final BooleanValue maximizeStrafeTicks = new BooleanValue("Maximize strafe ticks", this, true);
    private final BooleanValue stopMotionOnDisable = new BooleanValue("Stop motion on disable", this, true);

    private boolean falling;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (!this.canBhop()) {
            this.falling = false;
            return;
        }
        boolean moving = MoveUtil.isMoving();
        if (!moving && !this.autoJump.wo()) {
            return;
        }
        if (aEg.thePlayer.onGround) {
            this.falling = false;
            if (aEg.thePlayer.motionY == MoveUtil.aOI) {
                aEg.thePlayer.jump();
                if (moving) {
                    this.strafeGround();
                }
            }
            return;
        }
        this.air(moving);
    };

    private boolean canBhop() {
        if (aEg.thePlayer.capabilities.isFlying
                || this.disableInInventory.wo() && aEg.currentScreen != null
                || this.disableWhileSneaking.wo() && aEg.thePlayer.isSneaking()
                || this.disableInLiquid.wo() && (aEg.thePlayer.isInWater() || aEg.thePlayer.isInLava())) {
            return false;
        }
        if (this.disableWithJumpPotion.wo() && aEg.thePlayer.isPotionActive(Potion.jump)) {
            return false;
        }
        return !this.disableWhileCollided.wo() || !aEg.thePlayer.isCollidedHorizontally;
    }

    private void strafeGround() {
        double boost = this.speedBoost();
        double target = (0.48475 + boost) * this.speed.wo().doubleValue()
                + this.offset.wo().doubleValue() / 100.0;
        MoveUtil.strafe(Math.max(0.0, target));
    }

    private void air(boolean moving) {
        int decimals = (int) Math.round(aEg.thePlayer.motionY * 10000.0);
        double current = MoveUtil.speed();
        if (aEg.thePlayer.motionY < -0.2) {
            this.falling = true;
        }
        switch (this.mode.wo().intValue()) {
            case 1:
                MoveUtil.strafe(current);
                break;
            case 2:
                if (this.falling) {
                    break;
                }
                if (this.maximizeStrafeTicks.wo() && decimals == -4475) {
                    MoveUtil.strafe(current);
                }
                break;
            case 3:
                double motionY = 0.0;
                double glideSpeed = 0.0;
                if (decimals == 3332) {
                    glideSpeed = current;
                } else if (decimals == -3766) {
                    motionY = -0.15;
                    glideSpeed = 0.275;
                } else if (decimals == -2254) {
                    motionY = -0.1;
                    glideSpeed = 0.27;
                } else if (decimals == -1764) {
                    motionY = -0.07;
                    glideSpeed = 0.27;
                } else if (decimals == -2225 || decimals == -1470) {
                    glideSpeed = 0.27;
                }
                if (this.falling || glideSpeed == 0.0) {
                    break;
                }
                if (motionY != 0.0) {
                    aEg.thePlayer.motionY = motionY;
                }
                glideSpeed = Math.max(current, glideSpeed);
                if (aEg.thePlayer.ticksExisted > 1) {
                    glideSpeed *= 1.0 - this.strafeDecay.wo().doubleValue();
                }
                MoveUtil.strafe(glideSpeed);
                break;
            case 4:
                this.tick7(decimals, current);
                break;
            case 5:
            case 7:
                this.tickStrafe(decimals, current, this.mode.wo().intValue() == 5);
                break;
            case 6:
                this.tick9(decimals, current);
                break;
            case 8:
                if (aEg.thePlayer.hurtTime > 0 || this.maximizeStrafeTicks.wo() && decimals == -4475 && !this.falling) {
                    MoveUtil.strafe(current);
                }
                break;
            default:
                break;
        }
    }

    private void tick7(int decimals, double current) {
        if (decimals == 3332) {
            aEg.thePlayer.motionY += 0.0568;
            if (this.maximizeStrafeTicks.wo()) {
                MoveUtil.strafe(current);
            }
        } else if (decimals == 2193) {
            aEg.thePlayer.motionY -= 0.13;
        } else if (decimals == 91) {
            aEg.thePlayer.motionY -= 0.2;
        } else if (decimals == -4102 && this.maximizeStrafeTicks.wo() && !this.falling) {
            MoveUtil.strafe(current);
        }
    }

    private void tick9(int decimals, double current) {
        if (decimals == 3332) {
            if (this.maximizeStrafeTicks.wo()) {
                MoveUtil.strafe(current);
            }
        } else if (decimals == 1648) {
            aEg.thePlayer.motionY -= 0.014;
        } else if (decimals == -886) {
            aEg.thePlayer.motionY -= 0.12;
        } else if (decimals == -4269 && this.maximizeStrafeTicks.wo() && !this.falling) {
            MoveUtil.strafe(current);
        }
    }

    private void tickStrafe(int decimals, double current, boolean eightTick) {
        if (decimals == 3332) {
            aEg.thePlayer.motionY += 0.0568;
            MoveUtil.strafe(current);
            return;
        }
        if (decimals == 2193) {
            aEg.thePlayer.motionY -= 0.13;
            return;
        }
        if (decimals == 91) {
            aEg.thePlayer.motionY -= 0.2;
            return;
        }
        if (this.falling) {
            return;
        }
        if (decimals == -3385) {
            aEg.thePlayer.motionY += eightTick ? 0.08 : 0.14;
            MoveUtil.strafe(current * (1.0 - this.strafeDecay.wo().doubleValue()));
        } else if (!eightTick && decimals == -2730) {
            aEg.thePlayer.motionY += 0.1;
            MoveUtil.strafe(current);
        } else if (eightTick && decimals == -4035 || eightTick && decimals == -3318
                || !eightTick && decimals == -3213 || !eightTick && decimals == -2479) {
            MoveUtil.strafe(current);
        }
    }

    private double speedBoost() {
        PotionEffect effect = aEg.thePlayer.getActivePotionEffect(Potion.moveSpeed);
        int level = effect == null ? 0 : effect.getAmplifier() + 1;
        if (level <= 0) {
            return 0.0;
        }
        if (level == 1) {
            return 0.03;
        }
        return level == 2 ? this.speedBoost.wo().doubleValue() / 10.0 : 0.06 * level;
    }

    @Override
    public void onDisable() {
        this.falling = false;
        if (this.stopMotionOnDisable.wo()) {
            MoveUtil.stop();
        }
    }
}
