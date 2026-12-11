package com.alan.clients.module.impl.player;

import com.alan.clients.component.impl.player.SlotComponent;
import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.util.List;
import net.minecraft.init.Items;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

/**
 * AutoHeal 公用底座：低血量自动吃金苹果 / 喝治疗药水。
 * Gapple = 只找金苹果；Potion = 只找治疗/再生药水；Both = 优先药水后苹果。
 * 用 C08 主动触发 useItem，避免依赖右键状态。
 */
public abstract class AutoHealBase extends Module {

    protected ModeValue mode;
    protected NumberValue health;
    protected NumberValue delay;

    protected AutoHealBase(String defaultMode, double healthDefault, double delayDefault) {
        this.mode = new ModeValue("Mode", this)
                .add(new SubMode("Gapple")).add(new SubMode("Potion")).add(new SubMode("Both"))
                .setDefault(defaultMode);
        this.health = new NumberValue("Health", this, healthDefault, 1.0, 20.0, 0.5);
        this.delay = new NumberValue("Delay", this, delayDefault, 100.0, 3000.0, 50.0);
    }

    private long nextUse;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.thePlayer.isUsingItem()
                || aEg.thePlayer.getHealth() > this.health.wo().floatValue()
                || System.currentTimeMillis() < this.nextUse) {
            return;
        }
        String current = this.mode.wo().getName();
        boolean allowGapple = !"Potion".equals(current);
        boolean allowPotion = !"Gapple".equals(current);

        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(slot);
            if (stack == null) {
                continue;
            }
            boolean use = false;
            if (allowGapple && stack.getItem() == Items.golden_apple) {
                use = true;
            } else if (allowPotion && stack.getItem() instanceof ItemPotion) {
                List<PotionEffect> effects = ((ItemPotion) stack.getItem()).getEffects(stack);
                if (effects != null) {
                    for (PotionEffect effect : effects) {
                        if (effect.getPotionID() == Potion.heal.id || effect.getPotionID() == Potion.regeneration.id) {
                            use = true;
                            break;
                        }
                    }
                }
            }
            if (!use) {
                continue;
            }

            SlotComponent.setSlot(slot);
            aEg.playerController.syncCurrentPlayItem();
            ItemStack held = SlotComponent.getItemStack();
            if (held != null) {
                PacketUtil.send(new C08PacketPlayerBlockPlacement(held));
                this.nextUse = System.currentTimeMillis() + this.delay.wo().longValue();
            }
            return;
        }
    };
}
