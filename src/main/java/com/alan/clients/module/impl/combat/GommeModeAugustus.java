package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;

/**
 * GommeMode，移植自 Augustus：
 * 攻击过的目标 hurtTime>=6（服务端确认受伤）后，若当前没在吃东西/格挡/挖方块，
 * 自动切到 hotbar 里伤害最高的剑；没有剑时退而选第一把斧。
 * SilentSlotSwitching 用真实 currentItem + syncCurrentPlayItem 近似。
 */
@ModuleInfo(aliases = {"GommeMode - Augustus"}, description = "受伤确认后切武器（移植自 Augustus）", category = Category.COMBAT)
public final class GommeModeAugustus extends Module {

    private final BooleanValue silentSlotSwitching = new BooleanValue("Silent Slot Switching", this, true);

    private EntityLivingBase lastAttacked;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (event.getLiving() != null) {
            this.lastAttacked = event.getLiving();
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || this.lastAttacked == null) {
            return;
        }
        if (this.lastAttacked.hurtTime < 6) {
            this.lastAttacked = null;
            return;
        }
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (held != null && !(held.getItem() instanceof ItemSword) && aEg.thePlayer.isUsingItem()
                || aEg.playerController.isHittingBlock) {
            return;
        }
        int bestSword = -1;
        float bestDamage = -1.0F;
        int firstAxe = -1;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = aEg.thePlayer.inventory.mainInventory[i];
            if (stack == null) {
                continue;
            }
            if (stack.getItem() instanceof ItemSword && ((ItemSword) (stack.getItem())).attackDamage > bestDamage) {
                bestDamage = ((ItemSword) (stack.getItem())).attackDamage;
                bestSword = i;
            } else if (stack.getItem() instanceof ItemAxe && firstAxe == -1) {
                firstAxe = i;
            }
        }
        int slot = bestSword != -1 ? bestSword : firstAxe;
        if (slot != -1 && slot != aEg.thePlayer.inventory.currentItem) {
            aEg.thePlayer.inventory.currentItem = slot;
            if (this.silentSlotSwitching.wo()) {
                aEg.playerController.syncCurrentPlayItem();
            }
        }
        this.lastAttacked = null;
    };

    @Override
    public void onDisable() {
        this.lastAttacked = null;
    }
}