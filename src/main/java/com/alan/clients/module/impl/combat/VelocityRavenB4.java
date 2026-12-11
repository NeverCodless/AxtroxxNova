package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.settings.GameSettings;

/**
 * Velocity，移植自 RavenB4：
 * 受击当 tick（hurtTime==maxHurtTime）按 Chance 缩放水平/垂直 motion；可只在锁定目标时启用，
 * 按 S 时禁用，AntiKnockback - RavenB4 开启时让位。与 Augustus 的改 S12 包模式不同。
 */
@ModuleInfo(aliases = {"Velocity - RavenB4"}, description = "受击速度缩放（移植自 RavenB4）", category = Category.COMBAT)
public final class VelocityRavenB4 extends Module {

    private final NumberValue horizontal = new NumberValue("Horizontal", this, 100.0, 0.0, 200.0, 1.0);
    private final NumberValue vertical = new NumberValue("Vertical", this, 100.0, 0.0, 200.0, 1.0);
    private final NumberValue chance = new NumberValue("Chance", this, 100.0, 0.0, 100.0, 1.0);
    private final BooleanValue onlyWhileTargeting = new BooleanValue("Only while targeting", this, false);
    private final BooleanValue disableWhileHoldingS = new BooleanValue("Disable while holding S", this, true);

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.thePlayer.maxHurtTime <= 0
                || aEg.thePlayer.hurtTime != aEg.thePlayer.maxHurtTime) {
            return;
        }
        AntiKnockbackRavenB4 antiKB = this.e(AntiKnockbackRavenB4.class);
        if (antiKB != null && antiKB.isEnabled()) {
            return;
        }
        if (this.onlyWhileTargeting.wo()) {
            KillAura aura = this.e(KillAura.class);
            if (aura == null || !aura.isEnabled() || aura.jE == null) {
                return;
            }
        }
        if (this.disableWhileHoldingS.wo() && GameSettings.isKeyDown(aEg.gameSettings.keyBindBack)) {
            return;
        }
        if (ThreadLocalRandom.current().nextDouble(100.0) >= this.chance.wo().doubleValue()) {
            return;
        }
        aEg.thePlayer.motionX *= this.horizontal.wo().doubleValue() / 100.0;
        aEg.thePlayer.motionZ *= this.horizontal.wo().doubleValue() / 100.0;
        aEg.thePlayer.motionY *= this.vertical.wo().doubleValue() / 100.0;
    };
}