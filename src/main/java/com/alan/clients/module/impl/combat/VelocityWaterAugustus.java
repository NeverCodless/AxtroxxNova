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
 * Velocity Water，移植自 Augustus Water 模式：
 * 只在水中改写自己的 S12 击退；离开水面不处理。
 * 与 Velocity - Augustus、Reverse/Push/Custom/Spoof 变体独立。
 */
@ModuleInfo(aliases = {"Velocity Water - Augustus"}, description = "水中击退缩放（Augustus Water 变体）", category = Category.COMBAT)
public final class VelocityWaterAugustus extends Module {

    private final NumberValue horizontal = new NumberValue("Horizontal", this, 100.0, 0.0, 200.0, 1.0);
    private final NumberValue vertical = new NumberValue("Vertical", this, 100.0, 0.0, 200.0, 1.0);
    private final BooleanValue ignoreFire = new BooleanValue("Ignore fire", this, true);

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.thePlayer.ticksExisted <= 20
                || !aEg.thePlayer.isInWater()
                || !(event.getPacket() instanceof S12PacketEntityVelocity)
                || ((S12PacketEntityVelocity) (event.getPacket())).getEntityID() != aEg.thePlayer.getEntityId()
                || this.ignoreFire.wo() && aEg.thePlayer.isBurning()) {
            return;
        }
        double h = this.horizontal.wo().doubleValue() / 100.0;
        double v = this.vertical.wo().doubleValue() / 100.0;
        ((S12PacketEntityVelocity) (event.getPacket())).motionX = (int)Math.round(((S12PacketEntityVelocity) (event.getPacket())).motionX * h);
        ((S12PacketEntityVelocity) (event.getPacket())).motionY = (int)Math.round(((S12PacketEntityVelocity) (event.getPacket())).motionY * v);
        ((S12PacketEntityVelocity) (event.getPacket())).motionZ = (int)Math.round(((S12PacketEntityVelocity) (event.getPacket())).motionZ * h);
    };
}