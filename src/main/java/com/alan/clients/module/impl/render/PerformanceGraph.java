package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.DragValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.awt.Color;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

/** Ping/FPS/内存历史曲线，采样 2Hz，渲染帧只读环形数组。 */
@ModuleInfo(aliases = {"PerformanceGraph"}, description = "Ping/FPS/内存曲线 HUD", category = Category.RENDER)
public final class PerformanceGraph extends Module {
    private static final Color BACKGROUND = new Color(12, 14, 18, 180);
    private static final Color GRID = new Color(255, 255, 255, 20);
    private static final Font FONT = FontManager.MAIN.a(12, FontWeight.MEDIUM);
    private final DragValue position = new DragValue("Position", this, new Vector2d(5.0, 210.0));
    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Ping")).add(new SubMode("FPS")).add(new SubMode("Memory")).setDefault("Ping");
    private final NumberValue sampleCount = new NumberValue("Samples", this, 120, 30, 240, 10);
    private final BooleanValue background = new BooleanValue("Background", this, true);
    private int[] history = new int[120];
    private int cursor;
    private int filled;
    private long lastSample;
    private String label = "Ping 0ms";

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            this.cursor = this.filled = 0;
            return;
        }
        int wanted = this.sampleCount.wo().intValue();
        if (this.history.length != wanted) {
            this.history = new int[wanted];
            this.cursor = this.filled = 0;
        }
        long now = System.currentTimeMillis();
        if (now - this.lastSample < 500L) {
            return;
        }
        this.lastSample = now;
        int value = this.sample();
        this.history[this.cursor] = value;
        this.cursor = (this.cursor + 1) % this.history.length;
        this.filled = Math.min(this.filled + 1, this.history.length);
        this.label = this.mode.wo().getName() + " " + value + this.unit();
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI) {
            return;
        }
        double width = 148.0;
        double height = 54.0;
        if (this.position.aHe.x != width || this.position.aHe.y != height) {
            this.position.n(new Vector2d(width, height));
        }
        double x = this.position.apP.x;
        double y = this.position.apP.y;
        if (this.background.wo()) {
            RenderUtil.roundedRectangle(x, y, width, height, 5.0, BACKGROUND);
        }
        FONT.a(this.label, x + 5.0, y + 4.0, this.rz().rA().getRGB());
        int maximum = Math.max(this.floor(), this.maxValue());
        int graphX = (int)x + 4;
        int graphY = (int)y + 18;
        int graphWidth = (int)width - 8;
        int graphHeight = (int)height - 23;

        GlStateManager.pushMatrix();
        GlStateManager.pushAttrib();
        try {
            GlStateManager.enableBlend();
            GlStateManager.disableTexture2D();
            GlStateManager.disableLighting();
            RenderUtil.f(GRID.getRed() / 255.0, GRID.getGreen() / 255.0, GRID.getBlue() / 255.0, 20.0 / 255.0);
            GL11.glLineWidth(1.0F);
            GL11.glBegin(GL11.GL_LINES);
            GL11.glVertex2d(graphX, graphY + graphHeight / 2.0);
            GL11.glVertex2d(graphX + graphWidth, graphY + graphHeight / 2.0);
            GL11.glEnd();

            Color accent = this.rz().rA();
            RenderUtil.f(accent.getRed() / 255.0, accent.getGreen() / 255.0, accent.getBlue() / 255.0, 1.0);
            GL11.glLineWidth(1.6F);
            GL11.glBegin(GL11.GL_LINE_STRIP);
            for (int i = 0; i < this.filled; ++i) {
                int index = (this.cursor - this.filled + i + this.history.length) % this.history.length;
                double px = graphX + i / (double)Math.max(1, this.history.length - 1) * graphWidth;
                double py = graphY + graphHeight - this.history[index] / (double)Math.max(1, maximum) * graphHeight;
                GL11.glVertex2d(px, Math.max(graphY, Math.min(graphY + graphHeight, py)));
            }
            GL11.glEnd();
        } finally {
            GL11.glLineWidth(1.0F);
            GlStateManager.enableLighting();
            GlStateManager.enableTexture2D();
            GlStateManager.disableBlend();
            GlStateManager.popAttrib();
            GlStateManager.popMatrix();
        }
    };

    private int sample() {
        switch (this.mode.wo().getName()) {
            case "FPS":
                return net.minecraft.client.Minecraft.getDebugFPS();
            case "Memory": {
                Runtime runtime = Runtime.getRuntime();
                return (int)((runtime.totalMemory() - runtime.freeMemory()) / 1048576L);
            }
            default: {
                if (aEg.getNetHandler() == null) {
                    return 0;
                }
                NetworkPlayerInfo info = aEg.getNetHandler().getPlayerInfo(aEg.thePlayer.getUniqueID());
                return info == null ? 0 : Math.max(0, info.getResponseTime());
            }
        }
    }

    private String unit() {
        return "Memory".equals(this.mode.wo().getName()) ? "MB" : "Ping".equals(this.mode.wo().getName()) ? "ms" : "";
    }

    private int floor() {
        return "FPS".equals(this.mode.wo().getName()) ? 60 : "Memory".equals(this.mode.wo().getName()) ? 256 : 100;
    }

    private int maxValue() {
        int max = 0;
        for (int i = 0; i < this.filled; ++i) {
            int index = (this.cursor - this.filled + i + this.history.length) % this.history.length;
            max = Math.max(max, this.history[index]);
        }
        return max;
    }

    @Override
    public void onDisable() {
        this.cursor = this.filled = 0;
        this.label = this.mode.wo().getName() + " 0" + this.unit();
    }
}