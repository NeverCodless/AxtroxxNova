package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.BoundsNumberValue;
import net.minecraft.entity.Entity;

/** 用 X/Y/Z 范围限制战斗目标；Reverse 时只选区域外目标。 */
@ModuleInfo(aliases = {"TargetArea"}, description = "战斗目标区域过滤（Augustus 参考）", category = Category.COMBAT)
public final class TargetArea extends Module {
    private static TargetArea instance;
    private final BoundsNumberValue x = new BoundsNumberValue("X", this, -1000, 1000, -30000000, 30000000, 1);
    private final BoundsNumberValue y = new BoundsNumberValue("Y", this, 0, 255, 0, 255, 1);
    private final BoundsNumberValue z = new BoundsNumberValue("Z", this, -1000, 1000, -30000000, 30000000, 1);
    private final BooleanValue reverse = new BooleanValue("Reverse", this, false);

    public static boolean shouldTarget(Entity entity) {
        if (instance == null || !instance.isEnabled()) {
            return true;
        }
        boolean inside = entity.posX >= instance.x.wo().doubleValue() && entity.posX <= instance.x.wA().doubleValue()
                && entity.posY >= instance.y.wo().doubleValue() && entity.posY <= instance.y.wA().doubleValue()
                && entity.posZ >= instance.z.wo().doubleValue() && entity.posZ <= instance.z.wA().doubleValue();
        return inside != instance.reverse.wo();
    }

    @Override
    public void onEnable() {
        instance = this;
    }

    @Override
    public void onDisable() {
        if (instance == this) {
            instance = null;
        }
    }
}