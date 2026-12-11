package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.motion.SprintEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.play.client.C0BPacketEntityAction;
import net.minecraft.util.MathHelper;

/**
 * WTap，移植自 RavenB4：
 * 攻击后进入 pending，等 Delay until reset 再重置疾跑；两次重置至少间隔 Delay between reset。
 * Silent 模式在 Sprint 事件取消本 tick 疾跑，非 Silent 直接 setSprinting(false)。
 * 可只在玩家目标、目标未受伤过久、目标背对我们时禁用。
 */
@ModuleInfo(aliases = {"WTap - RavenB4"}, description = "延迟重置疾跑（移植自 RavenB4）", category = Category.COMBAT)
public final class WTapRavenB4 extends Module {

    private final NumberValue chance = new NumberValue("Chance", this, 100.0, 0.0, 100.0, 1.0);
    private final NumberValue delayBetweenReset = new NumberValue("Delay between reset", this, 500.0, 0.0, 2000.0, 10.0);
    private final NumberValue delayUntilReset = new NumberValue("Delay until reset", this, 150.0, 0.0, 500.0, 10.0);
    private final BooleanValue disableWhileChasing = new BooleanValue("Disable while chasing", this, true);
    private final BooleanValue playersOnly = new BooleanValue("Players only", this, true);
    private final BooleanValue silent = new BooleanValue("Silent", this, true);

    private boolean pending;
    private boolean reset;
    private volatile long hitTime;
    private volatile long lastReset;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || this.pending) {
            return;
        }
        EntityLivingBase target = event.getLiving();
        if (target == null || target.deathTime != 0 || !aEg.thePlayer.isSprinting()) {
            return;
        }
        if (this.playersOnly.wo() && !(target instanceof EntityPlayer)) {
            return;
        }
        if (this.playersOnly.wo() && target.hurtTime > 0) {
            return;
        }
        if (this.disableWhileChasing.wo() && this.awayFromPlayer(target)) {
            return;
        }
        if (ThreadLocalRandom.current().nextDouble(100.0) >= this.chance.wo().doubleValue()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.lastReset < this.delayBetweenReset.wo().longValue() - 20L) {
            return;
        }
        this.hitTime = now;
        this.pending = true;
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || !this.pending) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.hitTime >= this.delayUntilReset.wo().longValue() - 20L) {
            this.pending = false;
            this.lastReset = now;
            this.reset = true;
        }
    };

    @EventLink
    public final Listener<SprintEvent> onSprint = event -> {
        if (aEg.thePlayer == null || !this.reset) {
            return;
        }
        this.reset = false;
        if (this.silent.wo()) {
            event.setCancelled();
        } else {
            aEg.thePlayer.setSprinting(false);
        }
    };

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        if (aEg.thePlayer != null && this.reset) {
            this.reset = false;
            aEg.thePlayer.setSprinting(false);
        }
    };

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (event.dq() instanceof C0BPacketEntityAction
                && ((C0BPacketEntityAction) (event.dq())).getAction() == C0BPacketEntityAction.Action.START_SPRINTING) {
            this.lastReset = System.currentTimeMillis() - 50L;
        }
    };

    private boolean awayFromPlayer(EntityLivingBase target) {
        double dx = aEg.thePlayer.posX - target.posX;
        double dz = aEg.thePlayer.posZ - target.posZ;
        if (dx * dx + dz * dz <= 1.0) {
            return false;
        }
        float yawToPlayer = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        return Math.abs(MathHelper.wrapAngleTo180_float(yawToPlayer - target.pl)) > 90.0F;
    }

    @Override
    public void onDisable() {
        this.pending = false;
        this.reset = false;
    }
}