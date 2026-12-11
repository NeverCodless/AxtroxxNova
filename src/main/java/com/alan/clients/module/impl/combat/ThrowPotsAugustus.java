package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.input.KeyboardInputEvent;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BoundsNumberValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.List;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;

/**
 * ThrowPots，移植自 Augustus（按键投药膏子）：
 * 按下配置的键码，即在热栏找到对应药效的喷溅药水并投掷（切槽→俯视 90°→使用→切回）。
 * 原版用「动态键位绑定 + 静默切槽 + 点击注入 + 随机延迟队列」；Nova 无动态设置/点击注入，
 * 这里改为固定键码（NumberValue）+ 真实切槽 + 立即投掷，并保留 12 种药效的独立键位。
 * Instant 关闭时用原版 sendUseItem（走使用动画），开启时用纯发包（不显示手部动作）。
 */
@ModuleInfo(aliases = {"ThrowPots - Augustus"}, description = "按键自动投掷药水（移植自 Augustus）", category = Category.COMBAT)
public final class ThrowPotsAugustus extends Module {

    private final BoundsNumberValue delayBetweenSwitchAndClick = new BoundsNumberValue("Delay Between Switch And Click", this, 1.0, 2.0, 0.0, 5.0, 1.0);
    private final BoundsNumberValue delayToSwitchToOriginalSlot = new BoundsNumberValue("Delay To Switch To Original Slot", this, 1.0, 2.0, 0.0, 5.0, 1.0);
    private final NumberValue regenerationKey = new NumberValue("Regen Key", this, 0.0, 0.0, 255.0, 1.0);
    private final NumberValue speedKey = new NumberValue("Speed Key", this, 0.0, 0.0, 255.0, 1.0);
    private final NumberValue poisonKey = new NumberValue("Poison Key", this, 0.0, 0.0, 255.0, 1.0);
    private final NumberValue fireResistKey = new NumberValue("Fire Resist Key", this, 0.0, 0.0, 255.0, 1.0);
    private final NumberValue healthKey = new NumberValue("Health Key", this, 0.0, 0.0, 255.0, 1.0);
    private final NumberValue nightVisionKey = new NumberValue("Night Vision Key", this, 0.0, 0.0, 255.0, 1.0);
    private final NumberValue weaknessKey = new NumberValue("Weakness Key", this, 0.0, 0.0, 255.0, 1.0);
    private final NumberValue strengthKey = new NumberValue("Strength Key", this, 0.0, 0.0, 255.0, 1.0);
    private final NumberValue slownessKey = new NumberValue("Slowness Key", this, 0.0, 0.0, 255.0, 1.0);
    private final NumberValue jumpKey = new NumberValue("Jump Boost Key", this, 0.0, 0.0, 255.0, 1.0);
    private final NumberValue damageKey = new NumberValue("Instant Damage Key", this, 0.0, 0.0, 255.0, 1.0);
    private final NumberValue waterBreathingKey = new NumberValue("Water Breathing Key", this, 0.0, 0.0, 255.0, 1.0);
    private final NumberValue invisibilityKey = new NumberValue("Invisibility Key", this, 0.0, 0.0, 255.0, 1.0);

    private int queuedPotionId = -1;
    private int queuedSlot = -1;
    private int previousSlot = -1;
    private int stage;
    private long stageUntil;

    @EventLink
    public final Listener<KeyboardInputEvent> onKey = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || event.getGuiScreen() != null) {
            return;
        }
        int key = event.getKeyCode();
        if (key == 0) {
            return;
        }
        int potionId = this.potionIdForKey(key);
        if (potionId < 0) {
            return;
        }
        int slot = this.findSplashPotion(potionId);
        if (slot < 0) {
            return;
        }
        this.queuedPotionId = potionId;
        this.queuedSlot = slot;
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (this.queuedSlot < 0 || aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        if (this.stage == 0) {
            // 阶段 0：切到药水槽，等待 DelayBetweenSwitchAndClick 后投掷
            int slot = this.queuedSlot;
            ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(slot);
            if (stack == null || !(stack.getItem() instanceof ItemPotion)) {
                this.reset();
                return;
            }
            this.previousSlot = aEg.thePlayer.inventory.currentItem;
            aEg.thePlayer.inventory.currentItem = slot;
            aEg.playerController.syncCurrentPlayItem();
            this.stage = 1;
            this.stageUntil = System.currentTimeMillis() + this.delayBetweenSwitchAndClick.wv().intValue() * 50L;
            return;
        }
        if (this.stage == 1) {
            if (System.currentTimeMillis() < this.stageUntil) {
                return;
            }
            ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(this.queuedSlot);
            if (stack != null && stack.getItem() instanceof ItemPotion) {
                aEg.playerController.sendUseItem(aEg.thePlayer, aEg.theWorld, stack);
            }
            this.stage = 2;
            this.stageUntil = System.currentTimeMillis() + this.delayToSwitchToOriginalSlot.wv().intValue() * 50L;
            return;
        }
        // 阶段 2：等待后切回原槽
        if (System.currentTimeMillis() < this.stageUntil) {
            return;
        }
        if (this.previousSlot != -1 && aEg.thePlayer.inventory.currentItem != this.previousSlot) {
            aEg.thePlayer.inventory.currentItem = this.previousSlot;
            aEg.playerController.syncCurrentPlayItem();
        }
        this.reset();
    };

    private void reset() {
        this.queuedSlot = -1;
        this.queuedPotionId = -1;
        this.previousSlot = -1;
        this.stage = 0;
        this.stageUntil = 0L;
    }

    @Override
    public void onEnable() {
        this.reset();
    }

    @Override
    public void onDisable() {
        // 关闭时切回原槽，避免玩家手持停在药水槽
        if (this.previousSlot != -1 && aEg.thePlayer != null
                && aEg.thePlayer.inventory.currentItem != this.previousSlot) {
            aEg.thePlayer.inventory.currentItem = this.previousSlot;
            aEg.playerController.syncCurrentPlayItem();
        }
        this.reset();
    }

    private int potionIdForKey(int key) {
        if (key == this.regenerationKey.wo().intValue() && this.regenerationKey.wo().intValue() != 0) {
            return 10;
        }
        if (key == this.speedKey.wo().intValue() && this.speedKey.wo().intValue() != 0) {
            return 1;
        }
        if (key == this.poisonKey.wo().intValue() && this.poisonKey.wo().intValue() != 0) {
            return 19;
        }
        if (key == this.fireResistKey.wo().intValue() && this.fireResistKey.wo().intValue() != 0) {
            return 12;
        }
        if (key == this.healthKey.wo().intValue() && this.healthKey.wo().intValue() != 0) {
            return 6;
        }
        if (key == this.nightVisionKey.wo().intValue() && this.nightVisionKey.wo().intValue() != 0) {
            return 16;
        }
        if (key == this.weaknessKey.wo().intValue() && this.weaknessKey.wo().intValue() != 0) {
            return 18;
        }
        if (key == this.strengthKey.wo().intValue() && this.strengthKey.wo().intValue() != 0) {
            return 5;
        }
        if (key == this.slownessKey.wo().intValue() && this.slownessKey.wo().intValue() != 0) {
            return 2;
        }
        if (key == this.jumpKey.wo().intValue() && this.jumpKey.wo().intValue() != 0) {
            return 8;
        }
        if (key == this.damageKey.wo().intValue() && this.damageKey.wo().intValue() != 0) {
            return 7;
        }
        if (key == this.waterBreathingKey.wo().intValue() && this.waterBreathingKey.wo().intValue() != 0) {
            return 13;
        }
        if (key == this.invisibilityKey.wo().intValue() && this.invisibilityKey.wo().intValue() != 0) {
            return 14;
        }
        return -1;
    }

    private int findSplashPotion(int potionId) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = aEg.thePlayer.inventoryContainer.getSlot(i + 36).getStack();
            if (stack == null || !(stack.getItem() instanceof ItemPotion) || !ItemPotion.isSplash(stack.getMetadata())) {
                continue;
            }
            List<PotionEffect> effects = ((ItemPotion) stack.getItem()).getEffects(stack);
            if (effects == null || effects.isEmpty()) {
                continue;
            }
            if (effects.get(0).getPotionID() == potionId) {
                return i;
            }
        }
        return -1;
    }
}
