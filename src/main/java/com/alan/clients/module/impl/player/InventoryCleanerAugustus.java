package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.util.player.ItemUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.inventory.Container;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;

/**
 * InvCleaner，移植自 Augustus：
 * 在背包里按“同类最优”清理武器/工具/护甲/弓——比较项取自 ItemUtil（附魔、材质效率、护甲值、Power），
 * 只处理 9..44 格的物品栏与快捷栏，护甲槽（5..8）和当前手持槽不动；每 delay tick 丢一个，避免一次刷屏。
 */
@ModuleInfo(aliases = {"InvCleaner - Augustus", "InventoryCleaner - Augustus"},
        description = "保留同类最优装备并丢弃较差项（移植自 Augustus）", category = Category.PLAYER)
public final class InventoryCleanerAugustus extends Module {

    private static final int INV_START = 9;
    private static final int INV_END = 45;

    private final NumberValue delay = new NumberValue("Delay", this, 3.0, 1.0, 20.0, 1.0);
    private final BooleanValue onlyInInventory = new BooleanValue("Only In Inventory", this, true);

    private int wait;

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        if (aEg.thePlayer == null || aEg.playerController == null
                || aEg.thePlayer.inventoryContainer == null) {
            this.wait = 0;
            return;
        }
        if (this.onlyInInventory.wo() && !(aEg.currentScreen instanceof GuiInventory)) {
            this.wait = 0;
            return;
        }
        if (this.wait > 0) {
            --this.wait;
            return;
        }

        Container container = aEg.thePlayer.inventoryContainer;
        int held = 36 + aEg.thePlayer.inventory.currentItem;
        for (int slot = INV_START; slot < INV_END; slot++) {
            if (slot == held) {
                continue;
            }
            ItemStack stack = container.getSlot(slot).getStack();
            if (stack == null) {
                continue;
            }
            Item item = stack.getItem();
            if (!(item instanceof ItemSword) && !(item instanceof ItemTool)
                    && !(item instanceof ItemArmor) && !(item instanceof ItemBow)) {
                continue;
            }
            // ItemUtil 按类别与容器内最优项比较；只有明显更差的才丢
            if (ItemUtil.a(stack, container)) {
                continue;
            }
            // mode=4 + button=1：整叠丢弃
            aEg.playerController.windowClick(container.windowId, slot, 1, 4, aEg.thePlayer);
            this.wait = this.delay.wo().intValue();
            return;
        }
    };

    @Override
    public void onEnable() {
        this.wait = 0;
    }

    @Override
    public void onDisable() {
        this.wait = 0;
    }
}
