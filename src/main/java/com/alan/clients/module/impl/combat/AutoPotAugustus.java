package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.BoundsNumberValue;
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

    private static final int CATEGORY_HEAL = 0;
    private static final int CATEGORY_REGEN = 1;
    private static final int CATEGORY_SPEED = 2;
    private static final int CATEGORY_OTHER = 3;

    private final NumberValue healHealth = new NumberValue("Heal Health", this, 14.0, 2.0, 20.0, 1.0);
    // 参考实现的“随机点击延迟”：两次投掷之间取区间随机，避免固定节奏
    private final BoundsNumberValue cooldown = new BoundsNumberValue("Cooldown (ms)", this, 800, 1200, 0, 5000, 50);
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
                || aEg.thePlayer.isUsingItem() || System.currentTimeMillis() - this.lastThrow < this.cooldown.wv().longValue()) {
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
        // 先确定本轮需要的药效类别，再在同类里选最强/最久；
        // 跨类别比较 amplifier 会让“加速药 amplifier 高”压过“治疗药”，导致低血不治疗（参考是分类选的）
        int category = this.requiredCategory();
        int best = -1;
        int bestAmplifier = -1;
        int bestDuration = -1;
        for (int i = start; i < end; i++) {
            ItemStack stack = aEg.thePlayer.inventoryContainer.getSlot(i).getStack();
            if (stack == null || !(stack.getItem() instanceof ItemPotion) || !ItemPotion.isSplash(stack.getMetadata())) {
                continue;
            }
            List<PotionEffect> effects = ((ItemPotion) (stack.getItem())).getEffects(stack);
            if (effects == null || effects.isEmpty()) {
                continue;
            }
            PotionEffect effect = effects.get(0);
            if (!this.wanted(effect)) {
                continue;
            }
            if (this.effectCategory(effect) != category) {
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

    /** 本轮需要的类别：治疗 > 再生 > 速度 > 其它正面效果。 */
    private int requiredCategory() {
        if (this.heal.wo() && aEg.thePlayer.getHealth() < this.healHealth.wo().doubleValue()) {
            return CATEGORY_HEAL;
        }
        if (this.regeneration.wo() && !aEg.thePlayer.isPotionActive(Potion.regeneration)) {
            return CATEGORY_REGEN;
        }
        if (this.speed.wo() && !aEg.thePlayer.isPotionActive(Potion.moveSpeed)) {
            return CATEGORY_SPEED;
        }
        return CATEGORY_OTHER;
    }

    private int effectCategory(PotionEffect effect) {
        int id = effect.getPotionID();
        if (id == Potion.heal.id) {
            return CATEGORY_HEAL;
        }
        if (id == Potion.regeneration.id) {
            return CATEGORY_REGEN;
        }
        if (id == Potion.moveSpeed.id) {
            return CATEGORY_SPEED;
        }
        return CATEGORY_OTHER;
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
        return this.allPositive.wo() && id >= 0 && id < Potion.potionTypes.length
                && Potion.potionTypes[id] != null && !Potion.potionTypes[id].isBadEffect()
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
            try {
                aEg.playerController.sendUseItem(aEg.thePlayer, aEg.theWorld, stack);
            } finally {
                // 无论发送是否抛错都要还原手持槽，避免玩家手上物品被留在药水槽
                aEg.thePlayer.inventory.currentItem = previous;
                aEg.playerController.syncCurrentPlayItem();
            }
        }
    }

    @Override
    public void onDisable() {
        // 关闭时确保手持槽与服务端一致（避免异常路径留下药水在手）
        if (aEg.thePlayer != null && aEg.playerController != null) {
            aEg.playerController.syncCurrentPlayItem();
        }
    }
}