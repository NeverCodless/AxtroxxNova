package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;

/**
 * DelayRemover，移植自 RavenB4：
 * 1.7 hitreg 把 leftClickCounter 清零；Remove jump ticks 把 jumpTicks 压到 3。
 * 本 jar 两个字段都是 public，直接写，不需要反射。
 */
@ModuleInfo(aliases = {"DelayRemover - RavenB4"}, description = "清除攻击/跳跃延迟（移植自 RavenB4）", category = Category.COMBAT)
public final class DelayRemoverRavenB4 extends Module {

    private final BooleanValue hitreg = new BooleanValue("1.7 hitreg", this, true);
    private final BooleanValue removeJumpTicks = new BooleanValue("Remove jump ticks", this, true);

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (this.hitreg.wo()) {
            aEg.leftClickCounter = 0;
        }
        if (this.removeJumpTicks.wo() && aEg.thePlayer.jumpTicks > 3) {
            aEg.thePlayer.jumpTicks = 3;
        }
    };
}