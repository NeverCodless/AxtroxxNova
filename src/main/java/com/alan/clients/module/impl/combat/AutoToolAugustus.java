package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.BoundsNumberValue;
import net.minecraft.block.Block;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemShears;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.util.MovingObjectPosition;

/**
 * AutoTool，移植自 Augustus：
 * 看向可挖方块时切到最快工具；可选攻击时切到剑。支持“仅潜行生效”与切换/回切延迟。
 * 延迟用 BoundsNumberValue 的随机区间实现（等价 Augustus RandomizedRangeSettings）。
 */
@ModuleInfo(aliases = {"AutoTool - Augustus"}, description = "自动切换工具/剑（移植自 Augustus）", category = Category.COMBAT)
public final class AutoToolAugustus extends Module {

    private final BooleanValue tools = new BooleanValue("Tools", this, true);
    private final BooleanValue sword = new BooleanValue("Sword", this, false);
    private final BooleanValue onlyAtSneak = new BooleanValue("Only At Sneak", this, false);
    private final BoundsNumberValue delayBeforeSwitch = new BoundsNumberValue("Delay Before Switch (ticks)", this, 0, 0, 0, 5, 1);
    private final BoundsNumberValue delayAtItemSwitch = new BoundsNumberValue("Delay At Item Switch (ticks)", this, 0, 0, 0, 5, 1);
    private final BoundsNumberValue backSwitchDelay = new BoundsNumberValue("Back Switch Delay (ticks)", this, 2, 3, 0, 20, 1);

    private int previousSlot = -1;
    private long lastAttack;
    private long lastSwitch;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> this.lastAttack = System.currentTimeMillis();

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            this.restore();
            return;
        }
        if (this.onlyAtSneak.wo() && !aEg.thePlayer.isSneaking()) {
            this.restore();
            return;
        }
        long now = System.currentTimeMillis();
        int desired = -1;
        if (this.tools.wo() && aEg.objectMouseOver != null
                && aEg.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
            Block block = aEg.theWorld.getBlockState(aEg.objectMouseOver.getBlockPos()).getBlock();
            desired = this.bestToolSlot(block);
        }
        if (desired == -1 && this.sword.wo() && now - this.lastAttack < 300L) {
            desired = this.bestSwordSlot();
        }
        if (desired == -1) {
            if (this.previousSlot != -1 && now - this.lastSwitch >= this.backSwitchDelay.wv().longValue() * 50L) {
                this.restore();
            }
            return;
        }
        if (desired == aEg.thePlayer.inventory.currentItem) {
            return;
        }
        // 首次切入用 Delay Before Switch，之后连续换工具用 Delay At Item Switch（对齐参考的双延迟）
        long delay = (this.previousSlot == -1 ? this.delayBeforeSwitch : this.delayAtItemSwitch).wv().longValue() * 50L;
        if (now - this.lastSwitch >= delay) {
            this.previousSlot = aEg.thePlayer.inventory.currentItem;
            aEg.thePlayer.inventory.currentItem = desired;
            aEg.playerController.syncCurrentPlayItem();
            this.lastSwitch = now;
        }
    };

    private int bestToolSlot(Block block) {
        int best = -1;
        double bestScore = 1.0;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = aEg.thePlayer.inventory.mainInventory[i];
            if (stack == null) {
                continue;
            }
            double score = this.scoreMiningTool(stack, block);
            if (score > bestScore) {
                bestScore = score;
                best = i;
            }
        }
        return best;
    }

    /** 挖掘工具评分，对齐参考：挖速 + 效率/耐久/精准采集/锐利附魔 - 耐久损耗。 */
    private double scoreMiningTool(ItemStack stack, Block block) {
        if (stack == null) {
            return 1.0;
        }
        Item item = stack.getItem();
        if (!(item instanceof ItemTool) && !(item instanceof ItemSword) && !(item instanceof ItemShears)) {
            return 1.0;
        }
        double strVsBlock = item.getStrVsBlock(stack, block);
        double score = strVsBlock;
        if (item instanceof ItemAxe || this.isPickaxe(item) || this.isSpade(item)) {
            score += strVsBlock > 1.0 ? EnchantmentHelper.getEnchantmentLevel(Enchantment.efficiency.effectId, stack) : 0;
        }
        score += EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack) / 11.0;
        score += EnchantmentHelper.getEnchantmentLevel(Enchantment.silkTouch.effectId, stack) / 11.0;
        score += EnchantmentHelper.getEnchantmentLevel(Enchantment.sharpness.effectId, stack) / 33.0;
        return score - stack.getItemDamage() / 10000.0;
    }

    /** 1.8.9 没有 ItemPickaxe/ItemSpade 独立类，用物品 id 判定（镐 256/257/258、279/280/281；铲 283）。 */
    private boolean isPickaxe(Item item) {
        int id = Item.getIdFromItem(item);
        return id == 256 || id == 257 || id == 258 || id == 279 || id == 280 || id == 281;
    }

    private boolean isSpade(Item item) {
        return item == Item.getItemById(283);
    }

    private int bestSwordSlot() {
        int best = -1;
        double bestScore = 1.0;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = aEg.thePlayer.inventory.mainInventory[i];
            if (stack == null) {
                continue;
            }
            double score = this.scoreWeapon(stack);
            if (score > bestScore) {
                bestScore = score;
                best = i;
            }
        }
        return best;
    }

    /** 武器评分，对齐参考：伤害 + 锐利/火焰附加/击退/耐久附魔。 */
    private double scoreWeapon(ItemStack stack) {
        double score = 0.0;
        Item item = stack.getItem();
        if (item instanceof ItemSword) {
            score += ((ItemSword) item).getDamageVsEntity()
                    + EnchantmentHelper.getEnchantmentLevel(Enchantment.sharpness.effectId, stack) * 1.25F;
            score += EnchantmentHelper.getEnchantmentLevel(Enchantment.fireAspect.effectId, stack) / 11.0;
            score += EnchantmentHelper.getEnchantmentLevel(Enchantment.knockback.effectId, stack) / 11.0;
            score += EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack) / 11.0;
            score += 0.001;
        } else if (item instanceof ItemTool) {
            score += ((ItemTool) item).damageVsEntity
                    + EnchantmentHelper.getEnchantmentLevel(Enchantment.sharpness.effectId, stack) * 1.25F;
            score += EnchantmentHelper.getEnchantmentLevel(Enchantment.fireAspect.effectId, stack) / 11.0;
            score += EnchantmentHelper.getEnchantmentLevel(Enchantment.knockback.effectId, stack) / 11.0;
            score += EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack) / 11.0;
        }
        return score;
    }

    private void restore() {
        if (this.previousSlot != -1 && aEg.thePlayer != null
                && aEg.thePlayer.inventory.currentItem != this.previousSlot) {
            aEg.thePlayer.inventory.currentItem = this.previousSlot;
            aEg.playerController.syncCurrentPlayItem();
        }
        this.previousSlot = -1;
    }

    @Override
    public void onDisable() {
        this.restore();
    }
}