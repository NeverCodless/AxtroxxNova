package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.util.EnumParticleTypes;

/**
 * AttackEffects，移植自 Augustus：
 * 命中目标时在目标位置发射指定粒子，支持每粒子计数与暴击不过滤。
 */
@ModuleInfo(aliases = {"AttackEffects - Augustus"}, description = "命中粒子特效（移植自 Augustus）", category = Category.RENDER)
public final class AttackEffectsAugustus extends Module {

    private final NumberValue crit = new NumberValue("Crit Count", this, 5.0, 1.0, 20.0, 1.0);
    private final NumberValue hit = new NumberValue("Hit Count", this, 3.0, 1.0, 20.0, 1.0);
    private final NumberValue magic = new NumberValue("Magic Count", this, 2.0, 1.0, 20.0, 1.0);
    private final NumberValue flame = new NumberValue("Flame Count", this, 2.0, 1.0, 20.0, 1.0);
    private final NumberValue soulFire = new NumberValue("Soul Fire Count", this, 2.0, 1.0, 20.0, 1.0);

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (aEg.thePlayer == null || event.getLiving() == null || event.isCancelled()) {
            return;
        }
        emit(event.getLiving(), EnumParticleTypes.CRIT_MAGIC, this.crit.wo().intValue());
        emit(event.getLiving(), EnumParticleTypes.CRIT, this.hit.wo().intValue());
        emit(event.getLiving(), EnumParticleTypes.SMOKE_NORMAL, this.magic.wo().intValue());
        emit(event.getLiving(), EnumParticleTypes.FLAME, this.flame.wo().intValue());
        emit(event.getLiving(), EnumParticleTypes.SMOKE_NORMAL, this.soulFire.wo().intValue());
    };

    private void emit(net.minecraft.entity.EntityLivingBase living, EnumParticleTypes type, int count) {
        if (aEg.effectRenderer == null) {
            return;
        }
        for (int i = 0; i < count; ++i) {
            try {
                aEg.effectRenderer.emitParticleAtEntity(living, type);
            } catch (Exception ignored) {
            }
        }
    }
}
