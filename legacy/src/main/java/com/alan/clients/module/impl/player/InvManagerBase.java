package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * InvManager 公用底座：定期把背包里的垃圾整叠丢弃。
 * 只丢明确无用的杂物（腐肉/蛛眼/骨头/线/羽毛/碗/木棍等），
 * 不再用 ItemUtil.useful 取反，避免把火把、半砖、梯子这种真方块误丢。
 */
public abstract class InvManagerBase extends Module {

    private static final Set<Item> TRASH = new HashSet<>(Arrays.asList(
            Items.rotten_flesh, Items.spider_eye, Items.bone, Items.string, Items.feather,
            Items.flint, Items.bowl, Items.stick, Items.wheat_seeds, Items.pumpkin_seeds,
            Items.melon_seeds, Items.poisonous_potato, Items.fermented_spider_eye));

    protected NumberValue delay;
    protected BooleanValue onlyInInventory;

    protected InvManagerBase(double delayDefault, boolean onlyInInventoryDefault) {
        this.delay = new NumberValue("Delay", this, delayDefault, 1.0, 20.0, 1.0);
        this.onlyInInventory = new BooleanValue("Only In Inventory", this, onlyInInventoryDefault);
    }

    private int wait;

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        if (this.onlyInInventory.wo() && !(aEg.currentScreen instanceof GuiInventory)) {
            return;
        }
        if (this.wait > 0) {
            this.wait--;
            return;
        }

        // 9..44 是主背包 + 快捷栏；0..8 是合成/护甲，不能碰
        for (int slot = 9; slot < 45; slot++) {
            ItemStack stack = aEg.thePlayer.inventoryContainer.getSlot(slot).getStack();
            if (stack == null || !TRASH.contains(stack.getItem())) {
                continue;
            }
            // mode=4 + button=1：整叠丢弃
            aEg.playerController.windowClick(aEg.thePlayer.inventoryContainer.windowId, slot, 1, 4, aEg.thePlayer);
            this.wait = this.delay.wo().intValue();
            return;
        }
    };
}
