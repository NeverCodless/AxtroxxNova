package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;

/**
 * NoRotationSet，移植自 Augustus：
 * 拦截服务端下发的"相对零传送"包（位置与朝向全为 0 且带全部 flag），
 * 避免被服务端重置朝向/位置。Test 模式只做检测并取消该包。
 */
@ModuleInfo(aliases = {"NoRotationSet - Augustus"}, description = "拦截相对零传送（移植自 Augustus）", category = Category.PLAYER)
public final class NoRotationSetAugustus extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Default"))
            .add(new SubMode("Test"))
            .setDefault("Default");

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (!(event.getPacket() instanceof S08PacketPlayerPosLook)) {
            return;
        }
        S08PacketPlayerPosLook packet = (S08PacketPlayerPosLook) event.getPacket();
        if ("Test".equals(this.mode.wo().getName()) && isRelativeZeroTeleport(packet)) {
            event.setCancelled(true);
        }
    };

    private static boolean isRelativeZeroTeleport(S08PacketPlayerPosLook packet) {
        if (packet.getX() != 0.0 || packet.getY() != 0.0 || packet.getZ() != 0.0
                || packet.getYaw() != 0.0F || packet.getPitch() != 0.0F) {
            return false;
        }
        java.util.Set<S08PacketPlayerPosLook.EnumFlags> flags = packet.func_179834_f();
        if (flags == null) {
            return false;
        }
        return flags.contains(S08PacketPlayerPosLook.EnumFlags.X)
                && flags.contains(S08PacketPlayerPosLook.EnumFlags.Y)
                && flags.contains(S08PacketPlayerPosLook.EnumFlags.Z)
                && flags.contains(S08PacketPlayerPosLook.EnumFlags.Y_ROT)
                && flags.contains(S08PacketPlayerPosLook.EnumFlags.X_ROT);
    }
}
