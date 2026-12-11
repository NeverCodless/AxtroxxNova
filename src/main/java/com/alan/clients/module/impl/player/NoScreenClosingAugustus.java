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

/**
 * NoScreenClosing，移植自 Augustus：
 * 拦截服务端下发的关闭窗口包（S2EPacketCloseWindow，Nova 混淆名 ay），
 * 按当前界面类型阻止对应 GUI 被服务端强制关闭。
 */
@ModuleInfo(aliases = {"NoScreenClosing - Augustus"}, description = "阻止 GUI 被强制关闭（移植自 Augustus）", category = Category.PLAYER)
public final class NoScreenClosingAugustus extends Module {

    private final BooleanValue inventory = new BooleanValue("Inventory", this, true);
    private final BooleanValue chest = new BooleanValue("Chest", this, true);
    private final BooleanValue chat = new BooleanValue("Chat", this, true);
    private final BooleanValue other = new BooleanValue("Other", this, false);

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.currentScreen == null || !(event.getPacket() instanceof net.minecraft.network.play.server.ay)) {
            return;
        }
        Object screen = aEg.currentScreen;
        boolean blocked = false;
        if (screen instanceof GuiInventory && this.inventory.wo()) {
            blocked = true;
        } else if (screen instanceof GuiChest && this.chest.wo()) {
            blocked = true;
        } else if (screen instanceof GuiChat && this.chat.wo()) {
            blocked = true;
        } else if (!(screen instanceof GuiInventory) && !(screen instanceof GuiChest)
                && !(screen instanceof GuiChat) && this.other.wo()) {
            blocked = true;
        }
        if (blocked) {
            event.setCancelled(true);
        }
    };
}
