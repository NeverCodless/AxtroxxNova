package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumParticleTypes;

/**
 * HitParticles，移植自 Raven：
 * 攻击命中时在目标身上撒一把粒子，纯客户端效果。
 */
@ModuleInfo(aliases = {"HitParticles - Raven"}, description = "攻击命中粒子（移植自 Raven）", category = Category.RENDER)
public final class HitParticlesRaven extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Crit"))
            .add(new SubMode("Flame"))
            .add(new SubMode("Heart"))
            .add(new SubMode("Smoke"))
            .setDefault("Crit");

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        EntityLivingBase target = event.getLiving();
        if (target == null || aEg.theWorld == null || target == aEg.thePlayer) {
            return;
        }
        EnumParticleTypes particle = this.particleFor(this.mode.wo().getName());
        if (particle == null) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        // 以目标身体中心为原点撒 10 枚，命中部位视觉上更自然
        double cx = target.posX;
        double cy = target.posY + target.height / 2.0;
        double cz = target.posZ;
        for (int i = 0; i < 10; i++) {
            double x = cx + (random.nextDouble() - 0.5) * 0.7;
            double y = cy + (random.nextDouble() - 0.5) * 0.7;
            double z = cz + (random.nextDouble() - 0.5) * 0.7;
            aEg.theWorld.spawnParticle(particle, x, y, z,
                    (random.nextDouble() - 0.5) * 0.2, random.nextDouble() * 0.2, (random.nextDouble() - 0.5) * 0.2);
        }
    };

    private EnumParticleTypes particleFor(String name) {
        switch (name) {
            case "Crit":
                return EnumParticleTypes.CRIT;
            case "Flame":
                return EnumParticleTypes.FLAME;
            case "Heart":
                return EnumParticleTypes.HEART;
            case "Smoke":
                return EnumParticleTypes.SMOKE_NORMAL;
            default:
                return null;
        }
    }
}
