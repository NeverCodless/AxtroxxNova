package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TeleportEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C03PacketPlayer;

/**
 * NoRotate，移植自 Exhibition：
 * 服务端下发 S08 传送时会把视角强行扭到服务端角度，这里用当前视角回包抵消。
 * Edit 模式在下一个 C06 里把真实角度写回，过服务端的位置/朝向校验；
 * Cancel 模式只改回包角度，不补发。
 */
@ModuleInfo(aliases = {"NoRotate - Exhibition"}, description = "禁止服务端强制转向（移植自 Exhibition）", category = Category.PLAYER)
public final class NoRotateExhibition extends Module {

    private static final String MODE_EDIT = "Edit";
    private static final String MODE_CANCEL = "Cancel";

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode(MODE_EDIT))
            .add(new SubMode(MODE_CANCEL))
            .setDefault(MODE_EDIT);

    private float serverYaw;
    private float serverPitch;
    private volatile boolean pendingRestore;

    @EventLink
    public final Listener<TeleportEvent> onTeleport = event -> {
        // 记录服务端想要的角度，回包时先骗回去
        this.serverYaw = event.getYaw();
        this.serverPitch = event.getPitch();
        event.setYaw(aEg.thePlayer.pl);
        event.setPitch(aEg.thePlayer.rotationPitch);
        // 只有 Edit 需要后续补发真实角度，Cancel 直接用当前视角完事
        this.pendingRestore = MODE_EDIT.equals(this.mode.wo().getName());
    };

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (!this.pendingRestore) {
            return;
        }
        Packet<?> packet = event.dq();
        if (packet instanceof C03PacketPlayer.C06PacketPlayerPosLook) {
            // 把服务端角度写回位置包，避免被判定为拒绝传送
            C03PacketPlayer.C06PacketPlayerPosLook posLook = (C03PacketPlayer.C06PacketPlayerPosLook) packet;
            posLook.setYaw(this.serverYaw);
            posLook.setPitch(this.serverPitch);
            this.pendingRestore = false;
        }
    };
}
