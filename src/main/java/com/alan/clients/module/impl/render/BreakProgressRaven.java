package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.BlockDamageEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.render.RenderUtil;
import java.awt.Color;
import net.minecraft.client.gui.ScaledResolution;

/**
 * BreakProgress，移植自 Raven：
 * 准星下方显示当前方块破坏进度条，颜色从绿到红。
 * 进度直接取 playerController.curBlockDamageMP，和实际挖掘同步。
 */
@ModuleInfo(aliases = {"BreakProgress - Raven"}, description = "方块破坏进度条（移植自 Raven）", category = Category.RENDER)
public final class BreakProgressRaven extends Module {
    private static final Color PROGRESS_BG = new Color(0, 0, 0, 120);

    private static final double WIDTH = 60.0;
    private static final double HEIGHT = 4.0;

    private float progress;
    private long lastDamage;

    @EventLink
    public final Listener<BlockDamageEvent> onBlockDamage = event -> {
        this.progress = aEg.playerController.curBlockDamageMP;
        this.lastDamage = System.currentTimeMillis();
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.currentScreen != null
                || aEg.gameSettings == null || aEg.gameSettings.hideGUI) {
            return;
        }
        // 松手超过 250ms 视为放弃挖掘，避免进度条卡住
        if (this.progress <= 0.0F || this.progress >= 1.0F
                || System.currentTimeMillis() - this.lastDamage > 250L) {
            return;
        }
        ScaledResolution resolution = event.getScaledResolution();
        double centerX = resolution.getScaledWidth() / 2.0;
        double centerY = resolution.getScaledHeight() / 2.0 + 18.0;
        RenderUtil.e(centerX, centerY, WIDTH, HEIGHT, PROGRESS_BG);
        float filled = Math.min(1.0F, this.progress);
        double width = WIDTH * filled;
        // 由左向右填充，颜色随进度绿 → 红
        RenderUtil.d(centerX - WIDTH / 2.0, centerY - HEIGHT / 2.0, width, HEIGHT,
                new Color((int) (255.0F * filled), (int) (255.0F * (1.0F - filled)), 60, 220));
    };
}
