package com.alan.clients.module.impl.player;

import com.alan.clients.component.impl.player.SlotComponent;
import com.alan.clients.module.Module;
import com.alan.clients.module.impl.combat.KillAura;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.init.Items;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;

/**
 * AutoHotbar 公用底座：根据场景自动切快捷栏。
 * Sword = 有目标且没拿剑时切最强剑；Gapple = 低血切金苹果；Block = 按住右键时切方块。
 */
public abstract class AutoHotbarBase extends Module {

    protected ModeValue mode;
    protected NumberValue range;
    protected NumberValue health;
    protected NumberValue delay;
    private int wait;

    protected AutoHotbarBase(String defaultMode, double rangeDefault, double healthDefault, double delayDefault) {
        this.mode = new ModeValue("Mode", this)
                .add(new SubMode("Sword")).add(new SubMode("Gapple")).add(new SubMode("Block"))
                .setDefault(defaultMode);
        this.range = new NumberValue("Range", this, rangeDefault, 2.0, 8.0, 0.5);
        this.health = new NumberValue("Health", this, healthDefault, 1.0, 20.0, 0.5);
        this.delay = new NumberValue("Delay", this, delayDefault, 1.0, 20.0, 1.0);
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.currentScreen != null) {
            return;
        }
        if (this.wait > 0) {
            this.wait--;
            return;
        }

        String current = this.mode.wo().getName();
        int desired = -1;
        ItemStack held = aEg.thePlayer.getHeldItem();

        if ("Sword".equals(current)) {
            KillAura aura = this.e(KillAura.class);
            boolean hasTarget = aura != null && aura.jE != null && !aura.jE.isDead
                    && aEg.thePlayer.getDistanceToEntity(aura.jE) <= this.range.wo().doubleValue();
            if (hasTarget && (held == null || !(held.getItem() instanceof ItemSword))) {
                double best = -1.0;
                for (int slot = 0; slot < 9; slot++) {
                    ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(slot);
                    if (stack == null || !(stack.getItem() instanceof ItemSword)) {
                        continue;
                    }
                    // 直接用剑的基础伤害，附魔带来的额外伤害交给服务端结算
                    double damage = ((ItemSword) stack.getItem()).getDamageVsEntity();
                    if (damage > best) {
                        best = damage;
                        desired = slot;
                    }
                }
            }
        } else if ("Gapple".equals(current)) {
            if (aEg.thePlayer.getHealth() <= this.health.wo().floatValue()
                    && (held == null || held.getItem() != Items.golden_apple)) {
                desired = find(Items.golden_apple);
            }
        } else if (aEg.gameSettings.cgI.isKeyDown() && !aEg.thePlayer.isUsingItem()
                && (held == null || (!(held.getItem() instanceof ItemBlock)
                && !(held.getItem() instanceof ItemFood)
                && !(held.getItem() instanceof ItemPotion)
                && !(held.getItem() instanceof ItemBow)))) {
            for (int slot = 0; slot < 9; slot++) {
                ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(slot);
                if (stack != null && stack.getItem() instanceof ItemBlock && stack.stackSize > 0) {
                    desired = slot;
                    break;
                }
            }
        }

        if (desired >= 0 && desired != aEg.thePlayer.inventory.currentItem) {
            SlotComponent.setSlot(desired);
            this.wait = this.delay.wo().intValue();
        }
    };

    private int find(net.minecraft.item.Item item) {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(slot);
            if (stack != null && stack.getItem() == item) {
                return slot;
            }
        }
        return -1;
    }
}
