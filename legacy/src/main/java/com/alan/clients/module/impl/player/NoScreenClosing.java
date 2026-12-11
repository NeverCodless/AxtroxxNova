package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.network.play.server.ay;

/** 按当前界面类型拦截服务端关窗包。 */
@ModuleInfo(aliases = {"NoScreenClosing"}, description = "阻止服务端关闭指定界面（Augustus 参考）", category = Category.PLAYER)
public final class NoScreenClosing extends Module {
    private final BooleanValue inventory = new BooleanValue("Inventory", this, true);
    private final BooleanValue chest = new BooleanValue("Chest", this, true);
    private final BooleanValue chat = new BooleanValue("Chat", this, false);
    private final BooleanValue others = new BooleanValue("Others", this, false);

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (!(event.getPacket() instanceof ay) || aEg.currentScreen == null) {
            return;
        }
        if (aEg.currentScreen instanceof GuiInventory) {
            event.setCancelled(this.inventory.wo());
        } else if (aEg.currentScreen instanceof GuiChest) {
            event.setCancelled(this.chest.wo());
        } else if (aEg.currentScreen instanceof GuiChat) {
            event.setCancelled(this.chat.wo());
        } else {
            event.setCancelled(this.others.wo());
        }
    };
}