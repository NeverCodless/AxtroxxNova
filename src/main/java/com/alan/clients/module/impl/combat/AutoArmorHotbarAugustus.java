package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;

/**
 * AutoArmor Hotbar，移植自 Augustus Hotbar 模式：
 * 只扫描快捷栏（36–44），把更好的护甲 shift-click 到对应装备槽；不开背包/不处理背包区。
 * 与 AutoArmor - Augustus（Basic/OpenInv）、InvManager - RavenB4 独立。
 */
@ModuleInfo(aliases = {"AutoArmor Hotbar - Augustus"}, description = "快捷栏护甲自动装备（Augustus 变体）", category = Category.COMBAT)
public final class AutoArmorHotbarAugustus extends Module {

    private final NumberValue startDelay = new NumberValue("Start Delay", this, 200.0, 0.0, 1000.0, 50.0);
    private final NumberValue delay = new NumberValue("Delay", this, 100.0, 0.0, 400.0, 25.0);

    private long enabledAt;
    private long lastEquip;

    @Override
    public void onEnable() {
        this.enabledAt = System.currentTimeMillis();
        this.lastEquip = 0L;
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                || System.currentTimeMillis() - this.enabledAt < this.startDelay.wo().longValue()
                || System.currentTimeMillis() - this.lastEquip < this.delay.wo().longValue()) {
            return;
        }
        for (int type = 0; type < 4; type++) {
            int equippedSlot = 5 + type;
            ItemStack equipped = aEg.thePlayer.inventoryContainer.getSlot(equippedSlot).getStack();
            double best = this.score(equipped, type);
            int bestSlot = -1;
            for (int slot = 36; slot < 45; slot++) {
                ItemStack stack = aEg.thePlayer.inventoryContainer.getSlot(slot).getStack();
                if (stack == null || !(stack.getItem() instanceof ItemArmor) || ((ItemArmor) (stack.getItem())).armorType != type) {
                    continue;
                }
                double score = this.score(stack, type);
                if (score > best) {
                    best = score;
                    bestSlot = slot;
                }
            }
            if (bestSlot != -1) {
                aEg.playerController.windowClick(aEg.thePlayer.inventoryContainer.windowId, bestSlot, 0, 1, aEg.thePlayer);
                this.lastEquip = System.currentTimeMillis();
                return;
            }
        }
    };

    private double score(ItemStack stack, int type) {
        if (stack == null || !(stack.getItem() instanceof ItemArmor) || ((ItemArmor) (stack.getItem())).armorType != type) {
            return -1.0;
        }
        return ((ItemArmor) (stack.getItem())).damageReduceAmount + EnchantmentHelper.getEnchantmentLevel(Enchantment.protection.effectId, stack) * 1.5;
    }
}