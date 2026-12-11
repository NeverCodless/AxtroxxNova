package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.HitSlowDownEvent;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Reduce，移植自 RavenB4：
 * 攻击减速时按 Chance 决定是否把水平 motion 乘 attackReduction% 并关闭疾跑；
 * 未命中概率则只乘 0.6，不关闭疾跑。
 */
@ModuleInfo(aliases = {"Reduce - RavenB4"}, description = "攻击时主动减速（移植自 RavenB4）", category = Category.COMBAT)
public final class ReduceRavenB4 extends Module {

    private final NumberValue attackReduction = new NumberValue("Attack reduction", this, 20.0, 0.0, 100.0, 1.0);
    private final NumberValue chance = new NumberValue("Chance", this, 100.0, 0.0, 100.0, 1.0);

    @EventLink
    public final Listener<HitSlowDownEvent> onHitSlowDown = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (ThreadLocalRandom.current().nextDouble(100.0) >= this.chance.wo().doubleValue()) {
            aEg.thePlayer.motionX *= 0.6;
            aEg.thePlayer.motionZ *= 0.6;
            return;
        }
        double factor = (100.0 - this.attackReduction.wo().doubleValue()) / 100.0;
        aEg.thePlayer.motionX *= factor;
        aEg.thePlayer.motionZ *= factor;
        aEg.thePlayer.setSprinting(false);
    };
}