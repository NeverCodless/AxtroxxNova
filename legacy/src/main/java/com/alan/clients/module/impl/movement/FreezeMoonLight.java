package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;

/**
 * Freeze，移植自 MoonLight：
 * 每 tick 把位置/速度锁回开启瞬间，并取消所有 C03 移动包，服务端视角完全静止。
 * 放置包若视角变化则取消原包，补发 GCD 对齐的 Look + 空放置包（珍珠/投掷物可用）。
 * 收到 S08 服务器回位包立即关闭，避免和服务器拉扯。
 */
@ModuleInfo(aliases = {"Freeze - MoonLight"}, description = "原地冻结（移植自 MoonLight）", category = Category.MOVEMENT)
public final class FreezeMoonLight extends Module {

    private final BooleanValue disableOnHurt = new BooleanValue("Disable On Hurt", this, false);

    private double x;
    private double y;
    private double z;
    private boolean onGround;
    private float rotYaw;
    private float rotPitch;

    @Override
    public void onEnable() {
        if (aEg.thePlayer == null) {
            return;
        }
        this.onGround = aEg.thePlayer.onGround;
        this.x = aEg.thePlayer.posX;
        this.y = aEg.thePlayer.posY;
        this.z = aEg.thePlayer.posZ;
        float f = aEg.gameSettings.mouseSensitivity * 0.6F + 0.2F;
        float gcd = f * f * f * 1.2F;
        this.rotYaw = aEg.thePlayer.pl - aEg.thePlayer.pl % gcd;
        this.rotPitch = aEg.thePlayer.rotationPitch - aEg.thePlayer.rotationPitch % gcd;
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        aEg.thePlayer.motionX = 0.0;
        aEg.thePlayer.motionY = 0.0;
        aEg.thePlayer.motionZ = 0.0;
        aEg.thePlayer.setPosition(this.x, this.y, this.z);
    };

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (event.dq() instanceof C08PacketPlayerBlockPlacement) {
            float f = aEg.gameSettings.mouseSensitivity * 0.6F + 0.2F;
            float gcd = f * f * f * 1.2F;
            float yaw = aEg.thePlayer.pl - aEg.thePlayer.pl % gcd;
            float pitch = aEg.thePlayer.rotationPitch - aEg.thePlayer.rotationPitch % gcd;
            if (yaw == this.rotYaw && pitch == this.rotPitch) {
                return;
            }
            // 取消必须发生在 Netty 线程，补发包回到主线程执行
            event.setCancelled();
            MainThreadUtil.run(() -> {
                if (aEg.thePlayer == null || !this.isEnabled()) {
                    return;
                }
                this.rotYaw = yaw;
                this.rotPitch = pitch;
                PacketUtil.sendNoEvent(new C03PacketPlayer.C05PacketPlayerLook(yaw, pitch, this.onGround));
                PacketUtil.sendNoEvent(new C08PacketPlayerBlockPlacement(aEg.thePlayer.getHeldItem()));
            });
            return;
        }
        if (event.dq() instanceof C03PacketPlayer) {
            event.setCancelled();
        }
    };

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (event.getPacket() instanceof S08PacketPlayerPosLook) {
            MainThreadUtil.run(() -> this.setEnabled(false));
            return;
        }
        if (this.disableOnHurt.wo() && aEg.thePlayer.hurtTime == 1) {
            MainThreadUtil.run(() -> this.setEnabled(false));
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.setEnabled(false);
}