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
 * Velocity Custom，移植自 Augustus Custom 模式：
 * 直接用自定义 Horizontal/Vertical 百分比缩放 S12 motion。
 * 与 Velocity - Augustus（八模式）、Push/Reverse/Spoof 变体独立。
 */
@ModuleInfo(aliases = {"Velocity Custom - Augustus"}, description = "自定义击退缩放（Augustus Custom 变体）", category = Category.COMBAT)
public final class VelocityCustomAugustus extends Module {

    private final NumberValue customHorizontal = new NumberValue("Custom Horizontal", this, 0.0, -200.0, 200.0, 1.0);
    private final NumberValue customVertical = new NumberValue("Custom Vertical", this, 0.0, -200.0, 200.0, 1.0);
    private final BooleanValue ignoreFire = new BooleanValue("Ignore fire", this, true);

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.thePlayer.ticksExisted <= 20
                || !(event.getPacket() instanceof S12PacketEntityVelocity)
                || ((S12PacketEntityVelocity) (event.getPacket())).getEntityID() != aEg.thePlayer.getEntityId()
                || this.ignoreFire.wo() && aEg.thePlayer.isBurning()) {
            return;
        }
        double h = this.customHorizontal.wo().doubleValue() / 100.0;
        double v = this.customVertical.wo().doubleValue() / 100.0;
        ((S12PacketEntityVelocity) (event.getPacket())).motionX = (int)Math.round(((S12PacketEntityVelocity) (event.getPacket())).motionX * h);
        ((S12PacketEntityVelocity) (event.getPacket())).motionY = (int)Math.round(((S12PacketEntityVelocity) (event.getPacket())).motionY * v);
        ((S12PacketEntityVelocity) (event.getPacket())).motionZ = (int)Math.round(((S12PacketEntityVelocity) (event.getPacket())).motionZ * h);
    };
}