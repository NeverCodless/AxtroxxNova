package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.client.C03PacketPlayer.C04PacketPlayerPosition;
import net.minecraft.network.play.client.C03PacketPlayer.C05PacketPlayerLook;
import net.minecraft.network.play.client.C03PacketPlayer.C06PacketPlayerPosLook;

/**
 * NoFall，移植自 Augustus（变体）：
 * 落地/摔落时给服务端发“还在地面”的信号，避免被判摔落伤害。
 * Stop：坠落时 motionY 归零并补发 onGround 标记、fallDistance 清零（最激进）。
 * AAC3：位置包 Y 传 NaN 并把 fallDistance 置为极大值，服务端无法据此判定摔落。
 * Verus：坠落超过阈值时把普通 C03 的 onGround 置真；若已是位置/视角包则取消并补发位置包。
 * OnGround：坠落超过阈值即补发 onGround 标记。
 * Blink Outgoing（可选开关）：坠落超过阈值时扣住出站包，延迟 100ms 原样重发，关闭时释放，配合消掉摔落判定的时间窗。
 * 原版 Collision（改碰撞箱）、Legit（预测落点放水桶）依赖私有 RotationEngine/事件，未复刻（已记录）。
 */
@ModuleInfo(aliases = {"NoFall - Augustus"}, description = "摔落免疫（移植自 Augustus 变体）", category = Category.PLAYER)
public final class NoFallAugustus extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("OnGround"))
            .add(new SubMode("Stop"))
            .add(new SubMode("AAC3"))
            .add(new SubMode("Verus"))
            .setDefault("OnGround");
    private final NumberValue minFallDistance = new NumberValue("Min Fall Distance", this, 2.0, 1.0, 24.0, 0.5);
    private final BooleanValue blink = new BooleanValue("Blink Outgoing", this, false);
    private final NumberValue blinkStartFallDistance = new NumberValue("Blink Start Fall Distance", this, 3.0, 1.0, 6.0, 0.5);

    /** 坠落时扣住出站包，延迟后原样重发（参考实现的 Blink 出站部分）。 */
    private final java.util.concurrent.ConcurrentLinkedQueue<Object[]> heldPackets =
            new java.util.concurrent.ConcurrentLinkedQueue<>();

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        String current = this.mode.wo().getName();
        float fall = aEg.thePlayer.fallDistance;
        if (current.equals("Stop")) {
            if (fall > 2.0F) {
                aEg.thePlayer.motionY = 0.0;
                aEg.thePlayer.onGround = true;
                aEg.thePlayer.fallDistance = 0.0F;
            }
        } else if (current.equals("AAC3")) {
            if (fall > 2.0F) {
                aEg.thePlayer.fallDistance = -99999.0F;
            }
        }
        // Blink 出站：扣住包到时间到再重发
        long now = System.currentTimeMillis();
        while (!this.heldPackets.isEmpty()) {
            Object[] entry = this.heldPackets.peek();
            if ((long) entry[1] > now) {
                break;
            }
            this.heldPackets.poll();
            PacketUtil.sendNoEvent((net.minecraft.network.Packet<?>) entry[0]);
        }
    };

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        String current = this.mode.wo().getName();
        float fall = aEg.thePlayer.fallDistance;
        if (this.blink.wo() && fall > this.blinkStartFallDistance.wo().floatValue()
                && aEg.thePlayer.ticksExisted >= 100) {
            event.setCancelled(true);
            this.heldPackets.add(new Object[]{event.dq(), System.currentTimeMillis() + 100L});
            return;
        }
        if (current.equals("OnGround")) {
            if (fall > this.minFallDistance.wo().floatValue() && event.dq() instanceof C03PacketPlayer) {
                ((C03PacketPlayer) event.dq()).setOnGround(true);
            }
            return;
        }
        if (current.equals("Stop")) {
            if (fall > 2.0F && event.dq() instanceof C03PacketPlayer) {
                ((C03PacketPlayer) event.dq()).setOnGround(true);
            }
            return;
        }
        if (current.equals("AAC3")) {
            if (fall > 2.0F && event.dq() instanceof C03PacketPlayer) {
                event.setCancelled(true);
                this.sendNaN();
            }
            return;
        }
        if (current.equals("Verus")) {
            if (fall > 2.0F && event.dq() instanceof C03PacketPlayer) {
                C03PacketPlayer packet = (C03PacketPlayer) event.dq();
                if (packet instanceof C06PacketPlayerPosLook || packet instanceof C05PacketPlayerLook
                        || packet instanceof C04PacketPlayerPosition) {
                    event.setCancelled(true);
                    this.sendNaN();
                } else {
                    packet.setOnGround(true);
                    // Verus 模式下把 fallDistance 清零让后续包继续走正常逻辑。
                    // PacketSendEvent 可能跑在 Netty 线程（取决于事件分发），这里一律迁到主线程。
                    final int entityId = aEg.thePlayer.getEntityId();
                    MainThreadUtil.run(() -> {
                        if (aEg.thePlayer != null && aEg.thePlayer.getEntityId() == entityId) {
                            aEg.thePlayer.fallDistance = 0.0F;
                        }
                    });
                }
            }
        }
    };

    private void sendNaN() {
        PacketUtil.send(new C04PacketPlayerPosition(aEg.thePlayer.posX, Double.NaN, aEg.thePlayer.posZ, false));
    }

    @Override
    public void onDisable() {
        // 释放扣留的包，避免关闭模块后服务端少收包导致位置不同步
        for (Object[] entry : this.heldPackets) {
            PacketUtil.sendNoEvent((net.minecraft.network.Packet<?>) entry[0]);
        }
        this.heldPackets.clear();
        if (aEg.thePlayer != null) {
            aEg.thePlayer.fallDistance = 0.0F;
        }
    }
}
