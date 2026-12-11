package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import java.util.Arrays;
import java.util.List;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemFlintAndSteel;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;

/**
 * AutoSwap 公用底座，行为对照 Myau：
 * 当前槽物品耗尽（或工具损坏后变空）时，在快捷栏里找同物品或同类物品补上。
 * 类别顺序为投掷物 → 珍珠 → 剑/斧 → 工具 → 资源，与源码一致。
 */
public abstract class AutoSwapBase extends Module {

    protected BooleanValue blocks;
    protected BooleanValue projectiles;
    protected BooleanValue pearls;
    protected BooleanValue swords;
    protected BooleanValue tools;
    protected BooleanValue resources;

    private static final List<String> BLOCKS = Arrays.asList(
            "stone", "grass", "dirt", "planks", "wool", "wood", "glass", "leaves",
            "clay", "cloth", "cobblestone", "sand", "gravel", "netherrack");

    private Item lastItem;
    private int lastSlot = -1;

    protected AutoSwapBase(boolean blocksDefault, boolean projectilesDefault, boolean pearlsDefault,
                           boolean swordsDefault, boolean toolsDefault, boolean resourcesDefault) {
        this.blocks = new BooleanValue("Blocks", this, blocksDefault);
        this.projectiles = new BooleanValue("Projectiles", this, projectilesDefault);
        this.pearls = new BooleanValue("Pearls", this, pearlsDefault);
        this.swords = new BooleanValue("Swords", this, swordsDefault);
        this.tools = new BooleanValue("Tools", this, toolsDefault);
        this.resources = new BooleanValue("Resources", this, resourcesDefault);
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        int slot = aEg.thePlayer.inventory.currentItem;
        ItemStack held = aEg.thePlayer.inventory.getStackInSlot(slot);

        if (this.lastItem != null && slot == this.lastSlot && (held == null || held.stackSize < 1)) {
            this.swap(this.lastItem);
            slot = aEg.thePlayer.inventory.currentItem;
            held = aEg.thePlayer.inventory.getStackInSlot(slot);
        }
        this.lastItem = held != null ? held.getItem() : null;
        this.lastSlot = slot;
    };

    private void swap(Item last) {
        int current = aEg.thePlayer.inventory.currentItem;
        boolean lastIsBlock = last instanceof ItemBlock;
        for (int offset = 1; offset <= 8; offset++) {
            int slot = (current + offset) % 9;
            ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(slot);
            if (stack == null || stack.stackSize < 1) {
                continue;
            }
            Item item = stack.getItem();
            if (item == last) {
                switchTo(slot);
                return;
            }
            if (lastIsBlock && this.blocks.wo() && this.validBlock(item)) {
                switchTo(slot);
                return;
            }
            if (this.sameCategory(last, item)) {
                switchTo(slot);
                return;
            }
        }
    }

    /**
     * AutoSwap 要的是“一直拿着新物品”，不是单 tick 的静默切槽。
     * SlotComponent.setSlot 只改 cIT（下一 tick 就被重置回原槽），会导致每 tick 重复切槽且玩家手里永远是空的旧物品。
     * 这里直接改 currentItem 并同步 C09。
     */
    private void switchTo(int slot) {
        aEg.thePlayer.inventory.currentItem = slot;
        aEg.playerController.syncCurrentPlayItem();
    }

    private boolean sameCategory(Item last, Item candidate) {
        if (this.projectiles.wo() && (last == Items.egg || last == Items.snowball)
                && (candidate == Items.egg || candidate == Items.snowball)) {
            return true;
        }
        if (this.pearls.wo() && last == Items.ender_pearl && candidate == Items.ender_pearl) {
            return true;
        }
        if (this.swords.wo() && (last instanceof ItemSword || last instanceof ItemAxe)
                && (candidate instanceof ItemSword || candidate instanceof ItemAxe)) {
            return true;
        }
        if (this.tools.wo() && this.isTool(last) && this.isTool(candidate)) {
            return true;
        }
        return this.resources.wo() && this.isResource(last) && this.isResource(candidate);
    }

    private boolean isTool(Item item) {
        // 此版本 jar 没有 ItemPickaxe / ItemShovel / ItemFishingRod，用父类 + 名称覆盖
        return item instanceof ItemTool || item instanceof ItemHoe || item instanceof ItemFlintAndSteel
                || item.getUnlocalizedName().toLowerCase().contains("fishing_rod");
    }

    private boolean isResource(Item item) {
        return item == Items.diamond || item == Items.iron_ingot
                || item == Items.gold_ingot || item == Items.emerald;
    }

    private boolean validBlock(Item item) {
        if (!(item instanceof ItemBlock)) {
            return false;
        }
        String name = item.getUnlocalizedName().toLowerCase();
        for (String allowed : BLOCKS) {
            if (name.contains(allowed)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void onEnable() {
        this.lastItem = null;
        this.lastSlot = -1;
    }
}
