package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.BoundsNumberValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

/**
 * AutoSoup，移植自 Augustus：
 * 血量低于随机阈值时从 hotbar 选汤，延迟切槽后按住右键吃完，可丢碗并还原槽位。
 * 支持随机汤槽/随机延迟/停止攻击/背包丢碗。源的自动开背包、合成、补货未复刻。
 */
@ModuleInfo(aliases = {"AutoSoup - Augustus"}, description = "自动喝蘑菇汤（移植自 Augustus）", category = Category.COMBAT)
public final class AutoSoupAugustus extends Module {

    private final NumberValue minHealth = new NumberValue("Min Health", this, 11.0, 1.0, 20.0, 1.0);
    private final NumberValue maxHealth = new NumberValue("Max Health", this, 14.0, 1.0, 20.0, 1.0);
    private final BoundsNumberValue delayBeforeSwitch = new BoundsNumberValue("Delay before switch", this, 1.0, 2.0, 0.0, 7.0, 1.0);
    private final BoundsNumberValue delayBeforeClick = new BoundsNumberValue("Delay before click", this, 1.0, 2.0, 0.0, 7.0, 1.0);
    private final BoundsNumberValue delayAfter = new BoundsNumberValue("Delay after", this, 1.0, 2.0, 0.0, 7.0, 1.0);
    private final BooleanValue drop = new BooleanValue("Drop", this, true);
    private final BooleanValue inventoryDrop = new BooleanValue("Inventory drop", this, false);
    private final NumberValue dropBowlsMoreThan = new NumberValue("Drop bowls if more than", this, 0.0, 0.0, 64.0, 1.0);
    private final BooleanValue random = new BooleanValue("Random", this, true);
    private final BooleanValue stopClickingAtSouping = new BooleanValue("Stop clicking at souping", this, false);

    private final List<Integer> soupSlots = new ArrayList<>();
    private int stage;
    private int targetSlot = -1;
    private int previousSlot = -1;
    private int timer;
    private int threshold;
    private float lastHealth;
    private boolean sawUsing;
    private int usingWait;

    @Override
    public void onEnable() {
        this.resetCycle();
        this.threshold = this.randomThreshold();
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            this.resetCycle();
            return;
        }
        if (aEg.thePlayer.getHealth() != this.lastHealth) {
            this.lastHealth = aEg.thePlayer.getHealth();
        }
        if (this.stage == 0) {
            if (aEg.thePlayer.getHealth() >= this.threshold || aEg.thePlayer.isUsingItem()) {
                return;
            }
            this.soupSlots.clear();
            for (int i = 0; i < 9; i++) {
                ItemStack stack = aEg.thePlayer.inventory.mainInventory[i];
                if (stack != null && stack.getItem() == Items.mushroom_stew) {
                    this.soupSlots.add(i);
                }
            }
            if (this.soupSlots.isEmpty()) {
                return;
            }
            if (this.random.wo()) {
                Collections.shuffle(this.soupSlots);
            }
            this.targetSlot = this.soupSlots.get(0);
            this.previousSlot = aEg.thePlayer.inventory.currentItem;
            this.timer = this.randomTicks(this.delayBeforeSwitch);
            this.stage = 1;
            return;
        }
        if (this.stage == 1) {
            if (--this.timer > 0) {
                return;
            }
            aEg.thePlayer.inventory.currentItem = this.targetSlot;
            aEg.playerController.syncCurrentPlayItem();
            this.timer = this.randomTicks(this.delayBeforeClick);
            this.stage = 2;
            return;
        }
        if (this.stage == 2) {
            if (--this.timer > 0) {
                return;
            }
            KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), true);
            KeyBinding.onTick(aEg.gameSettings.cgI.getKeyCode());
            this.sawUsing = false;
            this.usingWait = 0;
            this.stage = 3;
            return;
        }
        if (this.stage == 3) {
            if (aEg.thePlayer.isUsingItem()) {
                this.sawUsing = true;
                this.usingWait = 0;
                return;
            }
            // 刚按下使用时 isUsingItem 可能还是 false，至少等 10 tick 或确认进入使用状态
            if (!this.sawUsing && ++this.usingWait < 10) {
                return;
            }
            if (this.sawUsing) {
                ItemStack held = aEg.thePlayer.getHeldItem();
                boolean consumed = held == null || held.getItem() != Items.mushroom_stew;
                // 看到使用状态但汤还没消失：可能被中断，最多再等 60 tick
                if (!consumed && ++this.usingWait < 60) {
                    return;
                }
            }
            KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), GameSettings.isKeyDown(aEg.gameSettings.cgI));
            if (this.drop.wo() && this.bowlCount() >= this.dropBowlsMoreThan.wo().intValue()) {
                if (this.inventoryDrop.wo()) {
                    aEg.playerController.windowClick(aEg.thePlayer.inventoryContainer.windowId, this.targetSlot + 36, 1, 4, aEg.thePlayer);
                } else {
                    aEg.thePlayer.dropOneItem(true);
                }
            }
            this.timer = this.randomTicks(this.delayAfter);
            this.stage = 4;
            return;
        }
        if (--this.timer <= 0) {
            this.resetCycle();
            this.threshold = this.randomThreshold();
        }
    };

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (this.stopClickingAtSouping.wo() && this.stage != 0) {
            event.setCancelled();
        }
    };

    private int bowlCount() {
        int count = 0;
        for (ItemStack stack : aEg.thePlayer.inventory.mainInventory) {
            if (stack != null && stack.getItem() == Items.bowl) {
                count += stack.stackSize;
            }
        }
        return count;
    }

    /** 参考用 RangeSetting（如 1..2 tick 区间），这里在 [下界,上界] 取整数随机，避免固定节奏。 */
    private int randomTicks(BoundsNumberValue value) {
        int a = (int) Math.round(value.wo().doubleValue());
        int b = (int) Math.round(value.wA().doubleValue());
        int min = Math.min(a, b);
        int max = Math.max(a, b);
        if (max <= min) {
            return Math.max(0, min);
        }
        return Math.max(0, ThreadLocalRandom.current().nextInt(min, max + 1));
    }

    private int randomThreshold() {
        int min = Math.min(this.minHealth.wo().intValue(), this.maxHealth.wo().intValue());
        int max = Math.max(this.minHealth.wo().intValue(), this.maxHealth.wo().intValue());
        return min + ThreadLocalRandom.current().nextInt(max - min + 1);
    }

    private void resetCycle() {
        if (aEg.thePlayer != null && this.previousSlot != -1) {
            KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), GameSettings.isKeyDown(aEg.gameSettings.cgI));
            aEg.thePlayer.stopUsingItem();
            if (aEg.thePlayer.inventory.currentItem != this.previousSlot) {
                aEg.thePlayer.inventory.currentItem = this.previousSlot;
                aEg.playerController.syncCurrentPlayItem();
            }
        }
        this.stage = 0;
        this.targetSlot = -1;
        this.previousSlot = -1;
        this.timer = 0;
        this.sawUsing = false;
        this.usingWait = 0;
        this.soupSlots.clear();
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.stage = 0;
        this.targetSlot = -1;
        this.previousSlot = -1;
        this.timer = 0;
        this.sawUsing = false;
        this.usingWait = 0;
        this.soupSlots.clear();
        if (aEg.thePlayer != null) {
            KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), GameSettings.isKeyDown(aEg.gameSettings.cgI));
        }
    };

    @Override
    public void onDisable() {
        this.resetCycle();
    }
}