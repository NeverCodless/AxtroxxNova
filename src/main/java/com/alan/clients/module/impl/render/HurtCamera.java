package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.util.value.ConstantManager;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.util.MathHelper;

@ModuleInfo(aliases = "module.render.hurtcamera.name", description = "module.render.hurtcamera.description", category = Category.RENDER)
public final class HurtCamera extends Module {
    public final NumberValue intensity = new NumberValue("Intensity", this, 1, 0, 1, 0.1);
    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceiveEvent = var0 -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (!(var0.getPacket() instanceof S12PacketEntityVelocity)) {
            return;
        }
        S12PacketEntityVelocity pkt = (S12PacketEntityVelocity) var0.getPacket();
        if (pkt.getEntityID() != aEg.thePlayer.getEntityId()) {
            return;
        }
        // S12 在 Netty 线程触发，attackedAtYaw 又被主线程 onDisable 读写，必须跨线程串行化
        final int eid = pkt.getEntityID();
        final double d0 = pkt.motionX / 8000.0;
        final double d1 = pkt.motionZ / 8000.0;
        final float yaw = aEg.thePlayer.pl;
        final double intensityFactor = this.intensity.wo().doubleValue();
        MainThreadUtil.run(() -> {
            if (aEg.thePlayer == null || aEg.thePlayer.getEntityId() != eid) {
                return;
            }
            aEg.thePlayer.attackedAtYaw = (float) ((MathHelper.atan2(d0, d1) * 180.0 / ConstantManager.aHb - yaw) * intensityFactor);
        });
    };

    public HurtCamera() {
    }

    @Override
    public void onDisable() {
        if (aEg.thePlayer != null) {
            aEg.thePlayer.attackedAtYaw = 0.0F;
        }
    }
}
