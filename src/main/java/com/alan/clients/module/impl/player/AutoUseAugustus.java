package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

/**
 * AutoUse，移植自 Augustus：
 * 指定快捷栏物品在目标药水效果缺失时自动使用；使用期间保持槽位，结束后恢复。
 */
@ModuleInfo(aliases = {"AutoUse - Augustus"}, description = "药水效果自动使用物品（移植自 Augustus）", category = Category.PLAYER)
public final class AutoUseAugustus extends Module {

    private final NumberValue itemId = new NumberValue("Item ID", this, 373.0, 0.0, 400.0, 1.0);
    private final NumberValue potionId = new NumberValue("Potion ID", this, 10.0, 0.0, 30.0, 1.0);
    private final NumberValue minimumDelay = new NumberValue("Minimum delay", this, 10.0, 0.0, 200.0, 1.0);
    private final BooleanValue onlyWhenMissing = new BooleanValue("Only when missing", this, true);

    private int itemSlot = -1;
    private int previousSlot = -1;
    private long lastUse;
    private long restoreAt;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.playerController == null || aEg.currentScreen != null) {
            this.restore();
            return;
        }
        long now = System.currentTimeMillis();
        if (this.restoreAt != 0L) {
            if (now >= this.restoreAt) {
                this.restore();
            }
            return;
        }
        if (this.onlyWhenMissing.wo() && this.hasPotion()) {
            return;
        }
        if (now - this.lastUse < this.minimumDelay.wo().longValue() * 1000L) {
            return;
        }
        this.itemSlot = this.findItemSlot();
        if (this.itemSlot == -1) {
            return;
        }
        this.previousSlot = aEg.thePlayer.inventory.currentItem;
        aEg.thePlayer.inventory.currentItem = this.itemSlot;
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (held != null) {
            try {
                aEg.playerController.sendUseItem(aEg.thePlayer, aEg.theWorld, held);
                aEg.thePlayer.setItemInUse(held, 32);
                this.lastUse = now;
                this.restoreAt = now + 800L;
            } catch (Throwable throwable) {
                // 使用失败时也要还原手持槽，避免玩家手上物品被留在目标物品槽
                this.restore();
                throw throwable;
            }
        } else {
            this.restore();
        }
    };

    private boolean hasPotion() {
        // 配置里的 Potion ID 可以手改，越界或未知 ID 直接视为“没有该效果”，避免数组越界崩客户端
        int id = this.potionId.wo().intValue();
        if (id < 0 || id >= Potion.potionTypes.length || Potion.potionTypes[id] == null) {
            return false;
        }
        PotionEffect effect = aEg.thePlayer.getActivePotionEffect(Potion.potionTypes[id]);
        return effect != null && effect.getDuration() > 40;
    }

    private int findItemSlot() {
        Item item = Item.getItemById(this.itemId.wo().intValue());
        if (item == null) {
            return -1;
        }
        for (int i = 0; i < InventoryPlayer.getHotbarSize(); i++) {
            ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(i);
            if (stack != null && stack.getItem() == item) {
                return i;
            }
        }
        return -1;
    }

    private void restore() {
        if (this.previousSlot != -1 && aEg.thePlayer != null) {
            aEg.thePlayer.inventory.currentItem = this.previousSlot;
        }
        this.previousSlot = -1;
        this.itemSlot = -1;
        this.restoreAt = 0L;
    }

    @Override
    public void onDisable() {
        this.restore();
        this.lastUse = 0L;
    }
}
