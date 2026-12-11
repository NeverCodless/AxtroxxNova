package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.player.ItemUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;

/**
 * AutoArmor 公用底座：自动把背包里更好的护甲 shift-click 到护甲槽。
 * 用 ItemUtil.a 比较同类型护甲，避免反复换装；Only In Inventory 防止战斗中误点。
 */
public abstract class AutoArmorBase extends Module {

    protected NumberValue delay;
    protected BooleanValue onlyInInventory;

    protected AutoArmorBase(double delayDefault, boolean onlyInInventoryDefault) {
        this.delay = new NumberValue("Delay", this, delayDefault, 1.0, 20.0, 1.0);
        this.onlyInInventory = new BooleanValue("Only In Inventory", this, onlyInInventoryDefault);
    }

    private int wait;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (this.onlyInInventory.wo() && !(aEg.currentScreen instanceof GuiInventory)) {
            return;
        }
        if (this.wait > 0) {
            this.wait--;
            return;
        }

        Container container = aEg.thePlayer.inventoryContainer;
        // 护甲槽 5..8 依次是头盔、胸甲、护腿、靴子
        for (int type = 0; type < 4; type++) {
            ItemStack equipped = container.getSlot(5 + type).getStack();
            for (int slot = 9; slot < 45; slot++) {
                ItemStack stack = container.getSlot(slot).getStack();
                if (stack == null || !(stack.getItem() instanceof ItemArmor) || ((ItemArmor) (stack.getItem())).armorType != type) {
                    continue;
                }
                if (equipped != null && !ItemUtil.a(stack, container, type)) {
                    continue;
                }
                aEg.playerController.windowClick(container.windowId, slot, 0, 1, aEg.thePlayer);
                this.wait = this.delay.wo().intValue();
                return;
            }
        }
    };
}
