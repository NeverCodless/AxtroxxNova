package com.alan.clients.module.impl.combat;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.other.TeamsExhibition;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

/**
 * Piercing，移植自 Slinky C++：
 * 每 tick 收集视线方向所有实体命中，按距离排序；可穿过好友/队友/机器人/非玩家，
 * 两个敌人按 hurtTime 或 health 选择，平局用 age+id 哈希。Blocks 可穿方块选实体。
 * 源引擎的“第一/第二实体”钩子在这里用objectMouseOver重选近似。
 */
@ModuleInfo(aliases = {"Piercing - Slinky"}, description = "穿透选实体（移植自 Slinky）", category = Category.COMBAT)
public final class PiercingSlinky extends Module {

    private static final class Hit {
        private final EntityLivingBase entity;
        private final Vec3 vec;
        private final double distance;

        private Hit(EntityLivingBase entity, Vec3 vec, double distance) {
            this.entity = entity;
            this.vec = vec;
            this.distance = distance;
        }

        public EntityLivingBase entity() {
            return this.entity;
        }

        public Vec3 vec() {
            return this.vec;
        }

        public double distance() {
            return this.distance;
        }

    

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof Hit)) return false;
            Hit that = (Hit) other;
            return java.util.Objects.equals(this.entity, that.entity) && java.util.Objects.equals(this.vec, that.vec) && this.distance == that.distance;
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(entity, vec, distance);
        }

        @Override
        public String toString() {
            return "Hit[" + "entity=" + this.entity + ", " + "vec=" + this.vec + ", " + "distance=" + this.distance + "]";
        }
    }

    private final BooleanValue requireInsideBB = new BooleanValue("Require inside BB", this, false);
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, true);
    private final BooleanValue nonPlayers = new BooleanValue("Non players", this, true);
    private final BooleanValue friendlies = new BooleanValue("Friendlies", this, true);
    private final BooleanValue bots = new BooleanValue("Bots", this, true);
    private final BooleanValue enemies = new BooleanValue("Enemies", this, true);
    private final ModeValue sortBy = new ModeValue("Sort by", this)
            .add(new SubMode("Hurt Time")).add(new SubMode("Health")).setDefault("Hurt Time");
    private final BooleanValue blocks = new BooleanValue("Blocks", this, false);

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        if (this.requireWeapon.wo()) {
            net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
            if (held == null || !(held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe)) {
                return;
            }
        }
        List<Hit> hits = this.rayTraceEntities();
        if (hits.isEmpty()) {
            return;
        }
        Hit first = hits.get(0);
        if (this.requireInsideBB.wo() && !first.entity.getEntityBoundingBox().isVecInside(aEg.thePlayer.getPositionEyes(1.0F))) {
            return;
        }
        Hit chosen = first;
        if (hits.size() > 1) {
            Hit second = hits.get(1);
            if (!(second.entity instanceof EntityOtherPlayerMP)) {
                if (this.nonPlayers.wo()) {
                    chosen = second;
                }
            } else if (this.friendlies.wo() && (FriendManager.isFriend(second.entity.getName()) || TeamsExhibition.isSameTeam(second.entity))
                    || this.bots.wo() && Client.a.getBotManager().a(second.entity)) {
                chosen = second;
            } else if (!(first.entity instanceof EntityOtherPlayerMP)) {
                chosen = first;
            } else if (this.enemies.wo()) {
                chosen = this.chooseEnemy(first, second);
            }
        }
        if (!this.blocks.wo()) {
            MovingObjectPosition block = aEg.theWorld.rayTraceBlocks(aEg.thePlayer.getPositionEyes(1.0F), chosen.vec(), false, false, false);
            if (block != null && block.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK
                    && aEg.thePlayer.getPositionEyes(1.0F).distanceTo(block.hitVec) < chosen.distance()) {
                return;
            }
        }
        aEg.objectMouseOver = new MovingObjectPosition(chosen.entity(), chosen.vec());
        aEg.pointedEntity = chosen.entity();
    };

    private List<Hit> rayTraceEntities() {
        Vec3 eyes = aEg.thePlayer.getPositionEyes(1.0F);
        // 直接用 MC 的 Entity#getLook 公式：lookX=-sin(yaw)cos(pitch)，lookY=-sin(pitch)，lookZ=cos(yaw)cos(pitch)。
        // 之前用 -yaw-180 推导，X/Y 都对但 Z 符号反，射线会落到沿 Z 轴的镜像方向。
        float yaw = (float)Math.toRadians(aEg.thePlayer.pl);
        float pitch = (float)Math.toRadians(aEg.thePlayer.rotationPitch);
        float cosPitch = MathHelper.cos(pitch);
        Vec3 look = new Vec3(-MathHelper.sin(yaw) * cosPitch, -MathHelper.sin(pitch), MathHelper.cos(yaw) * cosPitch);
        double reach = this.blocks.wo() ? 4.5 : 3.0;
        Vec3 end = eyes.addVector(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach);
        AxisAlignedBB scan = aEg.thePlayer.getEntityBoundingBox().addCoord(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach)
                .expand(1.0, 1.0, 1.0);
        List<Hit> hits = new ArrayList<>();
        for (Entity entity : aEg.theWorld.getEntitiesWithinAABBExcludingEntity(aEg.thePlayer, scan)) {
            if (!(entity instanceof EntityLivingBase) || !entity.canBeCollidedWith() || ((EntityLivingBase) (entity)).isDead) {
                continue;
            }
            float border = ((EntityLivingBase) (entity)).getCollisionBorderSize();
            AxisAlignedBB box = ((EntityLivingBase) (entity)).getEntityBoundingBox().expand(border, border, border);
            MovingObjectPosition hit = box.calculateIntercept(eyes, end);
            if (hit != null) {
                hits.add(new Hit(((EntityLivingBase) (entity)), hit.hitVec, eyes.distanceTo(hit.hitVec)));
            }
        }
        hits.sort(Comparator.comparingDouble(Hit::distance));
        return hits;
    }

    private Hit chooseEnemy(Hit first, Hit second) {
        if ("Health".equals(this.sortBy.wo().getName())) {
            if (second.entity().getHealth() > first.entity().getHealth()) {
                return second;
            }
            if (first.entity().getHealth() > second.entity().getHealth()) {
                return first;
            }
        } else {
            if (second.entity().hurtTime > first.entity().hurtTime) {
                return second;
            }
            if (first.entity().hurtTime > second.entity().hurtTime) {
                return first;
            }
        }
        int firstHash = mix(first.entity().ticksExisted + first.entity().getEntityId());
        int secondHash = mix(second.entity().ticksExisted + second.entity().getEntityId());
        return secondHash <= firstHash ? second : first;
    }

    private int mix(int value) {
        value = (value ^ value >>> 16) * 0x45d9f3b;
        value = (value ^ value >>> 16) * 0x45d9f3b;
        return value ^ value >>> 16;
    }
}