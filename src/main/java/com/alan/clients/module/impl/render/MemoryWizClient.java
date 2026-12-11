package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.DragValue;

/**
 * Memory，移植自 WizClient 的 ModMemmory（按逻辑独立重写）：
 * 可拖动 HUD 显示 JVM 内存占用百分比与 已用/最大 MB。每 500ms 刷新一次字符串，避免每帧 format。
 */
@ModuleInfo(aliases = {"Memory - WizClient"}, description = "内存占用 HUD（移植自 WizClient）", category = Category.RENDER)
public final class MemoryWizClient extends Module {

    private final DragValue position = new DragValue("Position", this, new Vector2d(4.0, 150.0));

    private String text = "Mem: 0% 000/000MB";
    private long cacheTime;

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.gameSettings.hideGUI) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.cacheTime > 500L) {
            this.cacheTime = now;
            Runtime runtime = Runtime.getRuntime();
            long max = runtime.maxMemory();
            long used = runtime.totalMemory() - runtime.freeMemory();
            long percent = used * 100L / max;
            this.text = String.format("Mem: %2d%% %03d/%03dMB", percent, used / 1048576L, max / 1048576L);
        }
        aEg.fontRendererObj.b(this.text, (float) this.position.apP.x, (float) this.position.apP.y, 0xFFFFFFFF);
    };
}