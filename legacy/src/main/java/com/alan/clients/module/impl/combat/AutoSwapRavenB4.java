package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;

/**
 * AutoSwap，移植自 RavenB4：
 * 手持方块低于 SwitchAt（或开启 SwapToGreater）时，在 hotbar 找同类/任意方块中数量最多的槽并切换。
 * OnlySameType 限制同物品。源的 SpoofItem 静默槽位未复刻，使用真实 currentItem。
 */
@ModuleInfo(aliases = {"AutoSwap - RavenB4"}, description = "自动换到更多方块（移植自 RavenB4）", category = Category.COMBAT)
public final class AutoSwapRavenB4 extends Module {

    private final NumberValue switchAt = new NumberValue("Switch At", this, 32.0, 1.0, 64.0, 1.0);
    private final BooleanValue onlySameType = new BooleanValue("Only same type", this, false);
    private final BooleanValue swapToGreater = new BooleanValue("Swap to greater stack", this, false);

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (held == null || !(held.getItem() instanceof ItemBlock)) {
            return;
        }
        if (!this.swapToGreater.wo() && held.stackSize > this.switchAt.wo().doubleValue()) {
            return;
        }
        int bestSlot = -1;
        int bestSize = held.stackSize;
        for (int i = 0; i < 9; i++) {
            if (i == aEg.thePlayer.inventory.currentItem) {
                continue;
            }
            ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(i);
            if (stack == null || !(stack.getItem() instanceof ItemBlock) || stack.stackSize <= bestSize) {
                continue;
            }
            if (this.onlySameType.wo() && stack.getItem() != held.getItem()) {
                continue;
            }
            bestSize = stack.stackSize;
            bestSlot = i;
        }
        if (bestSlot != -1) {
            aEg.thePlayer.inventory.currentItem = bestSlot;
            aEg.playerController.syncCurrentPlayItem();
        }
    };
}