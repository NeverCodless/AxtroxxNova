package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.util.EnumParticleTypes;

/**
 * FlameTrail，移植自 Raven：
 * 移动时在身后每 tick 补两枚火焰粒子，纯客户端效果，不发包。
 */
@ModuleInfo(aliases = {"FlameTrail - Raven"}, description = "移动火焰拖尾（移植自 Raven）", category = Category.RENDER)
public final class FlameTrailRaven extends Module {

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        double motionSq = aEg.thePlayer.motionX * aEg.thePlayer.motionX
                + aEg.thePlayer.motionZ * aEg.thePlayer.motionZ;
        // 站着不动不刷粒子
        if (motionSq < 0.0004) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < 2; i++) {
            double x = aEg.thePlayer.posX - aEg.thePlayer.motionX * 2.0 + (random.nextDouble() - 0.5) * 0.4;
            double y = aEg.thePlayer.posY + 0.1 + random.nextDouble() * 0.3;
            double z = aEg.thePlayer.posZ - aEg.thePlayer.motionZ * 2.0 + (random.nextDouble() - 0.5) * 0.4;
            aEg.theWorld.spawnParticle(EnumParticleTypes.FLAME, x, y, z, 0.0, 0.0, 0.0);
        }
    };
}
