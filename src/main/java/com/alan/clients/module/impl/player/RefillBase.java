package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;

/**
 * Refill 公用底座：手持方块快用完时，从背包 shift-click 补到快捷栏。
 * Same = 只补同一种方块；Any = 任意方块都行。
 * 只做 shift-click，不碰鼠标光标，避免背包同步被卡住。
 */
public abstract class RefillBase extends Module {

    protected ModeValue mode;
    protected NumberValue minCount;
    protected NumberValue delay;
    private int wait;

    protected RefillBase(String defaultMode, double minCountDefault, double delayDefault) {
        this.mode = new ModeValue("Mode", this)
                .add(new SubMode("Same")).add(new SubMode("Any"))
                .setDefault(defaultMode);
        this.minCount = new NumberValue("Min Count", this, minCountDefault, 1.0, 32.0, 1.0);
        this.delay = new NumberValue("Delay", this, delayDefault, 1.0, 20.0, 1.0);
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.currentScreen != null) {
            return;
        }
        if (this.wait > 0) {
            this.wait--;
            return;
        }
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (held == null || !(held.getItem() instanceof ItemBlock)) {
            return;
        }
        if (held.stackSize > this.minCount.wo().intValue()) {
            return;
        }

        boolean same = "Same".equals(this.mode.wo().getName());
        for (int slot = 9; slot < 36; slot++) {
            ItemStack stack = aEg.thePlayer.inventoryContainer.getSlot(slot).getStack();
            if (stack == null || !(stack.getItem() instanceof ItemBlock)) {
                continue;
            }
            if (same && stack.getItem() != held.getItem()) {
                continue;
            }
            // shift-click 会优先塞进快捷栏空位；没有空位就什么也不发生
            aEg.playerController.windowClick(aEg.thePlayer.inventoryContainer.windowId, slot, 0, 1, aEg.thePlayer);
            this.wait = this.delay.wo().intValue();
            return;
        }
    };
}
