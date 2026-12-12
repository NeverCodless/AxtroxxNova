package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.input.MoveInputEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C02PacketUseEntity.Action;
import net.minecraft.potion.Potion;

/**
 * WTap，移植自 Myau：
 * 攻击后先等待 delay 个 tick，再把前进输入清零持续 duration 个 tick，以重置疾跑；
 * 触发条件与 Myau 一致（饥饿 >6、未撞墙、按住疾跑键等），每次攻击至少间隔 500ms。
 *
 * 注意：PacketSendEvent 由 Netty 线程触发，Module 可变状态（active/stopForward/delayTicks/durationTicks/lastAttack）
 * 不能跨线程直接读写 —— 全部通过 MainThreadUtil.run 排队到主线程，MoveInputEvent 是主线程事件，安全读写。
 */
@ModuleInfo(aliases = {"WTap - Myau"}, description = "攻击后短暂停前进以重置疾跑（移植自 Myau）", category = Category.COMBAT)
public final class WtapMyau extends Module {

    private static final long MIN_ATTACK_GAP_MS = 500L;

    private final NumberValue delay = new NumberValue("Delay", this, 5.5, 0.0, 10.0, 0.1);
    private final NumberValue duration = new NumberValue("Duration", this, 1.5, 1.0, 5.0, 0.1);

    private volatile boolean active;
    private volatile boolean stopForward;
    private long delayTicks;
    private long durationTicks;
    private long lastAttack;

    @EventLink
    public final Listener<MoveInputEvent> onMoveInput = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || !this.active) {
            return;
        }
        if (!this.stopForward && !this.canTrigger(event.getForward())) {
            this.active = false;
            this.delayTicks = 0L;
            this.durationTicks = 0L;
        } else if (this.delayTicks > 0L) {
            this.delayTicks -= 50L;
            if (this.delayTicks < 0L) {
                this.delayTicks = 0L;
            }
        } else {
            if (this.durationTicks > 0L) {
                this.durationTicks -= 50L;
                this.stopForward = true;
                event.setForward(0.0F);
            }
            if (this.durationTicks <= 0L) {
                this.active = false;
            }
        }
    };

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (aEg.thePlayer == null || event.isCancelled()) {
            return;
        }
        if (!(event.dq() instanceof C02PacketUseEntity)) {
            return;
        }
        C02PacketUseEntity packet = (C02PacketUseEntity) event.dq();
        if (packet.getAction() != Action.ATTACK || !aEg.thePlayer.isSprinting()) {
            return;
        }
        // Netty 线程只能做只读判断 + 抓标量，所有模块可变字段写回主线程
        final int entityId = aEg.thePlayer.getEntityId();
        final long now = System.currentTimeMillis();
        final boolean currentlyActive = this.active;
        final long gap = now - this.lastAttack;
        MainThreadUtil.run(() -> {
            // 主线程二次确认：玩家还活着、没被切换、当前未激活、时间窗口允许
            if (aEg.thePlayer == null || aEg.thePlayer.getEntityId() != entityId) {
                return;
            }
            if (currentlyActive || gap < MIN_ATTACK_GAP_MS) {
                return;
            }
            this.lastAttack = now;
            this.active = true;
            this.stopForward = false;
            this.delayTicks += (long) (50.0F * WtapMyau.this.delay.wo().floatValue());
            this.durationTicks += (long) (50.0F * WtapMyau.this.duration.wo().floatValue());
        });
    };

    private boolean canTrigger(float forward) {
        EntityPlayer player = aEg.thePlayer;
        return !(forward < 0.8F)
                && !player.isCollidedHorizontally
                && (!((float) player.getFoodStats().getFoodLevel() <= 6.0F) || player.capabilities.allowFlying)
                && (player.isSprinting()
                || (!player.isUsingItem() && !player.isPotionActive(Potion.blindness)
                && aEg.gameSettings.cgG.isKeyDown()));
    }

    @Override
    public void onDisable() {
        this.active = false;
        this.stopForward = false;
        this.delayTicks = 0L;
        this.durationTicks = 0L;
    }
}
