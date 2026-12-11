package com.alan.clients.module.impl.player;

import com.alan.clients.component.impl.player.SlotComponent;
import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.NumberValue;
import java.util.List;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

/**
 * AutoBuff 公用底座：自动喝增益药水。
 * potionMask 位：0 速度 1 力量 2 跳跃 3 抗火 4 隐身；只喝没生效或快过期的。
 */
public abstract class AutoBuffBase extends Module {

    protected NumberValue delay;
    private final int potionMask;
    private long next;

    protected AutoBuffBase(int potionMaskDefault, double delayDefault) {
        this.potionMask = potionMaskDefault;
        this.delay = new NumberValue("Delay", this, delayDefault, 100.0, 5000.0, 50.0);
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.currentScreen != null || aEg.thePlayer.isUsingItem()
                || System.currentTimeMillis() < this.next) {
            return;
        }
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(slot);
            if (stack == null || !(stack.getItem() instanceof ItemPotion)) {
                continue;
            }
            List<PotionEffect> effects = ((ItemPotion) stack.getItem()).getEffects(stack);
            if (effects == null || effects.isEmpty()) {
                continue;
            }
            for (PotionEffect effect : effects) {
                int id = effect.getPotionID();
                if (!this.selected(id) || !this.needsRefresh(id)) {
                    continue;
                }
                SlotComponent.setSlot(slot);
                aEg.playerController.syncCurrentPlayItem();
                ItemStack held = SlotComponent.getItemStack();
                if (held != null) {
                    PacketUtil.send(new C08PacketPlayerBlockPlacement(held));
                    this.next = System.currentTimeMillis() + this.delay.wo().longValue();
                }
                return;
            }
        }
    };

    private boolean selected(int id) {
        if (id == Potion.moveSpeed.id) return (this.potionMask & 1) != 0;
        if (id == Potion.damageBoost.id) return (this.potionMask & 2) != 0;
        if (id == Potion.jump.id) return (this.potionMask & 4) != 0;
        if (id == Potion.fireResistance.id) return (this.potionMask & 8) != 0;
        if (id == Potion.invisibility.id) return (this.potionMask & 16) != 0;
        return false;
    }

    private boolean needsRefresh(int id) {
        if (!aEg.thePlayer.isPotionActive(id)) {
            return true;
        }
        PotionEffect active = aEg.thePlayer.getActivePotionEffect(Potion.potionTypes[id]);
        // 剩余 10 秒内就补，避免打架中途断效果
        return active != null && active.getDuration() < 200;
    }
}
