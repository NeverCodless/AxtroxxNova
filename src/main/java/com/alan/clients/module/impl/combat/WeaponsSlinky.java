package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;

/**
 * Weapons，移植自 Slinky：
 * 定义哪些 hotbar 槽/剑/斧/附魔/空手算武器，供 AutoWeapon - Slinky 等模块查询。
 * 自定义物品 ID 列表未复刻；每 tick 缓存 held slot 的判定，避免重复扫附魔。
 */
@ModuleInfo(aliases = {"Weapons - Slinky"}, description = "武器判定规则（移植自 Slinky）", category = Category.COMBAT)
public final class WeaponsSlinky extends Module {

    private static WeaponsSlinky instance;
    private final BooleanValue[] slots = {
            new BooleanValue("Slot 1", this, false), new BooleanValue("Slot 2", this, false),
            new BooleanValue("Slot 3", this, false), new BooleanValue("Slot 4", this, false),
            new BooleanValue("Slot 5", this, false), new BooleanValue("Slot 6", this, false),
            new BooleanValue("Slot 7", this, false), new BooleanValue("Slot 8", this, false),
            new BooleanValue("Slot 9", this, false)
    };
    private final BooleanValue sharpness = new BooleanValue("Enchant Sharpness", this, true);
    private final BooleanValue knockback = new BooleanValue("Enchant Knockback", this, true);
    private final BooleanValue fireAspect = new BooleanValue("Enchant Fire Aspect", this, true);
    private final BooleanValue axes = new BooleanValue("Axes", this, true);
    private final BooleanValue swords = new BooleanValue("Swords", this, true);
    private final BooleanValue fist = new BooleanValue("Fist", this, false);

    public WeaponsSlinky() {
        instance = this;
    }

    public static boolean isWeapon(ItemStack stack) {
        return instance != null && instance.isEnabled() && instance.check(stack);
    }

    public static int findFirstWeaponSlot() {
        if (instance == null || !instance.isEnabled() || aEg.thePlayer == null) {
            return -1;
        }
        for (int i = 0; i < 9; i++) {
            if (instance.slots[i].wo() || instance.check(aEg.thePlayer.inventory.mainInventory[i])) {
                return i;
            }
        }
        return -1;
    }

    private boolean check(ItemStack stack) {
        if (stack == null) {
            return this.fist.wo();
        }
        if (this.sharpness.wo() && EnchantmentHelper.getEnchantmentLevel(Enchantment.sharpness.effectId, stack) > 0
                || this.knockback.wo() && EnchantmentHelper.getEnchantmentLevel(Enchantment.knockback.effectId, stack) > 0
                || this.fireAspect.wo() && EnchantmentHelper.getEnchantmentLevel(Enchantment.fireAspect.effectId, stack) > 0) {
            return true;
        }
        return stack.getItem() instanceof ItemSword && this.swords.wo()
                || stack.getItem() instanceof ItemAxe && this.axes.wo();
    }
}