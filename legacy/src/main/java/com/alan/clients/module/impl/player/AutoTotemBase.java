package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * AutoTotem 公用底座：保持副手有图腾，碎了自动从快捷栏补。
 * 1.8 本身没有图腾，这里用注册名查找，兼容 ViaVersion / 服务端自定义物品。
 */
public abstract class AutoTotemBase extends Module {

    private static final Item TOTEM = Item.getByNameOrId("minecraft:totem_of_undying");

    protected NumberValue delay;
    private int wait;

    protected AutoTotemBase(double delayDefault) {
        this.delay = new NumberValue("Delay", this, delayDefault, 1.0, 20.0, 1.0);
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || TOTEM == null) {
            return;
        }
        if (this.wait > 0) {
            this.wait--;
            return;
        }
        ItemStack offhand = aEg.thePlayer.inventoryContainer.getSlot(45).getStack();
        if (offhand != null && offhand.getItem() == TOTEM) {
            return;
        }
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(slot);
            if (stack == null || stack.getItem() != TOTEM) {
                continue;
            }
            aEg.playerController.windowClick(aEg.thePlayer.inventoryContainer.windowId, 45, slot, 2, aEg.thePlayer);
            this.wait = this.delay.wo().intValue();
            return;
        }
    };
}
