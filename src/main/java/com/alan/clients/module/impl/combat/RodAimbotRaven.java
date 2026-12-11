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
import com.alan.clients.util.rotation.RotationUtil;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.util.vector.Vector3d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import org.lwjgl.input.Mouse;

/**
 * RodAimbot，移植自 Raven：
 * 手持鱼竿右键时自动转向范围内最近的敌人并把钩子甩出去。
 * 旋转通过 RotationComponent 静默发送，下一 tick 再发包，避免朝向晚一帧。
 */
@ModuleInfo(aliases = {"RodAimbot - Raven"}, description = "鱼竿自动瞄准（移植自 Raven）", category = Category.COMBAT)
public final class RodAimbotRaven extends Module {

    private final NumberValue fov = new NumberValue("FOV", this, 180.0, 30.0, 360.0, 4.0);
    private final NumberValue predictedTicks = new NumberValue("Predicted Ticks", this, 5.0, 0.0, 20.0, 1.0);
    private final NumberValue distance = new NumberValue("Distance", this, 6.0, 3.0, 30.0, 0.5);
    private final BooleanValue aimInvis = new BooleanValue("Aim Invis", this, false);

    private boolean rightDown;
    private boolean pendingCast;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        // 上一 tick 已经把旋转发给服务端，这一 tick 才真正甩竿
        if (this.pendingCast) {
            this.pendingCast = false;
            ItemStack held = aEg.thePlayer.getHeldItem();
            if (held != null && held.getItem() == Items.fishing_rod && aEg.thePlayer.fishEntity == null) {
                aEg.playerController.sendUseItem(aEg.thePlayer, aEg.theWorld, held);
            }
            return;
        }

        boolean down = Mouse.isButtonDown(1);
        if (!down) {
            this.rightDown = false;
            return;
        }
        if (this.rightDown) {
            return;
        }
        this.rightDown = true;

        ItemStack held = aEg.thePlayer.getHeldItem();
        if (held == null || held.getItem() != Items.fishing_rod || aEg.thePlayer.fishEntity != null) {
            return;
        }
        EntityPlayer target = this.findTarget();
        if (target == null) {
            return;
        }
        Vector3d eyes = new Vector3d(aEg.thePlayer.posX,
                aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight(), aEg.thePlayer.posZ);
        double ticks = this.predictedTicks.wo().doubleValue();
        Vector3d aim = new Vector3d(
                target.posX + (target.posX - target.lastTickPosX) * ticks,
                target.posY + target.height / 2.0 + (target.posY - target.lastTickPosY) * ticks,
                target.posZ + (target.posZ - target.lastTickPosZ) * ticks);
        Vector2f rotations = RotationUtil.c(eyes, aim);
        RotationComponent.setRotations(rotations, 360.0, MovementFix.NORMAL);
        this.pendingCast = true;
    };

    private EntityPlayer findTarget() {
        double max = this.distance.wo().doubleValue();
        double maxSq = max * max;
        double halfFov = this.fov.wo().doubleValue() / 2.0;
        EntityPlayer best = null;
        double bestSq = maxSq;
        for (EntityPlayer player : aEg.theWorld.playerEntities) {
            if (player == aEg.thePlayer || player.isDead || player.deathTime != 0
                    || (!this.aimInvis.wo() && player.isInvisible())
                    || Client.a.getBotManager().a(player)) {
                continue;
            }
            double dx = player.posX - aEg.thePlayer.posX;
            double dz = player.posZ - aEg.thePlayer.posZ;
            double distSq = dx * dx + dz * dz;
            if (distSq > bestSq) {
                continue;
            }
            if (halfFov < 180.0) {
                float yawTo = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
                float diff = MathHelper.wrapAngleTo180_float(yawTo - aEg.thePlayer.pl);
                if (Math.abs(diff) > halfFov) {
                    continue;
                }
            }
            best = player;
            bestSq = distSq;
        }
        return best;
    }

    @Override
    public void onEnable() {
        this.rightDown = false;
        this.pendingCast = false;
    }

    @Override
    public void onDisable() {
        this.rightDown = false;
        this.pendingCast = false;
    }
}
