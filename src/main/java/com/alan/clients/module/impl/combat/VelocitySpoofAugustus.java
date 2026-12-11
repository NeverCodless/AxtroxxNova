package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.network.play.server.S12PacketEntityVelocity;

/**
 * Velocity Spoof，移植自 Augustus Spoof 模式：
 * 取消服务端 S12，把缩放后的击退在主线程手动加到 motion 上。
 * 与 Velocity - Augustus（八模式合体）独立。
 */
@ModuleInfo(aliases = {"Velocity Spoof - Augustus"}, description = "取消包并本地应用击退（Augustus Spoof 变体）", category = Category.COMBAT)
public final class VelocitySpoofAugustus extends Module {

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
        final double x = ((S12PacketEntityVelocity) (event.getPacket())).motionX / 8000.0 * this.horizontal.wo().doubleValue() / 100.0;
        final double y = ((S12PacketEntityVelocity) (event.getPacket())).motionY / 8000.0 * this.vertical.wo().doubleValue() / 100.0;
        final double z = ((S12PacketEntityVelocity) (event.getPacket())).motionZ / 8000.0 * this.horizontal.wo().doubleValue() / 100.0;
        event.setCancelled(true);
        MainThreadUtil.run(() -> {
            if (aEg.thePlayer == null || aEg.theWorld == null) {
                return;
            }
            aEg.thePlayer.motionX += x;
            aEg.thePlayer.motionY += y;
            aEg.thePlayer.motionZ += z;
        });
    };
}