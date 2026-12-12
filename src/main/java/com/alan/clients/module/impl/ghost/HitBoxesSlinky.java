package com.alan.clients.module.impl.ghost;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.MouseOverEvent;
import com.alan.clients.value.impl.NumberValue;

/**
 * 移植自 Slinky（C++ 注入器源码 src/logic/combat/hitboxes.cpp）。
 * 引擎每个 tick 询问要放大的碰撞箱尺寸，这里挂到 MouseOverEvent 的 expand。
 */
// 与 combat 的 "Hitboxes - Slinky" 只差大小写，而别名查找是 equalsIgnoreCase，
// 两者会互相抢 .bind / 配置键，这里改名区分
@ModuleInfo(aliases = {"HitBoxes Expand - Slinky"}, description = "Slinky 风格 HitBoxes（碰撞箱扩张）", category = Category.GHOST)
public final class HitBoxesSlinky extends Module {

    private final NumberValue expand = new NumberValue("Expand", this, 0.4, 0.0, 2.0, 0.01);

    @EventLink
    public final Listener<MouseOverEvent> onMouseOver = event ->
            event.setExpand(this.expand.wo().floatValue());
}
