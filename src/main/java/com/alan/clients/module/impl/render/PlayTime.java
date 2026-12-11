package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.DragValue;
import rip.vantage.commons.util.time.StopWatch;

/**
 * PlayTime：本次世界会话时长 HUD，切世界/重新启用归零。
 */
@ModuleInfo(aliases = {"PlayTime"}, description = "世界会话时长 HUD", category = Category.RENDER)
public final class PlayTime extends Module {
    private final DragValue position = new DragValue("Position", this, new Vector2d(5.0, 120.0), false);
    private final StopWatch timer = new StopWatch();
    private String text = "Time: 00:00:00";
    private long nextUpdate;

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now >= this.nextUpdate) {
            this.nextUpdate = now + 1000L;
            long seconds = this.timer.getElapsedTime() / 1000L;
            this.text = String.format("Time: %02d:%02d:%02d", seconds / 3600L,
                    (seconds / 60L) % 60L, seconds % 60L);
            this.position.n(new Vector2d(aEg.fontRendererObj.getStringWidth(this.text) + 4.0F,
                    aEg.fontRendererObj.height() + 4.0F));
        }
        aEg.fontRendererObj.b(this.text, (float)this.position.apP.x, (float)this.position.apP.y, 0xFFFFFFFF);
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = var1 -> this.timer.aX();

    @Override
    public void onEnable() {
        this.timer.aX();
    }
}