package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;

/**
 * AutoArmor，移植自 Augustus：
 * 扫描背包/快捷栏，按护甲值+保护附魔选最佳盔甲，shift-click 装备；Basic 直接发包，OpenInv 先开背包。
 * 支持 StartDelay/Delay/NoMove。源的 SpoofInv、Hotbar、GommeQSG、可视化未复刻。
 */
@ModuleInfo(aliases = {"AutoArmor - Augustus"}, description = "自动装备最佳护甲（移植自 Augustus）", category = Category.COMBAT)
public final class AutoArmorAugustus extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Basic")).add(new SubMode("OpenInv")).setDefault("Basic");
    private final NumberValue startDelay = new NumberValue("Start Delay", this, 200.0, 0.0, 1000.0, 50.0);
    private final NumberValue delay = new NumberValue("Delay", this, 100.0, 0.0, 400.0, 25.0);
    private final BooleanValue noMove = new BooleanValue("No Move", this, false);

    private long enabledAt;
    private long lastEquip;
    private boolean openedInventory;

    @Override
    public void onEnable() {
        this.enabledAt = System.currentTimeMillis();
        this.lastEquip = 0L;
        this.openedInventory = false;
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null
                || aEg.currentScreen != null && !(aEg.currentScreen instanceof GuiInventory)
                || System.currentTimeMillis() - this.enabledAt < this.startDelay.wo().longValue()
                || System.currentTimeMillis() - this.lastEquip < this.delay.wo().longValue()) {
            return;
        }
        if (this.noMove.wo() && aEg.currentScreen instanceof GuiInventory) {
            aEg.thePlayer.movementInput.moveForward = 0.0F;
            aEg.thePlayer.movementInput.moveStrafe = 0.0F;
            aEg.thePlayer.movementInput.jump = false;
        }
        int action = this.findUpgrade();
        if (action == -1) {
            if (this.openedInventory && aEg.currentScreen instanceof GuiInventory) {
                aEg.thePlayer.closeScreen();
                this.openedInventory = false;
            }
            return;
        }
        if ("OpenInv".equals(this.mode.wo().getName()) && aEg.currentScreen == null) {
            aEg.displayGuiScreen(new GuiInventory(aEg.thePlayer));
            this.openedInventory = true;
        }
        aEg.playerController.windowClick(aEg.thePlayer.inventoryContainer.windowId, action, 0, 1, aEg.thePlayer);
        this.lastEquip = System.currentTimeMillis();
    };

    private int findUpgrade() {
        for (int type = 0; type < 4; type++) {
            int equippedSlot = 5 + type;
            ItemStack equipped = aEg.thePlayer.inventoryContainer.getSlot(equippedSlot).getStack();
            double bestScore = this.score(equipped, type);
            int bestSlot = -1;
            for (int slot = 9; slot < 45; slot++) {
                ItemStack stack = aEg.thePlayer.inventoryContainer.getSlot(slot).getStack();
                if (stack == null || !(stack.getItem() instanceof ItemArmor) || ((ItemArmor) (stack.getItem())).armorType != type) {
                    continue;
                }
                double score = this.score(stack, type);
                if (score > bestScore) {
                    bestScore = score;
                    bestSlot = slot;
                }
            }
            if (bestSlot != -1) {
                return bestSlot;
            }
        }
        return -1;
    }

    private double score(ItemStack stack, int type) {
        if (stack == null || !(stack.getItem() instanceof ItemArmor) || ((ItemArmor) (stack.getItem())).armorType != type) {
            return -1.0;
        }
        ItemArmor armor = (ItemArmor) (stack.getItem());
        // 对齐参考实现的综合评分：基础减伤 + 保护附魔（平方计入），并计入防爆/防弹/防火/耐久/荆棘/摔落，金甲头盔轻微降权
        double score = (armor.damageReduceAmount
                + (6 + EnchantmentHelper.getEnchantmentLevel(Enchantment.protection.effectId, stack)
                        * EnchantmentHelper.getEnchantmentLevel(Enchantment.protection.effectId, stack)) / 3.0F) * 2.0F;
        score += EnchantmentHelper.getEnchantmentLevel(Enchantment.blastProtection.effectId, stack) / 50.0;
        score += EnchantmentHelper.getEnchantmentLevel(Enchantment.projectileProtection.effectId, stack) / 50.0;
        score += EnchantmentHelper.getEnchantmentLevel(Enchantment.fireProtection.effectId, stack) / 50.0;
        score += EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack) / 69.0;
        score += EnchantmentHelper.getEnchantmentLevel(Enchantment.thorns.effectId, stack) / 50.0;
        score += EnchantmentHelper.getEnchantmentLevel(Enchantment.featherFalling.effectId, stack) / 50.0;
        if (armor.armorType == 0 && armor.getArmorMaterial() == ItemArmor.ArmorMaterial.GOLD) {
            score -= 0.01;
        }
        return score;
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        // 新世界不要沿用旧世界的“自动开背包”状态，避免误关新界面
        this.openedInventory = false;
        this.lastEquip = 0L;
    };

    @Override
    public void onDisable() {
        if (this.openedInventory && aEg.thePlayer != null && aEg.currentScreen instanceof GuiInventory) {
            aEg.thePlayer.closeScreen();
        }
        this.openedInventory = false;
    }
}