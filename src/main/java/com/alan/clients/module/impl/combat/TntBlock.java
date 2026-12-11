package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityTNTPrimed;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;

/** 附近 TNT 引信将尽时持续使用当前武器格挡，降低爆炸伤害。 */
@ModuleInfo(aliases = {"TntBlock"}, description = "低引信 TNT 自动格挡（Augustus 参考）", category = Category.COMBAT)
public final class TntBlock extends Module {
    private final NumberValue range = new NumberValue("Range", this, 8.2, 2.0, 16.0, 0.1);
    private final NumberValue maxFuse = new NumberValue("Max Fuse", this, 4.0, 0.0, 20.0, 1.0);
    private final NumberValue interval = new NumberValue("Interval (ms)", this, 100.0, 50.0, 500.0, 10.0);
    private final BooleanValue swordOnly = new BooleanValue("Sword Only", this, true);
    private long nextUse;

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now < this.nextUse) {
            return;
        }
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (held == null || this.swordOnly.wo() && !(held.getItem() instanceof ItemSword)) {
            return;
        }
        double maxRange = this.range.wo().doubleValue();
        int maxFuse = this.maxFuse.wo().intValue();
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (entity instanceof EntityTNTPrimed && ((EntityTNTPrimed) (entity)).fuse <= maxFuse
                    && aEg.thePlayer.getDistanceToEntity(((EntityTNTPrimed) (entity))) <= maxRange) {
                aEg.playerController.sendUseItem(aEg.thePlayer, aEg.theWorld, held);
                this.nextUse = now + this.interval.wo().longValue();
                return;
            }
        }
    };
}