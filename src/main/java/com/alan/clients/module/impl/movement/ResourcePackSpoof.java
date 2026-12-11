package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.network.play.client.C19PacketResourcePackStatus.Action;
import net.minecraft.network.play.client.C19PacketResourcePackStatus;
import net.minecraft.network.play.server.S48PacketResourcePackSend;

@ModuleInfo(aliases = "Resource Pack Spoof", description = "Allows you to pretend you loaded a resource pack a server requested", category = Category.MOVEMENT)
public final class ResourcePackSpoof extends Module {
    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Spoof"))
            .add(new SubMode("Cancel"))
            .add(new SubMode("Declined"))
            .add(new SubMode("Failed"))
            .setDefault("Spoof");
    private final BooleanValue notifications = new BooleanValue("Notifications", this, true);

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = var0 -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (var0.getPacket() instanceof S48PacketResourcePackSend) {
            var0.setCancelled();
            if (this.mode.wo().getName().equals("Spoof")) {
                PacketUtil.send(new C19PacketResourcePackStatus(((S48PacketResourcePackSend) (var0.getPacket())).getHash(), Action.SUCCESSFULLY_LOADED));
                if (this.notifications.wo()) {
                    ChatUtil.b("Spoofed resource pack from " + ((S48PacketResourcePackSend) (var0.getPacket())).getURL());
                }
            } else if (this.mode.wo().getName().equals("Declined")) {
                PacketUtil.send(new C19PacketResourcePackStatus(((S48PacketResourcePackSend) (var0.getPacket())).getHash(), Action.DECLINED));
                if (this.notifications.wo()) {
                    ChatUtil.b("Declined resource pack from " + ((S48PacketResourcePackSend) (var0.getPacket())).getURL());
                }
            } else if (this.mode.wo().getName().equals("Failed")) {
                PacketUtil.send(new C19PacketResourcePackStatus(((S48PacketResourcePackSend) (var0.getPacket())).getHash(), Action.FAILED_DOWNLOAD));
                if (this.notifications.wo()) {
                    ChatUtil.b("Failed resource pack from " + ((S48PacketResourcePackSend) (var0.getPacket())).getURL());
                }
            } else if (this.notifications.wo()) {
                ChatUtil.b("Cancelled resource pack from " + ((S48PacketResourcePackSend) (var0.getPacket())).getURL());
            }
        }
    };

    public ResourcePackSpoof() {
    }
}
