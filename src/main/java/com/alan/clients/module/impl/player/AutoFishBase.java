package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.projectile.EntityFishHook;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;

/**
 * AutoFish 公用底座：自动收杆 + 自动抛竿。
 * 咬钩判定用鱼漂的瞬时速度，不依赖声音事件，静音也能用。
 */
public abstract class AutoFishBase extends Module {

    protected NumberValue sensitivity;
    protected NumberValue recastDelay;
    protected BooleanValue autoCast;
    private long next;

    protected AutoFishBase(double sensitivityDefault, double recastDefault, boolean autoCastDefault) {
        this.sensitivity = new NumberValue("Sensitivity", this, sensitivityDefault, 0.01, 0.5, 0.01);
        this.recastDelay = new NumberValue("Recast Delay", this, recastDefault, 100.0, 3000.0, 50.0);
        this.autoCast = new BooleanValue("Auto Cast", this, autoCastDefault);
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.currentScreen != null) {
            return;
        }
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (held == null || held.getItem() != Items.fishing_rod || System.currentTimeMillis() < this.next) {
            return;
        }

        EntityFishHook hook = aEg.thePlayer.fishEntity;
        if (hook == null) {
            if (this.autoCast.wo()) {
                use(held);
            }
            return;
        }

        // 咬钩瞬间鱼漂会有一个明显的速度突变，水平和竖直都要看
        double threshold = this.sensitivity.wo().doubleValue();
        boolean bite = Math.abs(hook.motionY) > threshold
                || hook.motionX * hook.motionX + hook.motionZ * hook.motionZ > threshold * threshold;
        if (bite) {
            use(held);
        }
    };

    private void use(ItemStack stack) {
        PacketUtil.send(new C08PacketPlayerBlockPlacement(stack));
        this.next = System.currentTimeMillis() + this.recastDelay.wo().longValue();
    }
}
