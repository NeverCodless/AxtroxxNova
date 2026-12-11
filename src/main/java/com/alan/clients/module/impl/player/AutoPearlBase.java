package com.alan.clients.module.impl.player;

import com.alan.clients.component.impl.player.SlotComponent;
import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;

/**
 * AutoPearl 公用底座：低血自动扔末影珍珠拉开距离。
 * 珍珠沿当前视角方向飞出，不做自动瞄准，避免把珍珠扔到墙上。
 */
public abstract class AutoPearlBase extends Module {

    protected NumberValue health;
    protected NumberValue delay;
    private long next;

    protected AutoPearlBase(double healthDefault, double delayDefault) {
        this.health = new NumberValue("Health", this, healthDefault, 1.0, 20.0, 0.5);
        this.delay = new NumberValue("Delay", this, delayDefault, 100.0, 3000.0, 50.0);
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.currentScreen != null
                || aEg.thePlayer.getHealth() > this.health.wo().floatValue()
                || System.currentTimeMillis() < this.next) {
            return;
        }
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(slot);
            if (stack == null || stack.getItem() != Items.ender_pearl) {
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
    };
}
