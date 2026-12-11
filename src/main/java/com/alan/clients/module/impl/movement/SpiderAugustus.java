package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.value.impl.NumberValue;

/**
 * Spider，移植自 Augustus：
 * 贴墙（水平方向被挡住）时按 `Timer` 加速全局 tick 速度，从而更快地“蹭”上墙；
 * 离开墙面立即恢复 1.0。
 * 与既有 `Spider - NightX`（按模式给 motionY 实现徒手爬墙）来源不同，按“按来源保留变体”并存。
 * 参考还含 Motion/Jump/Position/Verus/BoundingBox 五种爬墙模式，其中 BoundingBox 依赖其方块碰撞箱改写（Nova 无对应原语），未复刻。
 * 注意：timerSpeed 是持久全局状态，离开墙面与关闭模块时都必须复位为 1.0。
 */
@ModuleInfo(aliases = {"Spider - Augustus"}, description = "加速贴墙（移植自 Augustus）", category = Category.MOVEMENT)
public final class SpiderAugustus extends Module {

    private final NumberValue timer = new NumberValue("Timer", this, 1.0, 0.1, 2.0, 0.1);

    private boolean timerModified;

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.canClimbWall()) {
            aEg.timer.dzD = Math.max(0.1F, this.timer.wo().floatValue());
            this.timerModified = true;
        } else if (this.timerModified) {
            aEg.timer.dzD = 1.0F;
            this.timerModified = false;
        }
    };

    private boolean canClimbWall() {
        return aEg.thePlayer.isCollidedHorizontally
                && !aEg.thePlayer.isOnLadder()
                && !aEg.thePlayer.isInWater()
                && !aEg.thePlayer.isInLava();
    }

    @Override
    public void onDisable() {
        // 复位全局 tick 速度，避免关闭模块后游戏仍处于加速状态
        if (this.timerModified) {
            aEg.timer.dzD = 1.0F;
            this.timerModified = false;
        }
    }
}
