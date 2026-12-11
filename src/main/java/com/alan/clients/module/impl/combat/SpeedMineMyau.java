package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.util.MovingObjectPosition;

/**
 * SpeedMine，移植自 Myau：
 * 每 tick 把 blockHitDelay 压到 Delay+1，并在正在挖掘时给 curBlockDamageMP 一个下限（0.3 * Speed%），
 * 相当于更快的方块破坏进度。创造模式直接跳过（参考同样跳过）。
 * 只操作 PlayerControllerMP 的公开字段，不依赖 mixin accessor。
 */
@ModuleInfo(aliases = {"SpeedMine - Myau"}, description = "快速挖掘（移植自 Myau）", category = Category.COMBAT)
public final class SpeedMineMyau extends Module {

    private final NumberValue speed = new NumberValue("Speed", this, 15.0, 0.0, 100.0, 1.0);
    private final NumberValue delay = new NumberValue("Delay", this, 0.0, 0.0, 4.0, 1.0);

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.playerController == null) {
            return;
        }
        // 创造模式秒破，不需要也不应改进度
        if (aEg.playerController.isInCreativeMode()) {
            return;
        }
        if (aEg.objectMouseOver == null || aEg.objectMouseOver.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            return;
        }
        int maxDelay = this.delay.wo().intValue() + 1;
        if (aEg.playerController.blockHitDelay > maxDelay) {
            aEg.playerController.blockHitDelay = maxDelay;
        }
        if (aEg.playerController.isHittingBlock) {
            // 参考的 0.3 * speed% 是每个 tick 的进度下限，不是瞬时破坏
            float floor = 0.3F * (this.speed.wo().floatValue() / 100.0F);
            if (aEg.playerController.curBlockDamageMP < floor) {
                aEg.playerController.curBlockDamageMP = floor;
            }
        }
    };
}
