package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Items;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;

/**
 * InvManager，移植自 RavenB4：
 * 背包打开时自动装备更好的护甲、把最佳剑换到 1 号槽、丢弃垃圾物品（非武器/护甲/方块/食物/药水/工具/珍珠/桶）。
 * 源的 ChestStealer、自定义槽位排序、中键清理未复刻。
 */
@ModuleInfo(aliases = {"InvManager - RavenB4"}, description = "背包整理/换甲/清垃圾（移植自 RavenB4）", category = Category.COMBAT)
public final class InvManagerRavenB4 extends Module {

    private final BooleanValue autoArmor = new BooleanValue("Auto armor", this, true);
    private final BooleanValue autoSort = new BooleanValue("Auto sort", this, true);
    private final BooleanValue cleaner = new BooleanValue("Inventory cleaner", this, true);
    private final NumberValue delay = new NumberValue("Delay", this, 100.0, 20.0, 500.0, 10.0);

    private long lastAction;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || !(aEg.currentScreen instanceof GuiInventory)
                || System.currentTimeMillis() - this.lastAction < this.delay.wo().longValue()) {
            return;
        }
        if (this.autoArmor.wo() && this.equipArmor()) {
            this.lastAction = System.currentTimeMillis();
            return;
        }
        if (this.autoSort.wo() && this.sortSword()) {
            this.lastAction = System.currentTimeMillis();
            return;
        }
        if (this.cleaner.wo() && this.dropJunk()) {
            this.lastAction = System.currentTimeMillis();
        }
    };

    private boolean equipArmor() {
        for (int type = 0; type < 4; type++) {
            int equippedSlot = 5 + type;
            ItemStack equipped = aEg.thePlayer.inventoryContainer.getSlot(equippedSlot).getStack();
            double best = this.armorScore(equipped, type);
            int bestSlot = -1;
            for (int slot = 9; slot < 45; slot++) {
                ItemStack stack = aEg.thePlayer.inventoryContainer.getSlot(slot).getStack();
                if (stack == null || !(stack.getItem() instanceof ItemArmor) || ((ItemArmor) (stack.getItem())).armorType != type) {
                    continue;
                }
                double score = this.armorScore(stack, type);
                if (score > best) {
                    best = score;
                    bestSlot = slot;
                }
            }
            if (bestSlot != -1) {
                aEg.playerController.windowClick(aEg.thePlayer.inventoryContainer.windowId, bestSlot, 0, 1, aEg.thePlayer);
                return true;
            }
        }
        return false;
    }

    private boolean sortSword() {
        int bestSlot = -1;
        double best = -1.0;
        for (int slot = 9; slot < 45; slot++) {
            ItemStack stack = aEg.thePlayer.inventoryContainer.getSlot(slot).getStack();
            if (stack != null && stack.getItem() instanceof ItemSword) {
                double score = ((ItemSword) (stack.getItem())).attackDamage + EnchantmentHelper.getEnchantmentLevel(Enchantment.sharpness.effectId, stack) * 0.5;
                if (score > best) {
                    best = score;
                    bestSlot = slot;
                }
            }
        }
        if (bestSlot == -1) {
            return false;
        }
        int hotbarSlot = 36;
        ItemStack current = aEg.thePlayer.inventoryContainer.getSlot(hotbarSlot).getStack();
        if (current != null && current.getItem() instanceof ItemSword && bestSlot == hotbarSlot) {
            return false;
        }
        aEg.playerController.windowClick(aEg.thePlayer.inventoryContainer.windowId, bestSlot, 0, 2, aEg.thePlayer);
        return true;
    }

    private boolean dropJunk() {
        for (int slot = 9; slot < 45; slot++) {
            ItemStack stack = aEg.thePlayer.inventoryContainer.getSlot(slot).getStack();
            if (stack != null && this.isJunk(stack)) {
                aEg.playerController.windowClick(aEg.thePlayer.inventoryContainer.windowId, slot, 1, 4, aEg.thePlayer);
                return true;
            }
        }
        return false;
    }

    private boolean isJunk(ItemStack stack) {
        net.minecraft.item.Item item = stack.getItem();
        return !(item instanceof ItemSword || item instanceof ItemAxe || item instanceof ItemTool
                || item instanceof ItemArmor || item instanceof ItemBlock || item instanceof ItemFood
                || item instanceof ItemPotion || item instanceof ItemBow
                || item == Items.arrow || item == Items.ender_pearl || item == Items.fishing_rod
                || item == Items.water_bucket || item == Items.lava_bucket || item == Items.golden_apple);
    }

    private double armorScore(ItemStack stack, int type) {
        if (stack == null || !(stack.getItem() instanceof ItemArmor) || ((ItemArmor) (stack.getItem())).armorType != type) {
            return -1.0;
        }
        return ((ItemArmor) (stack.getItem())).damageReduceAmount + EnchantmentHelper.getEnchantmentLevel(Enchantment.protection.effectId, stack) * 1.5;
    }
}