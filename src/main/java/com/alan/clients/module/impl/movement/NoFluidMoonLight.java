package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PostMotionEvent;
import com.alan.clients.value.impl.BooleanValue;

/**
 * NoFluid，移植自 MoonLight：
 * MoonLight 直接在 EntityLivingBase / World 里改写液体判定，本客户端没有对应 Mixin，
 * 这里用速度补偿近似：移动结束后把液体阻力乘回去，水面/岩浆里保持接近陆地的水平速度。
 * 只补偿水平方向，垂直浮沉仍交给原版，避免出现“水上悬浮”的异常。
 */
@ModuleInfo(aliases = {"NoFluid - MoonLight"}, description = "减少水中/岩浆减速（移植自 MoonLight）", category = Category.MOVEMENT)
public final class NoFluidMoonLight extends Module {

    private final BooleanValue water = new BooleanValue("Water", this, true);
    private final BooleanValue lava = new BooleanValue("Lava", this, true);

    @EventLink
    public final Listener<PostMotionEvent> onPostMotion = event -> {
        // 原版水中每 tick 水平速度乘 0.8，这里乘倒数还原
        if (this.water.wo() && aEg.thePlayer.isInWater() && !aEg.thePlayer.capabilities.isFlying) {
            aEg.thePlayer.motionX *= 1.25;
            aEg.thePlayer.motionZ *= 1.25;
        }
        // 岩浆阻力约 0.5，同样做倒数补偿；不补垂直，防止直接“站”在岩浆上
        if (this.lava.wo() && aEg.thePlayer.isInLava() && !aEg.thePlayer.capabilities.isFlying) {
            aEg.thePlayer.motionX *= 2.0;
            aEg.thePlayer.motionZ *= 2.0;
        }
    };
}
