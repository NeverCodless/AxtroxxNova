package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.MainThreadUtil;
import net.minecraft.inventory.Container;
import net.minecraft.network.play.server.S32PacketConfirmTransaction;
import net.minecraft.world.World;

@ModuleInfo(aliases = "module.player.inventorysync.name", description = "module.player.inventorysync.description", category = Category.PLAYER)
public class InventorySync extends Module {
    public short action;
    private long generation;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceiveEvent = var1 -> {
        if (aEg.thePlayer == null || aEg.theWorld == null
                || !(var1.getPacket() instanceof S32PacketConfirmTransaction)) {
            return;
        }
        int windowId = ((S32PacketConfirmTransaction) (var1.getPacket())).getWindowId();
        short actionNumber = ((S32PacketConfirmTransaction) (var1.getPacket())).getActionNumber();
        World world = aEg.theWorld;
        final long taskGeneration = this.generation;
        MainThreadUtil.run(() -> {
            if (!this.isEnabled() || this.generation != taskGeneration
                    || aEg.thePlayer == null || aEg.theWorld != world) {
                return;
            }
            Container container = aEg.thePlayer.inventoryContainer;
            if (windowId == container.windowId) {
                this.action = actionNumber;
                if (this.action > 0 && this.action < container.transactionID) {
                    container.transactionID = (short)(this.action + 1);
                }
            }
        });
    };

    @Override
    public void onEnable() {
        ++this.generation;
    }

    @Override
    public void onDisable() {
        ++this.generation;
    }

    public InventorySync() {
    }
}
