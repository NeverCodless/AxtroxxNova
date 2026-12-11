package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.util.packet.PacketUtil;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;

/**
 * NoRotate，移植自 RavenB4：
 * 收到 S08 时按 Flags 应用位置/旋转偏移，再补发 C06，取消原始回位包；
 * 位置/发包写操作全部回主线程。pitch==0 的包按源逻辑直接放行。
 */
@ModuleInfo(aliases = {"NoRotate - RavenB4"}, description = "阻止服务器强制转向（移植自 RavenB4）", category = Category.COMBAT)
public final class NoRotateRavenB4 extends Module {

    private static volatile long lastS08;
    private static volatile long lastSetback;

    public static boolean sinceS08(long ms) {
        return System.currentTimeMillis() - lastS08 < ms;
    }

    public static boolean sinceSetback(long ms) {
        return System.currentTimeMillis() - lastSetback < ms;
    }

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (!(event.getPacket() instanceof S08PacketPlayerPosLook) || aEg.thePlayer == null) {
            return;
        }
        long now = System.currentTimeMillis();
        lastS08 = now;
        if (((S08PacketPlayerPosLook) (event.getPacket())).getPitch() == 0.0F) {
            return;
        }
        lastSetback = now;
        event.setCancelled(true);
        MainThreadUtil.run(() -> this.apply(((S08PacketPlayerPosLook) (event.getPacket()))));
    };

    private void apply(S08PacketPlayerPosLook packet) {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        double x = packet.getX();
        double y = packet.getY();
        double z = packet.getZ();
        float yaw = packet.getYaw();
        float pitch = packet.getPitch();
        java.util.Set<net.minecraft.network.play.server.S08PacketPlayerPosLook.EnumFlags> flags = packet.func_179834_f();
        if (flags.contains(S08PacketPlayerPosLook.EnumFlags.X)) {
            x += aEg.thePlayer.posX;
        } else {
            aEg.thePlayer.motionX = 0.0;
        }
        if (flags.contains(S08PacketPlayerPosLook.EnumFlags.Y)) {
            y += aEg.thePlayer.posY;
        } else {
            aEg.thePlayer.motionY = 0.0;
        }
        if (flags.contains(S08PacketPlayerPosLook.EnumFlags.Z)) {
            z += aEg.thePlayer.posZ;
        } else {
            aEg.thePlayer.motionZ = 0.0;
        }
        if (flags.contains(S08PacketPlayerPosLook.EnumFlags.X_ROT)) {
            pitch += aEg.thePlayer.rotationPitch;
        }
        if (flags.contains(S08PacketPlayerPosLook.EnumFlags.Y_ROT)) {
            yaw += aEg.thePlayer.pl;
        }
        aEg.thePlayer.prevPosX = x;
        aEg.thePlayer.prevPosY = y;
        aEg.thePlayer.prevPosZ = z;
        aEg.thePlayer.setPosition(x, y, z);
        PacketUtil.sendNoEvent(new C03PacketPlayer.C06PacketPlayerPosLook(
                aEg.thePlayer.posX, aEg.thePlayer.getEntityBoundingBox().minY, aEg.thePlayer.posZ,
                yaw % 360.0F, pitch % 360.0F, false));
        if (!aEg.getNetHandler().doneLoadingTerrain) {
            aEg.thePlayer.prevPosX = aEg.thePlayer.posX;
            aEg.thePlayer.prevPosY = aEg.thePlayer.posY;
            aEg.thePlayer.prevPosZ = aEg.thePlayer.posZ;
            aEg.getNetHandler().doneLoadingTerrain = true;
            aEg.addScheduledTask(() -> aEg.displayGuiScreen(null));
        }
    }
}