package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;

/**
 * AutoGapple，移植自 Augustus：
 * 血量低于随机阈值时切金苹果并按住右键吃完，吃完还原槽位；可 JumpAndPressS 边吃边后跳。
 * 支持目标血量更高时不吃、KillAura 活动时不吃、再生/吸收状态过滤。
 * 源的 SilentSlotManager 在这里用真实切槽近似。
 */
@ModuleInfo(aliases = {"AutoGapple - Augustus"}, description = "自动吃金苹果（移植自 Augustus）", category = Category.COMBAT)
public final class AutoGappleAugustus extends Module {

    private final NumberValue minHealth = new NumberValue("Min Health", this, 13.0, 0.0, 20.0, 1.0);
    private final NumberValue maxHealth = new NumberValue("Max Health", this, 15.0, 0.0, 20.0, 1.0);
    private final BooleanValue considerTargetHealth = new BooleanValue("Consider target health", this, false);
    private final BooleanValue notWhileKillAura = new BooleanValue("Not while KillAura", this, false);
    private final BooleanValue whileRegeneration = new BooleanValue("While regeneration", this, false);
    private final BooleanValue jumpAndPressS = new BooleanValue("Jump and press S", this, false);

    private int previousSlot = -1;
    private int eatingTicks;
    private int threshold;

    @Override
    public void onEnable() {
        this.threshold = this.randomThreshold();
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            this.stopEating();
            return;
        }
        if (this.previousSlot != -1) {
            this.eatingTicks++;
            if (this.jumpAndPressS.wo()) {
                aEg.thePlayer.movementInput.moveForward = -1.0F;
                aEg.thePlayer.movementInput.jump = true;
            }
            if (!aEg.thePlayer.isUsingItem() && this.eatingTicks > 2 || this.eatingTicks > 40) {
                this.stopEating();
                this.threshold = this.randomThreshold();
            }
            return;
        }
        if (!this.shouldEat()) {
            return;
        }
        int slot = this.findGapple();
        if (slot == -1) {
            return;
        }
        this.previousSlot = aEg.thePlayer.inventory.currentItem;
        aEg.thePlayer.inventory.currentItem = slot;
        aEg.playerController.syncCurrentPlayItem();
        KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), true);
        KeyBinding.onTick(aEg.gameSettings.cgI.getKeyCode());
        this.eatingTicks = 0;
    };

    private boolean shouldEat() {
        if (aEg.thePlayer.getHealth() >= this.threshold || aEg.thePlayer.isUsingItem()) {
            return false;
        }
        KillAura aura = this.e(KillAura.class);
        if (this.notWhileKillAura.wo() && aura != null && aura.isEnabled() && aura.jE != null) {
            return false;
        }
        if (this.considerTargetHealth.wo() && aura != null && aura.jE != null
                && aura.jE.getHealth() < aEg.thePlayer.getHealth()) {
            return false;
        }
        boolean regeneration = aEg.thePlayer.isPotionActive(Potion.regeneration);
        boolean absorption = aEg.thePlayer.isPotionActive(Potion.absorption);
        if (regeneration && absorption) {
            return this.whileRegeneration.wo() && aEg.thePlayer.getAbsorptionAmount() == 0.0F;
        }
        return true;
    }

    private int findGapple() {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = aEg.thePlayer.inventory.mainInventory[i];
            if (stack != null && stack.getItem() == Items.golden_apple) {
                return i;
            }
        }
        return -1;
    }

    private int randomThreshold() {
        int min = Math.min(this.minHealth.wo().intValue(), this.maxHealth.wo().intValue());
        int max = Math.max(this.minHealth.wo().intValue(), this.maxHealth.wo().intValue());
        return min + ThreadLocalRandom.current().nextInt(max - min + 1);
    }

    private void stopEating() {
        if (aEg.thePlayer != null && this.previousSlot != -1) {
            KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), GameSettings.isKeyDown(aEg.gameSettings.cgI));
            aEg.thePlayer.stopUsingItem();
            if (aEg.thePlayer.inventory.currentItem != this.previousSlot) {
                aEg.thePlayer.inventory.currentItem = this.previousSlot;
                aEg.playerController.syncCurrentPlayItem();
            }
        }
        this.previousSlot = -1;
        this.eatingTicks = 0;
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.previousSlot = -1;
        this.eatingTicks = 0;
        if (aEg.thePlayer != null) {
            KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), GameSettings.isKeyDown(aEg.gameSettings.cgI));
        }
    };

    @Override
    public void onDisable() {
        this.stopEating();
    }
}