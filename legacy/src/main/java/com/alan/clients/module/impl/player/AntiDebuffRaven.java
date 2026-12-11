package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.potion.Potion;

/**
 * AntiDebuff，移植自 Raven：
 * 客户端移除失明/反胃（以及可选的负面药水）效果，视觉上立刻恢复。
 * 只是本地移除，服务端仍认为效果存在；减速类效果移除后可能因客户端更快而拉回，默认关闭。
 */
@ModuleInfo(aliases = {"AntiDebuff - Raven"}, description = "移除失明/反胃等负面效果（移植自 Raven）", category = Category.PLAYER)
public final class AntiDebuffRaven extends Module {

    private final BooleanValue removeBlindness = new BooleanValue("Remove Blindness", this, true);
    private final BooleanValue removeNausea = new BooleanValue("Remove Nausea", this, true);
    private final BooleanValue removeSideEffects = new BooleanValue("Remove Side Effects", this, false);

    private static final Potion[] SIDE_EFFECTS = {
            Potion.poison, Potion.wither, Potion.moveSlowdown, Potion.digSlowdown, Potion.weakness
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        // 药水效果不是每 tick 都变化，5 tick 检查一次足够
        if (aEg.thePlayer.ticksExisted % 5 != 0) {
            return;
        }
        if (this.removeBlindness.wo()) {
            aEg.thePlayer.removePotionEffect(Potion.blindness.getId());
        }
        if (this.removeNausea.wo()) {
            aEg.thePlayer.removePotionEffect(Potion.confusion.getId());
        }
        if (this.removeSideEffects.wo()) {
            for (Potion potion : SIDE_EFFECTS) {
                aEg.thePlayer.removePotionEffect(potion.getId());
            }
        }
    };
}
