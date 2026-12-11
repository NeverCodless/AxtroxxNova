package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.DragValue;

import java.util.Calendar;

/**
 * Clock，移植自 WizClient 的 ModCurrentTime（按逻辑独立重写）：
 * 可拖动 HUD 显示现实时间 HH:mm。分钟补零（原版不补零），每秒缓存一次。
 */
@ModuleInfo(aliases = {"Clock - WizClient"}, description = "现实时间时钟 HUD（移植自 WizClient）", category = Category.RENDER)
public final class ClockWizClient extends Module {

    private final DragValue position = new DragValue("Position", this, new Vector2d(4.0, 165.0));

    private String text = "00:00";
    private long cacheTime;

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.gameSettings.hideGUI) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.cacheTime > 1000L) {
            this.cacheTime = now;
            Calendar calendar = Calendar.getInstance();
            this.text = String.format("%02d:%02d", calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE));
        }
        aEg.fontRendererObj.b(this.text, (float) this.position.apP.x, (float) this.position.apP.y, 0xFFFFFFFF);
    };
}