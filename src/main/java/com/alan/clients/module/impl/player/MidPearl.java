package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import org.lwjgl.input.Mouse;

/**
 * MidPearl，移植自 Exhibition：
 * 中键按下时记住珍珠槽位，松开中键投掷，Spoof 打开时用完还原原槽位。
 * 按下前先找一遍热键栏，找不到就在松手前提示，不会空发交互包。
 */
@ModuleInfo(aliases = {"MidPearl"}, description = "中键投掷末影珍珠（移植自 Exhibition）", category = Category.PLAYER)
public final class MidPearl extends Module {

    private final BooleanValue spoof = new BooleanValue("Spoof", this, true);

    private boolean middleDown;
    private int pearlSlot = -1;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (aEg.currentScreen != null) {
            this.middleDown = false;
            return;
        }
        boolean down = Mouse.isButtonDown(2);
        if (down && !this.middleDown) {
            this.pearlSlot = this.findPearl();
            if (this.pearlSlot == -1) {
                ChatUtil.b("§cNo ender pearl in hotbar.");
            }
        } else if (!down && this.middleDown && this.pearlSlot != -1) {
            this.throwPearl();
        }
        this.middleDown = down;
    };

    private int findPearl() {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(slot);
            if (stack != null && stack.getItem() == Items.ender_pearl) {
                return slot;
            }
        }
        return -1;
    }

    private void throwPearl() {
        ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(this.pearlSlot);
        // 按住期间可能把珍珠丢出去了，松手前再校验一次
        if (stack == null || stack.getItem() != Items.ender_pearl) {
            this.pearlSlot = -1;
            return;
        }
        int previous = aEg.thePlayer.inventory.currentItem;
        aEg.thePlayer.inventory.currentItem = this.pearlSlot;
        aEg.playerController.sendUseItem(aEg.thePlayer, aEg.theWorld, stack);
        aEg.thePlayer.swingItem();
        // Spoof 关掉时保留珍珠槽，和 Exhibition 原版一致
        aEg.thePlayer.inventory.currentItem = this.spoof.wo() ? previous : this.pearlSlot;
        this.pearlSlot = -1;
    }

    @Override
    public void onEnable() {
        this.middleDown = false;
        this.pearlSlot = -1;
    }

    @Override
    public void onDisable() {
        this.middleDown = false;
        this.pearlSlot = -1;
    }
}
