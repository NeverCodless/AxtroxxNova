package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.List;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.l;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

/**
 * AutoPot，移植自 Augustus：
 * 低血量/缺少再生或速度时自动扔喷溅药水。Instant 用 C09+C05(pitch90)+C08+C09 纯发包，
 * 不改客户端 currentItem；非 Instant 用真实切槽+sendUseItem。可背包模式（先交换到 hotbar 8）。
 * 源的随机点击延迟/链式治疗预测未复刻，保留 1 秒冷却与核心药水选择。
 */
@ModuleInfo(aliases = {"AutoPot - Augustus"}, description = "自动喷溅药水（移植自 Augustus）", category = Category.COMBAT)
public final class AutoPotAugustus extends Module {

    private final NumberValue healHealth = new NumberValue("Heal Health", this, 14.0, 2.0, 20.0, 1.0);
    private final BooleanValue instant = new BooleanValue("Instant", this, true);
    private final BooleanValue silentSlotSwitching = new BooleanValue("Silent Slot Switching", this, true);
    private final BooleanValue hotbarOnly = new BooleanValue("Hotbar Only", this, true);
    private final BooleanValue inInventory = new BooleanValue("In Inventory", this, false);
    private final BooleanValue notWhileKillAura = new BooleanValue("Not while KillAura", this, true);
    private final BooleanValue heal = new BooleanValue("Health", this, true);
    private final BooleanValue regeneration = new BooleanValue("Regeneration", this, true);
    private final BooleanValue speed = new BooleanValue("Speed", this, true);
    private final BooleanValue allPositive = new BooleanValue("All Positive", this, false);

    private long lastThrow;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                && !(this.inInventory.wo() && aEg.currentScreen instanceof GuiInventory)
                || aEg.thePlayer.isUsingItem() || System.currentTimeMillis() - this.lastThrow < 1000L) {
            return;
        }
        KillAura aura = this.e(KillAura.class);
        if (this.notWhileKillAura.wo() && aura != null && aura.isEnabled() && aura.jE != null) {
            return;
        }
        int slot = this.findPotionSlot();
        if (slot == -1) {
            return;
        }
        ItemStack stack = aEg.thePlayer.inventoryContainer.getSlot(slot).getStack();
        if (stack == null) {
            return;
        }
        this.lastThrow = System.currentTimeMillis();
        if (slot >= 36) {
            this.throwFromHotbar(slot - 36, stack);
        } else {
            aEg.playerController.windowClick(aEg.thePlayer.inventoryContainer.windowId, slot, 8, 2, aEg.thePlayer);
            ItemStack swapped = aEg.thePlayer.inventoryContainer.getSlot(44).getStack();
            this.throwFromHotbar(8, swapped);
            aEg.playerController.windowClick(aEg.thePlayer.inventoryContainer.windowId, slot, 8, 2, aEg.thePlayer);
        }
    };

    private int findPotionSlot() {
        int start = this.hotbarOnly.wo() ? 36 : 9;
        int end = this.hotbarOnly.wo() ? 45 : aEg.thePlayer.inventoryContainer.inventorySlots.size();
        int best = -1;
        int bestAmplifier = -1;
        int bestDuration = -1;
        for (int i = start; i < end; i++) {
            ItemStack stack = aEg.thePlayer.inventoryContainer.getSlot(i).getStack();
            if (stack == null || !(stack.getItem() instanceof ItemPotion potion) || !ItemPotion.isSplash(stack.getMetadata())) {
                continue;
            }
            List<PotionEffect> effects = potion.getEffects(stack);
            if (effects == null || effects.isEmpty()) {
                continue;
            }
            PotionEffect effect = effects.get(0);
            if (!this.wanted(effect)) {
                continue;
            }
            if (effect.getAmplifier() > bestAmplifier || effect.getAmplifier() == bestAmplifier && effect.getDuration() > bestDuration) {
                best = i;
                bestAmplifier = effect.getAmplifier();
                bestDuration = effect.getDuration();
            }
        }
        return best;
    }

    private boolean wanted(PotionEffect effect) {
        int id = effect.getPotionID();
        if (id == Potion.heal.id) {
            return this.heal.wo() && aEg.thePlayer.getHealth() < this.healHealth.wo().doubleValue();
        }
        if (id == Potion.regeneration.id) {
            return this.regeneration.wo() && !aEg.thePlayer.isPotionActive(Potion.regeneration);
        }
        if (id == Potion.moveSpeed.id) {
            return this.speed.wo() && !aEg.thePlayer.isPotionActive(Potion.moveSpeed);
        }
        return this.allPositive.wo() && Potion.potionTypes[id] != null && !Potion.potionTypes[id].isBadEffect()
                && !aEg.thePlayer.isPotionActive(id);
    }

    private void throwFromHotbar(int slot, ItemStack stack) {
        if (stack == null) {
            return;
        }
        int previous = aEg.thePlayer.inventory.currentItem;
        if (this.instant.wo() && this.silentSlotSwitching.wo()) {
            if (previous != slot) {
                PacketUtil.sendNoEvent(new l(slot));
            }
            PacketUtil.sendNoEvent(new C03PacketPlayer.C05PacketPlayerLook(aEg.thePlayer.pl, 90.0F, aEg.thePlayer.onGround));
            PacketUtil.sendNoEvent(new C08PacketPlayerBlockPlacement(stack));
            if (previous != slot) {
                PacketUtil.sendNoEvent(new l(previous));
            }
        } else {
            aEg.thePlayer.inventory.currentItem = slot;
            aEg.playerController.syncCurrentPlayItem();
            aEg.playerController.sendUseItem(aEg.thePlayer, aEg.theWorld, stack);
            aEg.thePlayer.inventory.currentItem = previous;
            aEg.playerController.syncCurrentPlayItem();
        }
    }
}