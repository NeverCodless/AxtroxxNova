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
 * Velocity Reverse，移植自 Augustus Reverse 模式：
 * 收到自己的 S12 后把水平击退反向，垂直仍按 Vertical 缩放。
 * 与 Velocity - Augustus（八模式）、Velocity Spoof - Augustus 独立。
 */
@ModuleInfo(aliases = {"Velocity Reverse - Augustus"}, description = "反向击退（Augustus Reverse 变体）", category = Category.COMBAT)
public final class VelocityReverseAugustus extends Module {

    private final NumberValue horizontal = new NumberValue("Horizontal", this, 100.0, 0.0, 200.0, 1.0);
    private final NumberValue vertical = new NumberValue("Vertical", this, 100.0, 0.0, 200.0, 1.0);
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
        ((S12PacketEntityVelocity) (event.getPacket())).motionX = (int)Math.round(-((S12PacketEntityVelocity) (event.getPacket())).motionX * h);
        ((S12PacketEntityVelocity) (event.getPacket())).motionY = (int)Math.round(((S12PacketEntityVelocity) (event.getPacket())).motionY * v);
        ((S12PacketEntityVelocity) (event.getPacket())).motionZ = (int)Math.round(-((S12PacketEntityVelocity) (event.getPacket())).motionZ * h);
    };
}