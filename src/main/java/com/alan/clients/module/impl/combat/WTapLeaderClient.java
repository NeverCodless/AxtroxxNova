package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.potion.Potion;

/**
 * WTap，移植自 LeaderClient：
 * 发出攻击包且正在疾跑时触发，先等 Delay 个 tick，再在 Duration 个 tick 内把前进输入清零，
 * 制造疾跑重置以打出更多击退。500ms 内不重复触发。
 * 与 ghost 分类的 WTap（松疾跑键）行为不同：这个直接清 moveForward。
 */
@ModuleInfo(aliases = {"WTap - LeaderClient"}, description = "攻击后暂停前进（移植自 LeaderClient）", category = Category.COMBAT)
public final class WTapLeaderClient extends Module {

    private final NumberValue delay = new NumberValue("Delay", this, 5.5, 0.0, 10.0, 0.1);
    private final NumberValue duration = new NumberValue("Duration", this, 1.5, 1.0, 5.0, 0.1);

    private long lastTrigger;
    private volatile boolean active;
    private volatile boolean stopForward;
    private long delayTicks;
    private long durationTicks;

    private boolean canTrigger() {
        return !(aEg.thePlayer.movementInput.moveForward < 0.8F)
                && !aEg.thePlayer.isCollidedHorizontally
                && (!(aEg.thePlayer.getFoodStats().getFoodLevel() <= 6) || aEg.thePlayer.capabilities.allowFlying)
                && (aEg.thePlayer.isSprinting()
                || !aEg.thePlayer.isUsingItem() && !aEg.thePlayer.isPotionActive(Potion.blindness) && aEg.gameSettings.cgG.isKeyDown());
    }

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (aEg.thePlayer == null || event.isCancelled()) {
            return;
        }
        if (event.dq() instanceof C02PacketUseEntity
                && ((C02PacketUseEntity) (event.dq())).getAction() == C02PacketUseEntity.Action.ATTACK
                && !this.active
                && System.currentTimeMillis() - this.lastTrigger >= 500L
                && aEg.thePlayer.isSprinting()) {
            this.lastTrigger = System.currentTimeMillis();
            // 触发状态在主线程消费，避免和 PreMotion 的 tick 递减竞争
            MainThreadUtil.run(() -> {
                if (!this.isEnabled() || this.active) {
                    return;
                }
                this.active = true;
                this.stopForward = false;
                this.delayTicks += (long)(50.0F * this.delay.wo().floatValue());
                this.durationTicks += (long)(50.0F * this.duration.wo().floatValue());
            });
        }
    };

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || !this.active) {
            return;
        }
        if (!this.stopForward && !this.canTrigger()) {
            this.active = false;
            this.delayTicks = 0L;
            this.durationTicks = 0L;
            return;
        }
        if (this.delayTicks > 0L) {
            this.delayTicks -= 50L;
            return;
        }
        if (this.durationTicks > 0L) {
            this.durationTicks -= 50L;
            this.stopForward = true;
            aEg.thePlayer.movementInput.moveForward = 0.0F;
        }
        if (this.durationTicks <= 0L) {
            this.active = false;
        }
    };

    @Override
    public void onDisable() {
        this.active = false;
        this.stopForward = false;
        this.delayTicks = 0L;
        this.durationTicks = 0L;
    }
}