package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

/**
 * TPAura，移植自 Augustus：
 * 按 APS 找范围内低 hurtTime 目标，沿直线以 MaxTeleportDistance 为步长发 C04 位置包接近，
 * 进入攻击距离后发 C02 攻击，再沿原路返回。Fly 允许穿空气路径，Legit 用客户端 setPosition 近似。
 * Augustus 的 AStar 寻路/碰撞六射线/调试线未复刻，这里是直线步进版。
 */
@ModuleInfo(aliases = {"TPAura - Augustus"}, description = "传送接近攻击（移植自 Augustus）", category = Category.COMBAT)
public final class TPAuraAugustus extends Module {

    private final NumberValue maxDistance = new NumberValue("Max Distance", this, 50.0, 3.0, 150.0, 1.0);
    private final NumberValue maxTeleportDistance = new NumberValue("Max Teleport Distance", this, 5.0, 2.0, 9.0, 1.0);
    private final NumberValue attacksPerSecond = new NumberValue("Attacks Per Second", this, 2.0, 1.0, 20.0, 1.0);
    private final NumberValue maxTargets = new NumberValue("Max Targets", this, 1.0, 1.0, 10.0, 1.0);
    private final NumberValue minHurtTime = new NumberValue("Min Hurt Time", this, 3.0, 0.0, 10.0, 1.0);
    private final BooleanValue noSwing = new BooleanValue("No Swing", this, false);
    private final BooleanValue fly = new BooleanValue("Fly", this, true);
    private final BooleanValue legit = new BooleanValue("Legit", this, false);
    private final BooleanValue groundSpoof = new BooleanValue("Ground Spoof", this, false);
    private final BooleanValue targetPlayers = new BooleanValue("Target Players", this, true);
    private final BooleanValue targetMobs = new BooleanValue("Target Mobs", this, true);
    private final BooleanValue targetAnimals = new BooleanValue("Target Animals", this, false);

    private long lastAttack;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                || System.currentTimeMillis() - this.lastAttack < 1000.0 / this.attacksPerSecond.wo().doubleValue()) {
            return;
        }
        List<EntityLivingBase> targets = new ArrayList<>();
        double maxSq = this.maxDistance.wo().doubleValue() * this.maxDistance.wo().doubleValue();
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || ((EntityLivingBase) (entity)) == aEg.thePlayer || ((EntityLivingBase) (entity)).isDead
                    || ((EntityLivingBase) (entity)).hurtTime > this.minHurtTime.wo().intValue()
                    || ((EntityLivingBase) (entity)).getDistanceSqToEntity(aEg.thePlayer) > maxSq || !this.validType(((EntityLivingBase) (entity)))) {
                continue;
            }
            targets.add(((EntityLivingBase) (entity)));
        }
        targets.sort((a, b) -> Double.compare(a.getDistanceSqToEntity(aEg.thePlayer), b.getDistanceSqToEntity(aEg.thePlayer)));
        if (targets.isEmpty()) {
            return;
        }
        this.lastAttack = System.currentTimeMillis();
        int count = Math.min(targets.size(), this.maxTargets.wo().intValue());
        for (int i = 0; i < count; i++) {
            this.teleportAttack(targets.get(i));
        }
    };

    private boolean validType(EntityLivingBase living) {
        if (living instanceof net.minecraft.entity.player.EntityPlayer) {
            if (!this.targetPlayers.wo()) {
                return false;
            }
            // 与其它瞄准模块一致：跳过好友、队友、机器人，避免瞬移打自己人
            if (com.alan.clients.util.social.FriendManager.isFriend(living.getName())
                    || com.alan.clients.util.player.PlayerUtil.sameTeam(living)
                    || com.alan.clients.module.impl.combat.TeamsAugustus.isTeammate(living)) {
                return false;
            }
            if (com.alan.clients.Client.a != null && com.alan.clients.Client.a.getBotManager().a(living)) {
                return false;
            }
            if (com.alan.clients.module.impl.combat.AntiBotAugustus.isBot(living)) {
                return false;
            }
            return true;
        }
        return living instanceof EntityMob && this.targetMobs.wo()
                || living instanceof EntityAnimal && this.targetAnimals.wo();
    }

    private void teleportAttack(EntityLivingBase target) {
        Vec3 origin = new Vec3(aEg.thePlayer.posX, aEg.thePlayer.posY, aEg.thePlayer.posZ);
        Vec3 current = origin;
        List<Vec3> path = new ArrayList<>();
        double step = this.maxTeleportDistance.wo().doubleValue();
        for (int i = 0; i < 100 && current.distanceTo(new Vec3(target.posX, target.posY, target.posZ)) > 3.0; i++) {
            double dx = target.posX - current.xCoord;
            double dy = target.posY - current.yCoord;
            double dz = target.posZ - current.zCoord;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (distance <= step) {
                current = new Vec3(target.posX, target.posY, target.posZ);
            } else {
                current = current.addVector(dx / distance * step, dy / distance * step, dz / distance * step);
            }
            if (!this.fly.wo() && this.blocked(current, origin)) {
                break;
            }
            path.add(current);
            this.moveTo(current);
        }
        if (aEg.thePlayer.getDistanceToEntity(target) <= 4.5) {
            if (!this.noSwing.wo()) {
                aEg.thePlayer.swingItem();
            }
            PacketUtil.sendNoEvent(new C02PacketUseEntity(target, C02PacketUseEntity.Action.ATTACK));
        }
        for (int i = path.size() - 1; i >= 0; i--) {
            this.moveTo(path.get(i));
        }
        this.moveTo(origin);
    }

    private boolean blocked(Vec3 next, Vec3 origin) {
        Vec3 from = origin.addVector(0.0, aEg.thePlayer.getEyeHeight(), 0.0);
        Vec3 to = next.addVector(0.0, aEg.thePlayer.getEyeHeight(), 0.0);
        MovingObjectPosition hit = aEg.theWorld.rayTraceBlocks(from, to, false, false, false);
        return hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK;
    }

    private void moveTo(Vec3 pos) {
        boolean onGround = this.groundSpoof.wo()
                || !aEg.theWorld.isAirBlock(new BlockPos(pos.xCoord, pos.yCoord - 0.1, pos.zCoord));
        if (this.legit.wo()) {
            aEg.thePlayer.setPosition(pos.xCoord, pos.yCoord, pos.zCoord);
            aEg.thePlayer.onGround = onGround;
        } else {
            PacketUtil.sendNoEvent(new C03PacketPlayer.C04PacketPlayerPosition(pos.xCoord, pos.yCoord, pos.zCoord, onGround));
        }
    }
}