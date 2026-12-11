package com.alan.clients.module.impl.combat;

import com.alan.clients.component.impl.combat.TargetComponent;
import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.Module;
import com.alan.clients.module.impl.combat.KillAura;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.rotation.RotationUtil;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.value.impl.NumberValue;
import java.util.List;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemBow;

/**
 * BowAimbot 公用底座：拉弓时把视角锁到最近目标。
 * 直接复用 RotationUtil 的实体瞄准计算，不做弹道下坠补偿（1.8 弓下坠很小）。
 */
public abstract class BowAimbotBase extends Module {

    protected NumberValue range;
    protected NumberValue speed;

    protected BowAimbotBase(double rangeDefault, double speedDefault) {
        this.range = new NumberValue("Range", this, rangeDefault, 3.0, 32.0, 0.5);
        this.speed = new NumberValue("Speed", this, speedDefault, 1.0, 180.0, 1.0);
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        if (aEg.thePlayer.getHeldItem() == null
                || !(aEg.thePlayer.getHeldItem().getItem() instanceof ItemBow)
                || !aEg.thePlayer.isUsingItem()) {
            return;
        }

        double max = this.range.wo().doubleValue();
        EntityLivingBase target = null;
        KillAura aura = this.e(KillAura.class);
        if (aura != null && aura.jE != null && !aura.jE.isDead
                && aEg.thePlayer.getDistanceToEntity(aura.jE) <= max) {
            target = aura.jE;
        }
        if (target == null) {
            List<EntityLivingBase> candidates = TargetComponent.f(max);
            if (!candidates.isEmpty()) {
                target = candidates.get(0);
            }
        }
        if (target == null) {
            return;
        }
        Vector2f rotations = RotationUtil.calculate(target, true, max);
        RotationComponent.setRotations(rotations, this.speed.wo().doubleValue(), MovementFix.NORMAL);
    };
}
