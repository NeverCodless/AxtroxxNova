package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import com.alan.clients.util.MainThreadUtil;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S27PacketExplosion;

/**
 * 移植自 Slinky（src/logic/combat/velocity.cpp）。
 * 四种模式：
 *  reduce  - 按 reduce_amount 缩放横向击退（可延迟 reduce_delay tick）
 *  jump    - 被击退瞬间起跳抵消
 *  hit     - 保留 60% 自身动量
 *  delayed - 忽略击退，保留上一 tick 动量
 */
@ModuleInfo(aliases = {"Velocity - Slinky"}, description = "Slinky 风格 Velocity（Reduce/Jump/Hit/Delayed）", category = Category.COMBAT)
public final class VelocitySlinky extends Module {

    private final ModeValue mode = new ModeValue("mode", this)
            .add(new SubMode("reduce")).add(new SubMode("jump"))
            .add(new SubMode("hit")).add(new SubMode("delayed")).setDefault("reduce");
    private final NumberValue reduceAmount = new NumberValue("reduce_amount", this, 60.0, 0.0, 100.0, 1.0);
    private final NumberValue reduceDelay = new NumberValue("reduce_delay", this, 0.0, 0.0, 5.0, 1.0);
    private final NumberValue chance = new NumberValue("chance", this, 100.0, 0.0, 100.0, 1.0);

    private int pendingTicks;
    private S12PacketEntityVelocity pending;

    @EventLink
    public final Listener<PacketReceiveEvent> onReceive = event -> {
        if (aEg.thePlayer == null || event.isCancelled()) {
            return;
        }
        Packet<?> packet = event.getPacket();
        if (packet instanceof S27PacketExplosion) {
            return;
        }
        if (!(packet instanceof S12PacketEntityVelocity)) {
            return;
        }
        if (((S12PacketEntityVelocity) (packet)).getEntityID() != aEg.thePlayer.getEntityId()) {
            return;
        }
        if (ThreadLocalRandom.current().nextDouble(100.0) >= this.chance.wo().doubleValue()) {
            return;
        }

        String current = this.mode.wo().getName();
        switch (current) {
            // 收包在 Netty 线程：先取消，写 motion 回主线程做，避免跨线程改玩家状态
            case "jump":
                event.setCancelled();
                MainThreadUtil.run(() -> {
                    if (aEg.thePlayer != null) {
                        aEg.thePlayer.motionY = 0.42;
                    }
                });
                break;
            case "hit":
                event.setCancelled();
                MainThreadUtil.run(() -> {
                    if (aEg.thePlayer != null) {
                        aEg.thePlayer.motionX *= 0.6;
                        aEg.thePlayer.motionZ *= 0.6;
                    }
                });
                break;
            case "delayed":
                event.setCancelled();
                break;
            default: {
                double factor = this.reduceAmount.wo().doubleValue() / 100.0;
                int delay = this.reduceDelay.wo().intValue();
                if (delay <= 0) {
                    ((S12PacketEntityVelocity) (packet)).motionX = (int) (((S12PacketEntityVelocity) (packet)).motionX * factor);
                    ((S12PacketEntityVelocity) (packet)).motionZ = (int) (((S12PacketEntityVelocity) (packet)).motionZ * factor);
                    event.setPacket(((S12PacketEntityVelocity) (packet)));
                } else {
                    // 延迟衰减必须先取消本包，否则原版会先施加完整击退，几 tick 后又被
                    // onUpdate 覆写成衰减值，表现为先飞出去再被瞬间拉回
                    event.setCancelled();
                    this.pending = ((S12PacketEntityVelocity) (packet));
                    this.pendingTicks = delay;
                }
                break;
            }
        }
    };

    @EventLink
    public final Listener<com.alan.clients.newevent.impl.motion.PreUpdateEvent> onUpdate = event -> {
        if (this.pending == null || this.pendingTicks <= 0) {
            return;
        }
        if (--this.pendingTicks == 0) {
            double factor = this.reduceAmount.wo().doubleValue() / 100.0;
            // PreUpdate 已在主线程，这里直接写即可
            if (aEg.thePlayer != null) {
                aEg.thePlayer.motionX = this.pending.motionX / 8000.0 * factor;
                aEg.thePlayer.motionZ = this.pending.motionZ / 8000.0 * factor;
            }
            this.pending = null;
        }
    };

    @Override
    public void onDisable() {
        this.pending = null;
        this.pendingTicks = 0;
    }
}
