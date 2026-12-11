package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.util.BlockPos;

/**
 * KillEffects，移植自 Augustus（简化版）：
 * 记录最近攻击的目标，若其在 2 秒内死亡，则在死亡位置生成一道闪电作为击杀特效。
 * 源中的龙死/火焰音效与逐粒子配置未复刻。
 */
@ModuleInfo(aliases = {"KillEffects - Augustus"}, description = "击杀闪电特效（移植自 Augustus）", category = Category.RENDER)
public final class KillEffectsAugustus extends Module {

    private final BooleanValue flash = new BooleanValue("Flash", this, true);
    // 击杀音效（对齐参考）：龙死广播音 + 火焰弹音效
    private final BooleanValue dragonDeathSound = new BooleanValue("Dragon Death Sound", this, true);
    private final BooleanValue fireSound = new BooleanValue("Fire Sound", this, true);

    private EntityLivingBase lastAttacked;
    private EntityLivingBase lastKilled;
    private long lastAttackAt;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (event.getLiving() != null) {
            this.lastAttacked = event.getLiving();
            this.lastAttackAt = System.currentTimeMillis();
        }
    };

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || this.lastAttacked == null
                || this.lastAttacked == this.lastKilled
                || System.currentTimeMillis() - this.lastAttackAt > 2000L) {
            return;
        }
        boolean dead = !this.lastAttacked.isEntityAlive() || !aEg.theWorld.loadedEntityList.contains(this.lastAttacked);
        if (!dead) {
            return;
        }
        this.lastKilled = this.lastAttacked;
        double x = this.lastAttacked.posX;
        double y = this.lastAttacked.posY;
        double z = this.lastAttacked.posZ;
        if (this.flash.wo()) {
            aEg.theWorld.addWeatherEffect(new EntityLightningBolt(aEg.theWorld, x, y, z));
        }
        if (this.dragonDeathSound.wo()) {
            // 1018 = 末影龙死亡广播音
            aEg.theWorld.playBroadcastSound(1018, new BlockPos(x, y, z), 0);
        }
        if (this.fireSound.wo()) {
            aEg.theWorld.playSound(x, y, z, "item.fireCharge.use", 1.0F, 0.7F, false);
        }
    };

    @Override
    public void onDisable() {
        this.lastAttacked = null;
        this.lastKilled = null;
    }
}
