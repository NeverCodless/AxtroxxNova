package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.play.client.C0BPacketEntityAction;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;

/**
 * MoreKB，移植自 Myau：
 * 命中后的那一 tick 重置冲刺状态 / 重发 C0B，让服务端记录一次新的击退。
 * 只在服务端确认受伤（hurtTime == 10）时动包，避免本地猜测造成的空包。
 */
@ModuleInfo(aliases = {"MoreKB"}, description = "额外击退（移植自 Myau）", category = Category.COMBAT)
public final class MoreKB extends Module {

    private static final String MODE_LEGIT = "Legit";
    private static final String MODE_LEGIT_FAST = "Legit Fast";
    private static final String MODE_LESS_PACKET = "Less Packet";
    private static final String MODE_PACKET = "Packet";
    private static final String MODE_DOUBLE_PACKET = "Double Packet";

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode(MODE_LEGIT))
            .add(new SubMode(MODE_LEGIT_FAST))
            .add(new SubMode(MODE_LESS_PACKET))
            .add(new SubMode(MODE_PACKET))
            .add(new SubMode(MODE_DOUBLE_PACKET))
            .setDefault(MODE_LEGIT);
    private final BooleanValue intelligent = new BooleanValue("Intelligent", this, false);
    private final BooleanValue onlyGround = new BooleanValue("Only Ground", this, true);

    private EntityLivingBase target;
    private int attackTicks;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (event.getLiving() != null) {
            this.target = event.getLiving();
            this.attackTicks = 0;
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        String current = this.mode.wo().getName();

        // Legit Fast：不看重做实例，只在命中后的下一 tick 把冲刺计数清零
        if (MODE_LEGIT_FAST.equals(current)) {
            if (this.target != null && ++this.attackTicks > 3) {
                // 命中后一直没移动，过几 tick 就丢弃，避免很久以后突然清零冲刺
                this.target = null;
                return;
            }
            if (this.target != null && this.isMoving()
                    && (!this.onlyGround.wo() || aEg.thePlayer.onGround)) {
                aEg.thePlayer.sprintingTicksLeft = 0;
                this.target = null;
            }
            return;
        }

        if (aEg.objectMouseOver == null
                || aEg.objectMouseOver.typeOfHit != MovingObjectPosition.MovingObjectType.ENTITY
                || !(aEg.objectMouseOver.entityHit instanceof EntityLivingBase)) {
            return;
        }
        // 服务端刚确认伤害那一 tick 动手；用 maxHurtTime 判断，不假设一定是 10
        if (((EntityLivingBase) (aEg.objectMouseOver.entityHit)).hurtTime == 0 || ((EntityLivingBase) (aEg.objectMouseOver.entityHit)).hurtTime != ((EntityLivingBase) (aEg.objectMouseOver.entityHit)).maxHurtTime) {
            return;
        }
        if (this.intelligent.wo()) {
            double dx = aEg.thePlayer.posX - ((EntityLivingBase) (aEg.objectMouseOver.entityHit)).posX;
            double dz = aEg.thePlayer.posZ - ((EntityLivingBase) (aEg.objectMouseOver.entityHit)).posZ;
            float calcYaw = (float) (Math.atan2(dz, dx) * 180.0 / Math.PI - 90.0);
            float diff = Math.abs(MathHelper.wrapAngleTo180_float(calcYaw - ((EntityLivingBase) (aEg.objectMouseOver.entityHit)).rotationYawHead));
            // 目标背对超过 120 度时，发冲刺包反而会把击退方向算歪
            if (diff > 120.0F) {
                return;
            }
        }

        switch (current) {
            case MODE_LESS_PACKET: {
                if (aEg.thePlayer.isSprinting()) {
                    aEg.thePlayer.setSprinting(false);
                }
                sendSprintAction(C0BPacketEntityAction.Action.START_SPRINTING);
                aEg.thePlayer.setSprinting(true);
            
                break;
            }
            case MODE_PACKET: {
                sendSprintAction(C0BPacketEntityAction.Action.STOP_SPRINTING);
                sendSprintAction(C0BPacketEntityAction.Action.START_SPRINTING);
                aEg.thePlayer.setSprinting(true);
            
                break;
            }
            case MODE_DOUBLE_PACKET: {
                sendSprintAction(C0BPacketEntityAction.Action.STOP_SPRINTING);
                sendSprintAction(C0BPacketEntityAction.Action.START_SPRINTING);
                sendSprintAction(C0BPacketEntityAction.Action.STOP_SPRINTING);
                sendSprintAction(C0BPacketEntityAction.Action.START_SPRINTING);
                aEg.thePlayer.setSprinting(true);
            
                break;
            }
            default: {
                if (aEg.thePlayer.isSprinting()) {
                    aEg.thePlayer.setSprinting(false);
                    aEg.thePlayer.setSprinting(true);
                }
            
                break;
            }
        }
    };

    private void sendSprintAction(C0BPacketEntityAction.Action action) {
        if (aEg.thePlayer.sendQueue != null) {
            aEg.thePlayer.sendQueue.addToSendQueue(new C0BPacketEntityAction(aEg.thePlayer, action));
        }
    }

    private boolean isMoving() {
        return aEg.thePlayer.moveForward != 0.0F || aEg.thePlayer.moveStrafing != 0.0F;
    }

    @Override
    public void onDisable() {
        this.target = null;
    }
}
