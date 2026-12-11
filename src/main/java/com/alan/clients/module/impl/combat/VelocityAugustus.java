package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.util.MathHelper;

/**
 * Velocity，移植自 Augustus：
 * 收到自己的 S12 击退包后按模式改写 motionX/Y/Z；Basic/Legit 缩放，Push 顺视角推，
 * Reverse 反向，Spoof 取消服务端包并在主线程手动应用，Water/Ladder 只在对应环境生效。
 * Augustus 的 20 个反作弊专用模式与发包延迟未全部复刻，保留常用 8 个。
 */
@ModuleInfo(aliases = {"Velocity - Augustus"}, description = "击退速度改写（移植自 Augustus）", category = Category.COMBAT)
public final class VelocityAugustus extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Basic")).add(new SubMode("Legit")).add(new SubMode("Push"))
            .add(new SubMode("Reverse")).add(new SubMode("Spoof")).add(new SubMode("Water"))
            .add(new SubMode("Ladder")).add(new SubMode("Custom")).setDefault("Basic");
    private final NumberValue horizontal = new NumberValue("Horizontal", this, 100.0, 0.0, 200.0, 1.0);
    private final NumberValue vertical = new NumberValue("Vertical", this, 100.0, 0.0, 200.0, 1.0);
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
        String current = this.mode.wo().getName();
        if ("Water".equals(current) && !aEg.thePlayer.isInWater()
                || "Ladder".equals(current) && !aEg.thePlayer.isOnLadder()) {
            return;
        }
        double h = this.horizontal.wo().doubleValue() / 100.0;
        double v = this.vertical.wo().doubleValue() / 100.0;
        if ("Legit".equals(current)) {
            h = 0.6;
            v = 0.6;
        } else if ("Custom".equals(current)) {
            h = this.customHorizontal.wo().doubleValue() / 100.0;
            v = this.customVertical.wo().doubleValue() / 100.0;
        }
        double x = ((S12PacketEntityVelocity) (event.getPacket())).motionX / 8000.0 * h;
        double y = ((S12PacketEntityVelocity) (event.getPacket())).motionY / 8000.0 * v;
        double z = ((S12PacketEntityVelocity) (event.getPacket())).motionZ / 8000.0 * h;
        if ("Push".equals(current)) {
            float yaw = (float)Math.toRadians(aEg.thePlayer.pl);
            x += -Math.sin(yaw) * 0.1;
            z += Math.cos(yaw) * 0.1;
        } else if ("Reverse".equals(current)) {
            x = -x;
            z = -z;
        }
        if ("Spoof".equals(current)) {
            event.setCancelled(true);
            final double applyX = x;
            final double applyY = y;
            final double applyZ = z;
            MainThreadUtil.run(() -> {
                if (aEg.thePlayer == null || aEg.theWorld == null) {
                    return;
                }
                aEg.thePlayer.motionX += applyX;
                aEg.thePlayer.motionY += applyY;
                aEg.thePlayer.motionZ += applyZ;
            });
            return;
        }
        ((S12PacketEntityVelocity) (event.getPacket())).motionX = (int)Math.round(x * 8000.0);
        ((S12PacketEntityVelocity) (event.getPacket())).motionY = (int)Math.round(y * 8000.0);
        ((S12PacketEntityVelocity) (event.getPacket())).motionZ = (int)Math.round(z * 8000.0);
    };
}