package com.alan.clients.module.impl.combat;

import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.player.PlayerUtil;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityFireball;

/**
 * AntiFireball 公用底座：自动转向并打掉飞向自己的火球。
 * 只处理 EntityFireball（大火球/小火球/恶魂火球都继承它）。
 */
public abstract class AntiFireballBase extends Module {

    protected NumberValue range;

    protected AntiFireballBase(double rangeDefault) {
        this.range = new NumberValue("Range", this, rangeDefault, 2.0, 8.0, 0.1);
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityFireball) || ((EntityFireball) (entity)).isDead) {
                continue;
            }
            double distance = PlayerUtil.v(((EntityFireball) (entity)));
            if (distance > this.range.wo().doubleValue()) {
                continue;
            }
            double dx = ((EntityFireball) (entity)).posX - aEg.thePlayer.posX;
            double dy = ((EntityFireball) (entity)).posY + ((EntityFireball) (entity)).height / 2.0
                    - (aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight());
            double dz = ((EntityFireball) (entity)).posZ - aEg.thePlayer.posZ;
            float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
            RotationComponent.setRotations(new Vector2f(yaw, pitch), 25.0, MovementFix.NORMAL);

            if (distance <= 3.2) {
                aEg.playerController.attackEntity(aEg.thePlayer, ((EntityFireball) (entity)));
                aEg.thePlayer.swingItem();
            }
            return;
        }
    };
}
