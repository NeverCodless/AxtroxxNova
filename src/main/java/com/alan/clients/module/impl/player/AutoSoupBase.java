package com.alan.clients.module.impl.player;

import com.alan.clients.component.impl.player.SlotComponent;
import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.item.ItemSoup;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;

/**
 * AutoSoup 公用底座：1.8 经典自动喝蘑菇汤。
 * 低血时从快捷栏找汤，切槽后发 C08 使用；汤碗的回收交给服务端物品逻辑。
 */
public abstract class AutoSoupBase extends Module {

    protected NumberValue health;
    protected NumberValue delay;
    private long next;

    protected AutoSoupBase(double healthDefault, double delayDefault) {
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
            if (stack == null || !(stack.getItem() instanceof ItemSoup)) {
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
