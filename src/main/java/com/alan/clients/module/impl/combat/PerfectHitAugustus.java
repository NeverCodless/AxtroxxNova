package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.util.math.MathUtil;
import com.alan.clients.value.impl.BoundsNumberValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.util.MovingObjectPosition;

/**
 * PerfectHit，移植自 Augustus：
 * 在你已命中目标之后的 maxDelay 窗口内，趁目标受击硬直（hurtTime<=1）即将结束的瞬间按 CPS 补点击，
 * 提高连击命中率。它是“补刀”，不是独立自动点击器——没有上一次命中就不会自己起手，
 * 避免对着目标空放。Force 打开时无视硬直窗口直接补点击。
 */
@ModuleInfo(aliases = {"PerfectHit - Augustus"}, description = "目标硬直结束时补点击（移植自 Augustus）", category = Category.COMBAT)
public final class PerfectHitAugustus extends Module {

    private final BoundsNumberValue cps = new BoundsNumberValue("CPS", this, 20.0, 20.0, 0.0, 20.0, 1.0);
    private final NumberValue maxDelay = new NumberValue("Max Delay Since Last Hit", this, 300.0, 100.0, 1000.0, 50.0);
    private final BooleanValue force = new BooleanValue("Force Perfect Hit Clicks", this, false);
    private final BoundsNumberValue dcps = new BoundsNumberValue("DCPS", this, 0.0, 0.0, 0.0, 20.0, 1.0);
    private final BoundsNumberValue cpsRecalculateDelay = new BoundsNumberValue("CPS Recalculate Delay", this, 3.0, 8.0, 0.0, 60.0, 1.0);

    private volatile long lastAttack;
    private long lastRecalculate;
    private int currentCps;
    private int currentDcps;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> this.lastAttack = System.currentTimeMillis();

    // 普通左键/其它 auto-clicker 不一定触发 AttackEvent，直接盯攻击包更可靠
    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (event.dq() instanceof C02PacketUseEntity
                && ((C02PacketUseEntity) event.dq()).getAction() == C02PacketUseEntity.Action.ATTACK) {
            this.lastAttack = System.currentTimeMillis();
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        if (aEg.thePlayer.isUsingItem()) {
            return;
        }
        MovingObjectPosition hit = aEg.objectMouseOver;
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.ENTITY
                || !(hit.entityHit instanceof EntityLivingBase)) {
            return;
        }
        EntityLivingBase target = (EntityLivingBase) hit.entityHit;
        if (target == aEg.thePlayer || target.isDead) {
            return;
        }
        long now = System.currentTimeMillis();
        // 只在上一击 maxDelay 窗口内补刀，没有命中就不自己起手
        if (now - this.lastAttack > this.maxDelay.wo().longValue()) {
            return;
        }
        if (!this.force.wo() && target.hurtTime > 1) {
            return;
        }
        // 参考实现：每过一段随机时间重算一次点击节奏（CPS/Delays 均取随机区间，避免固定节奏被反作弊识别）
        if (now - this.lastRecalculate >= (long) (this.cpsRecalculateDelay.wv().intValue() * 50L)) {
            this.lastRecalculate = now;
            // 注意：wv() 本身已是 [wo(),wA()] 的随机值，若再当下界传入 MathUtil.l 会双重随机并把区间压成 [rand,上界]；这里取 wo() 作下界
            this.currentCps = (int) MathUtil.l(this.cps.wo().intValue(), this.cps.wA().intValue());
            this.currentDcps = (int) MathUtil.l(this.dcps.wo().intValue(), this.dcps.wA().intValue());
        }
        int effectiveCps = this.currentCps;
        if (effectiveCps <= 0) {
            return;
        }
        if (now - this.lastAttack < (long) (1000.0 / effectiveCps) + this.currentDcps) {
            return;
        }
        this.lastAttack = now;
        aEg.playerController.attackEntity(aEg.thePlayer, target);
        aEg.thePlayer.swingItem();
    };

    @Override
    public void onEnable() {
        this.currentCps = this.cps.wv().intValue();
        this.currentDcps = 0;
        this.lastRecalculate = System.currentTimeMillis();
    }
}
