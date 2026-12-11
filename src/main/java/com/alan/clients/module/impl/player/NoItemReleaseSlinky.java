package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;

/**
 * NoItemRelease，移植自 Slinky（src/logic/utility/no_item_release.cpp）。
 * 使用物品时记下该物品是否需要「扣住松手包」，下一次 C07 RELEASE_USE_ITEM 直接取消，
 * 服务端便以为你还在吃/举盾；弓和鱼竿永远放行（它们本来就靠松手生效）。
 */
@ModuleInfo(aliases = {"NoItemRelease - Slinky"}, description = "松开右键后服务端仍认为你在使用物品（移植自 Slinky）", category = Category.PLAYER)
public final class NoItemReleaseSlinky extends Module {

    private static final int ITEM_BOW = 261;
    private static final int ITEM_FISHING_ROD = 346;

    private final ModeValue mode = new ModeValue("mode", this)
            .add(new SubMode("Swords Only")).add(new SubMode("Everything Except Swords")).add(new SubMode("Everything"))
            .setDefault("Everything");

    private boolean releaseLock;

    @EventLink
    public final Listener<PacketSendEvent> onSend = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        Packet<?> packet = event.dq();
        if (packet instanceof C08PacketPlayerBlockPlacement) {
            this.releaseLock = this.shouldLock(((C08PacketPlayerBlockPlacement) (packet)).getStack());
            return;
        }
        if (this.releaseLock && packet instanceof C07PacketPlayerDigging
                && ((C07PacketPlayerDigging) (packet)).getStatus() == C07PacketPlayerDigging.Action.RELEASE_USE_ITEM) {
            event.setCancelled(true);
            this.releaseLock = false;
        }
    };

    private boolean shouldLock(ItemStack stack) {
        if (stack == null || stack.getItem() == null) {
            return false;
        }
        int id = Item.getIdFromItem(stack.getItem());
        boolean swordsOnly = "Swords Only".equals(this.mode.wo().getName());
        boolean exceptSwords = "Everything Except Swords".equals(this.mode.wo().getName());
        boolean sword = id == 267 || id == 268 || id == 272 || id == 276 || id == 283;
        if (id == ITEM_BOW || id == ITEM_FISHING_ROD) {
            return false;
        }
        if (sword) {
            return !exceptSwords;
        }
        return !swordsOnly;
    }

    @Override
    public void onDisable() {
        this.releaseLock = false;
    }
}