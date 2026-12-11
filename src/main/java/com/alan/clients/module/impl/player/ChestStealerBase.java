package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.util.player.ItemUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.item.ItemStack;

/**
 * ChestStealer 公用底座：打开箱子后按延迟逐个 shift-click 拿物品。
 * Loot = 只拿 ItemUtil 认为有用的；All = 全拿。
 * Auto Close = 拿完后自动关界面。
 */
public abstract class ChestStealerBase extends Module {

    protected ModeValue mode;
    protected NumberValue delay;
    protected BooleanValue autoClose;

    protected ChestStealerBase(String defaultMode, double delayDefault, boolean autoCloseDefault) {
        this.mode = new ModeValue("Mode", this)
                .add(new SubMode("Loot")).add(new SubMode("All"))
                .setDefault(defaultMode);
        this.delay = new NumberValue("Delay", this, delayDefault, 0.0, 10.0, 1.0);
        this.autoClose = new BooleanValue("Auto Close", this, autoCloseDefault);
    }

    private int wait;
    private int emptyTicks;

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        if (aEg.thePlayer == null || !(aEg.currentScreen instanceof GuiChest)
                || !(aEg.thePlayer.openContainer instanceof ContainerChest)) {
            this.wait = 0;
            this.emptyTicks = 0;
            return;
        }
        if (this.wait > 0) {
            this.wait--;
            return;
        }

        boolean lootOnly = "Loot".equals(this.mode.wo().getName());
        int size = ((ContainerChest) (aEg.thePlayer.openContainer)).getLowerChestInventory().getSizeInventory();
        boolean moved = false;

        for (int slot = 0; slot < size; slot++) {
            ItemStack stack = ((ContainerChest) (aEg.thePlayer.openContainer)).getLowerChestInventory().getStackInSlot(slot);
            if (stack == null || (lootOnly && !ItemUtil.useful(stack))) {
                continue;
            }
            // mode=1 为 shift-click，物品直接进玩家背包
            aEg.playerController.windowClick(((ContainerChest) (aEg.thePlayer.openContainer)).windowId, slot, 0, 1, aEg.thePlayer);
            this.wait = this.delay.wo().intValue();
            moved = true;
            break;
        }

        if (moved) {
            this.emptyTicks = 0;
        } else if (this.autoClose.wo() && ++this.emptyTicks > 10) {
            // 连续 10 tick 没东西可拿才关，防止刚开箱物品还没同步
            aEg.thePlayer.closeScreen();
            this.emptyTicks = 0;
        }
    };
}
