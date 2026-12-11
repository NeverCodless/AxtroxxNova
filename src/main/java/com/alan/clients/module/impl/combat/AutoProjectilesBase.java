package com.alan.clients.module.impl.combat;

import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.SlotComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.Module;
import com.alan.clients.module.impl.combat.KillAura;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;

/**
 * AutoProjectiles 公用底座，行为对照 Myau：
 * 目标超出近战范围时切鸡蛋/雪球，转向预判点后连续投掷，结束切回原槽。
 * 状态机：0 空闲 → 1 切槽 → 2 转向 → 3 投掷 → 4 切回。
 */
public abstract class AutoProjectilesBase extends Module {

    protected NumberValue range;
    protected NumberValue amount;
    protected BooleanValue prediction;
    protected BooleanValue teams;
    protected BooleanValue weaponOnly;

    private EntityLivingBase target;
    private int lastSlot = -1;
    private long lastThrow;
    private int state;
    private int remaining;

    protected AutoProjectilesBase(double rangeDefault, int amountDefault, boolean predictionDefault,
                                  boolean teamsDefault, boolean weaponOnlyDefault) {
        this.range = new NumberValue("Range", this, rangeDefault, 3.0, 15.0, 0.5);
        this.amount = new NumberValue("Amount", this, amountDefault, 1.0, 10.0, 1.0);
        this.prediction = new BooleanValue("Prediction", this, predictionDefault);
        this.teams = new BooleanValue("Teams", this, teamsDefault);
        this.weaponOnly = new BooleanValue("Weapon Only", this, weaponOnlyDefault);
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        // 只在空闲阶段检查 Weapon Only；切槽后手里已经是鸡蛋/雪球，不能再按武器判定
        if (this.state == 0 && this.weaponOnly.wo() && !(aEg.thePlayer.getHeldItem() != null
                && aEg.thePlayer.getHeldItem().getItem() instanceof ItemSword)) {
            this.reset();
            return;
        }
        if (this.projectileSlot() < 0) {
            this.reset();
            return;
        }

        switch (this.state) {
            case 0: {
                this.target = this.findTarget();
                if (this.target == null || !this.canThrow()) {
                    return;
                }
                this.remaining = this.amount.wo().intValue();
                this.state = 1;
            
                break;
            }
            case 1: {
                this.lastSlot = aEg.thePlayer.inventory.currentItem;
                SlotComponent.setSlot(this.projectileSlot());
                this.state = 2;
            
                break;
            }
            case 2: {
                if (this.target == null || this.target.isDead || this.target.getHealth() <= 0.0F) {
                    this.state = 4;
                    return;
                }
                Vector2f rotations = this.rotationsTo(this.aimPoint(this.target));
                RotationComponent.setRotations(rotations, 180.0, MovementFix.NORMAL);
                this.state = 3;
            
                break;
            }
            case 3: {
                this.throwProjectile();
                if (--this.remaining <= 0) {
                    this.state = 4;
                } else {
                    this.state = 2;
                }
            
                break;
            }
            case 4: {
                this.switchBack();
                this.lastThrow = System.currentTimeMillis();
                this.target = null;
                this.state = 0;
            
                break;
            }
            default: {
            
                break;
            }
        }
    };

    private boolean canThrow() {
        double distance = aEg.thePlayer.getDistanceToEntity(this.target);
        // 只有 KillAura 开启且目标已进入近战范围时才让位给剑；否则近距离照样扔
        KillAura aura = this.e(KillAura.class);
        if (aura != null && aura.isEnabled() && distance <= 3.0) {
            return false;
        }
        return System.currentTimeMillis() - this.lastThrow >= this.smartDelay(distance);
    }

    /** 距离越近延迟越小，避免贴脸连扔；与 Myau 的分段一致。 */
    private long smartDelay(double distance) {
        if (distance <= 3.5) {
            return 0L;
        }
        if (distance <= 3.8) {
            return 20L;
        }
        if (distance <= 4.0) {
            return 70L;
        }
        if (distance <= 4.5) {
            return 100L;
        }
        if (distance <= 5.0) {
            return 200L;
        }
        return distance <= 10.0 ? 500L : 800L;
    }

    private EntityLivingBase findTarget() {
        List<EntityLivingBase> candidates = new ArrayList<>();
        double max = this.range.wo().doubleValue();
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityOtherPlayerMP) || entity == aEg.thePlayer
                    || ((EntityOtherPlayerMP) (entity)).deathTime > 0 || ((EntityOtherPlayerMP) (entity)).getHealth() <= 0.0F) {
                continue;
            }
            if (FriendManager.isFriend(((EntityOtherPlayerMP) (entity)).getName())) {
                continue;
            }
            if (this.teams.wo() && aEg.thePlayer.getTeam() != null
                    && aEg.thePlayer.getTeam() == ((EntityOtherPlayerMP) (entity)).getTeam()) {
                continue;
            }
            if (!TargetArea.shouldTarget(((EntityOtherPlayerMP) (entity)))) {
                continue;
            }
            if (aEg.thePlayer.getDistanceToEntity(((EntityOtherPlayerMP) (entity))) > max) {
                continue;
            }
            candidates.add(((EntityOtherPlayerMP) (entity)));
        }
        if (candidates.isEmpty()) {
            return null;
        }
        candidates.sort(Comparator.comparingDouble(aEg.thePlayer::getDistanceToEntity));
        return candidates.get(0);
    }

    /** 命中点：脚 + 眼高；Prediction 开启时按目标每 tick 位移做线性提前量。 */
    private net.minecraft.util.Vec3 aimPoint(EntityLivingBase target) {
        double x = target.posX;
        double y = target.posY + target.getEyeHeight();
        double z = target.posZ;
        if (this.prediction.wo()) {
            double vx = target.posX - target.lastTickPosX;
            double vy = target.posY - target.lastTickPosY;
            double vz = target.posZ - target.lastTickPosZ;
            double ticks = aEg.thePlayer.getDistanceToEntity(target);
            // 0.7 是对鸡蛋/雪球初速与阻力的经验修正
            x += vx * ticks * 0.7;
            y += vy * ticks * 0.7;
            z += vz * ticks * 0.7;
        }
        return new net.minecraft.util.Vec3(x, y, z);
    }

    private Vector2f rotationsTo(net.minecraft.util.Vec3 point) {
        double dx = point.xCoord - aEg.thePlayer.posX;
        double dy = point.yCoord - aEg.thePlayer.posY - aEg.thePlayer.getEyeHeight();
        double dz = point.zCoord - aEg.thePlayer.posZ;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
        float pitch = (float) -(Math.atan2(dy, horizontal) * 180.0 / Math.PI);
        return new Vector2f(yaw, pitch);
    }

    private int projectileSlot() {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(slot);
            if (stack != null && (stack.getItem() == Items.egg || stack.getItem() == Items.snowball)) {
                return slot;
            }
        }
        return -1;
    }

    private void throwProjectile() {
        int slot = this.projectileSlot();
        if (slot < 0) {
            return;
        }
        ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(slot);
        PacketUtil.send(new C08PacketPlayerBlockPlacement(stack));
        aEg.thePlayer.swingItem();
    }

    private void switchBack() {
        if (this.lastSlot >= 0) {
            SlotComponent.setSlot(this.lastSlot);
        }
        this.lastSlot = -1;
    }

    private void reset() {
        if (this.state != 0 || this.lastSlot != -1) {
            this.switchBack();
        }
        this.target = null;
        this.state = 0;
        this.remaining = 0;
    }

    @Override
    public void onDisable() {
        this.reset();
    }
}
