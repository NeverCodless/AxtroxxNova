package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.MoveEvent;
import com.alan.clients.value.impl.NumberValue;

/**
 * FastLadder，移植自 NightX（Vanilla 模式）：
 * 在梯子上按自定义速度上下移动，比原版快。
 * 原版还有一堆 AAC/Spartan 预设，这里只保留可自由调参的数值模式，避免客户端侧硬编码反作弊数值。
 */
@ModuleInfo(aliases = {"FastLadder"}, description = "快速爬梯（移植自 NightX）", category = Category.MOVEMENT)
public final class FastLadder extends Module {

    private final NumberValue upSpeed = new NumberValue("Up Speed", this, 0.3, 0.01, 10.0, 0.01);
    private final NumberValue downSpeed = new NumberValue("Down Speed", this, 0.15, 0.01, 10.0, 0.01);

    @EventLink
    public final Listener<MoveEvent> onMove = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || !aEg.thePlayer.isOnLadder()) {
            return;
        }
        if (aEg.thePlayer.isCollidedHorizontally) {
            // 顶着梯子 = 向上爬
            event.setPosY(this.upSpeed.wo().doubleValue());
        } else if (!aEg.gameSettings.keyBindSneak.isKeyDown()) {
            event.setPosY(-this.downSpeed.wo().doubleValue());
        }
        // 交给 MoveEvent 接管纵向位移，避免和原版重力叠加
        aEg.thePlayer.motionY = 0.0;
    };
}
