package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.network.play.client.C02PacketUseEntity;

/**
 * AutoWeapon，移植自 MoonLight：
 * 发出攻击包的瞬间切到快捷栏里伤害最高的剑（基础伤害 + 锋利 1.25/级），再重发攻击。
 * 原版用 getAttributeModifiers 取伤害，此 jar 部分物品取不到（见 AutoHotbar 的教训），
 * 改用 ItemSword.getDamageVsEntity()。另加 Keep Rod：持竿时不抢槽，保住 RodAimbot 的甩竿流程。
 */
@ModuleInfo(aliases = {"AutoWeapon - MoonLight"}, description = "攻击时自动切最强的剑（移植自 MoonLight）", category = Category.COMBAT)
public final class AutoWeaponMoonLight extends Module {

    private final BooleanValue keepRod = new BooleanValue("Keep Rod", this, true);

    @EventLink
    public final Listener<PacketSendEvent> onSend = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (!(event.dq() instanceof C02PacketUseEntity)
                || ((C02PacketUseEntity) (event.dq())).getAction() != C02PacketUseEntity.Action.ATTACK) {
            return;
        }
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (this.keepRod.wo() && held != null && held.getItem() == Items.fishing_rod) {
            return;
        }
        int bestSlot = -1;
        double bestDamage = -1.0;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = aEg.thePlayer.inventory.mainInventory[i];
            if (stack == null || !(stack.getItem() instanceof ItemSword)) {
                continue;
            }
            double damage = ((ItemSword) (stack.getItem())).getDamageVsEntity()
                    + 1.25 * EnchantmentHelper.getEnchantmentLevel(Enchantment.sharpness.effectId, stack);
            if (damage > bestDamage) {
                bestDamage = damage;
                bestSlot = i;
            }
        }
        if (bestSlot == -1 || bestSlot == aEg.thePlayer.inventory.currentItem) {
            return;
        }
        Entity target = ((C02PacketUseEntity) (event.dq())).getEntityFromWorld(aEg.theWorld);
        if (target == null) {
            return;
        }
        // 攻击包由 clickMouse/KillAura 在主线程发出，事件在调用线程派发，这里可以安全切槽。
        // 必须真改 currentItem 并同步 C09，静默切槽下一 tick 就会被重置（AutoSwap 的教训）。
        aEg.thePlayer.inventory.currentItem = bestSlot;
        aEg.playerController.syncCurrentPlayItem();
        event.setCancelled(true);
        PacketUtil.sendNoEvent(new C02PacketUseEntity(target, C02PacketUseEntity.Action.ATTACK));
    };
}