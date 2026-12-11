package com.alan.clients.module.impl.combat;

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
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemBow;
import net.minecraft.util.MathHelper;

/**
 * BowAimBot，移植自 MoonLight：
 * 仅在手持弓且拉弓时生效，按 Predict Size 用目标速度外推落点（与底座 BowAimbot 的纯实体瞄准不同），
 * 带 FOV 限制与 Silent/Strict 移动修正。源的贝塞尔/弹性平滑参数族简化为单一转速。
 */
@ModuleInfo(aliases = {"BowAimBot - MoonLight"}, description = "弓箭自瞄（移植自 MoonLight）", category = Category.COMBAT)
public final class BowAimBotMoonLight extends Module {

    private final NumberValue fov = new NumberValue("FOV", this, 180.0, 1.0, 180.0, 1.0);
    private final NumberValue range = new NumberValue("Range", this, 30.0, 3.0, 200.0, 1.0);
    private final NumberValue predictSize = new NumberValue("Predict Size", this, 2.0, 0.1, 5.0, 0.1);
    private final NumberValue rotationSpeed = new NumberValue("Rotation Speed", this, 90.0, 1.0, 180.0, 1.0);
    private final BooleanValue moveFix = new BooleanValue("Move Fix", this, true);
    private final ModeValue moveFixMode = new ModeValue("Move Fix Mode", this)
            .add(new SubMode("Silent")).add(new SubMode("Strict")).setDefault("Silent");

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null
                || aEg.thePlayer.getHeldItem() == null
                || !(aEg.thePlayer.getHeldItem().getItem() instanceof ItemBow)
                || !aEg.thePlayer.isUsingItem()) {
            return;
        }
        double max = this.range.wo().doubleValue();
        EntityOtherPlayerMP target = null;
        double best = Double.MAX_VALUE;
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityOtherPlayerMP) || ((EntityOtherPlayerMP) (entity)).isDead
                    || FriendManager.isFriend(((EntityOtherPlayerMP) (entity)).getName())) {
                continue;
            }
            double distance = aEg.thePlayer.getDistanceToEntity(((EntityOtherPlayerMP) (entity)));
            if (distance <= max && distance < best) {
                best = distance;
                target = ((EntityOtherPlayerMP) (entity));
            }
        }
        if (target == null) {
            return;
        }
        double predict = this.predictSize.wo().doubleValue();
        double dx = target.posX + target.motionX * predict - aEg.thePlayer.posX;
        double dy = target.posY + target.getEyeHeight() + target.motionY * predict
                - (aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight());
        double dz = target.posZ + target.motionZ * predict - aEg.thePlayer.posZ;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        float pitch = (float)-Math.toDegrees(Math.atan2(dy, horizontal));
        float yawDiff = MathHelper.wrapAngleTo180_float(yaw - aEg.thePlayer.pl);
        float pitchDiff = pitch - aEg.thePlayer.rotationPitch;
        double fovLimit = this.fov.wo().doubleValue();
        if (fovLimit < 180.0 && Math.sqrt(yawDiff * yawDiff + pitchDiff * pitchDiff) > fovLimit) {
            return;
        }
        MovementFix fix = MovementFix.OFF;
        if (this.moveFix.wo()) {
            fix = "Strict".equals(this.moveFixMode.wo().getName()) ? MovementFix.TRADITIONAL : MovementFix.NORMAL;
        }
        RotationComponent.setRotations(new Vector2f(yaw, pitch), this.rotationSpeed.wo().doubleValue(), fix);
    };
}