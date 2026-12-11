package com.alan.clients.module.impl.combat;

import com.alan.clients.Client;
import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemBow;

/**
 * BowAura，移植自 NightX：
 * 拉弓时自动把准星压到最近的敌人身上，按箭矢弹道算出仰角。
 * 原版只做瞄准，不自动放箭。
 */
@ModuleInfo(aliases = {"BowAura"}, description = "自动瞄准弓箭（移植自 NightX）", category = Category.COMBAT)
public final class BowAura extends Module {

    private final NumberValue range = new NumberValue("Range", this, 30.0, 3.0, 80.0, 1.0);
    private final NumberValue speed = new NumberValue("Speed", this, 10.0, 1.0, 180.0, 1.0);
    private final BooleanValue throughWalls = new BooleanValue("Through Walls", this, false);
    private final BooleanValue teams = new BooleanValue("Teams", this, true);
    private final BooleanValue botCheck = new BooleanValue("Bot Check", this, true);

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        // 只有正在拉弓时才接管视角
        if (!(aEg.thePlayer.isUsingItem() && aEg.thePlayer.getHeldItem() != null
                && aEg.thePlayer.getHeldItem().getItem() instanceof ItemBow)) {
            return;
        }
        EntityLivingBase target = this.findTarget();
        if (target == null) {
            return;
        }
        Vector2f rotations = this.ballisticRotations(target);
        RotationComponent.setRotations(rotations, this.speed.wo().doubleValue(), MovementFix.NORMAL);
    };

    private EntityLivingBase findTarget() {
        double max = this.range.wo().doubleValue();
        EntityLivingBase best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || ((EntityLivingBase) (entity)) == aEg.thePlayer
                    || ((EntityLivingBase) (entity)).isDead || ((EntityLivingBase) (entity)).getHealth() <= 0.0F) {
                continue;
            }
            if (FriendManager.isFriend(((EntityLivingBase) (entity)).getName())) {
                continue;
            }
            double distance = aEg.thePlayer.getDistanceToEntity(((EntityLivingBase) (entity)));
            if (distance > max || distance >= bestDistance) {
                continue;
            }
            if (this.teams.wo() && aEg.thePlayer.getTeam() != null && aEg.thePlayer.getTeam() == ((EntityLivingBase) (entity)).getTeam()) {
                continue;
            }
            if (this.botCheck.wo() && Client.a.getBotManager().a(((EntityLivingBase) (entity)))) {
                continue;
            }
            if (!this.throughWalls.wo() && !aEg.thePlayer.canEntityBeSeen(((EntityLivingBase) (entity)))) {
                continue;
            }
            best = ((EntityLivingBase) (entity));
            bestDistance = distance;
        }
        return best;
    }

    /** 箭矢初速 3.0、重力 0.05，解出命中所需仰角；无解时退化为直瞄。 */
    private Vector2f ballisticRotations(EntityLivingBase target) {
        double eyeX = aEg.thePlayer.posX;
        double eyeY = aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight();
        double eyeZ = aEg.thePlayer.posZ;
        double dx = target.posX - eyeX;
        double dz = target.posZ - eyeZ;
        double dy = (target.posY + target.height * 0.5) - eyeY;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);

        if (horizontal < 0.001) {
            return new Vector2f(yaw, -90.0F);
        }
        double v = 3.0;
        double g = 0.05;
        double v2 = v * v;
        double root = v2 * v2 - g * (g * horizontal * horizontal + 2.0 * dy * v2);
        if (root < 0.0) {
            // 距离/高度差超出射程，直瞄即可
            float direct = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
            return new Vector2f(yaw, direct);
        }
        float pitch = (float) -Math.toDegrees(Math.atan((v2 - Math.sqrt(root)) / (g * horizontal)));
        return new Vector2f(yaw, pitch);
    }
}
