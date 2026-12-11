package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.network.play.server.S12PacketEntityVelocity;

/**
 * Velocity Push，移植自 Augustus Push 模式：
 * 收到 S12 后按视线方向额外加一段水平速度，同时按 H/V 缩放原击退。
 * 与 Velocity - Augustus（八模式）、Reverse/Spoof 变体独立。
 */
@ModuleInfo(aliases = {"Velocity Push - Augustus"}, description = "击退叠加视线推力（Augustus Push 变体）", category = Category.COMBAT)
public final class VelocityPushAugustus extends Module {

    private final NumberValue horizontal = new NumberValue("Horizontal", this, 100.0, 0.0, 200.0, 1.0);
    private final NumberValue vertical = new NumberValue("Vertical", this, 100.0, 0.0, 200.0, 1.0);
    private final NumberValue push = new NumberValue("Push", this, 0.1, 0.0, 0.5, 0.01);
    private final BooleanValue ignoreFire = new BooleanValue("Ignore fire", this, true);

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.thePlayer.ticksExisted <= 20
                || !(event.getPacket() instanceof S12PacketEntityVelocity)
                || ((S12PacketEntityVelocity) (event.getPacket())).getEntityID() != aEg.thePlayer.getEntityId()
                || this.ignoreFire.wo() && aEg.thePlayer.isBurning()) {
            return;
        }
        double h = this.horizontal.wo().doubleValue() / 100.0;
        double v = this.vertical.wo().doubleValue() / 100.0;
        double x = ((S12PacketEntityVelocity) (event.getPacket())).motionX / 8000.0 * h;
        double y = ((S12PacketEntityVelocity) (event.getPacket())).motionY / 8000.0 * v;
        double z = ((S12PacketEntityVelocity) (event.getPacket())).motionZ / 8000.0 * h;
        float yaw = (float)Math.toRadians(aEg.thePlayer.pl);
        double amount = this.push.wo().doubleValue();
        x += -Math.sin(yaw) * amount;
        z += Math.cos(yaw) * amount;
        ((S12PacketEntityVelocity) (event.getPacket())).motionX = (int)Math.round(x * 8000.0);
        ((S12PacketEntityVelocity) (event.getPacket())).motionY = (int)Math.round(y * 8000.0);
        ((S12PacketEntityVelocity) (event.getPacket())).motionZ = (int)Math.round(z * 8000.0);
    };
}