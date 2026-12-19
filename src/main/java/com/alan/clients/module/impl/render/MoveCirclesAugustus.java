package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.player.MoveUtil;
import com.alan.clients.util.render.ColorUtil;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import org.lwjgl.opengl.GL11;

/**
 * MoveCircles，移植自 Augustus：
 * 在地面水平移动时，每隔 TicksBetween 在脚下生成一个向外扩散、渐隐的圆环（渲染装饰）。
 * 原版支持多种缓动曲线与淡出动画选择、按序变色；这里统一用 ease-out 扩散 + 线性淡出、固定颜色（已记录简化）。
 * 只读玩家自身坐标画圈，纯客户端渲染，不触碰移动。
 */
@ModuleInfo(aliases = {"MoveCircles - Augustus"}, description = "移动时脚下扩散圆环（移植自 Augustus，简化缓动）", category = Category.RENDER)
public final class MoveCirclesAugustus extends Module {

    private static final int MAX_CIRCLES = 64;
    private static final int SEGMENTS = 64;
    private static final float[] COS = new float[SEGMENTS];
    private static final float[] SIN = new float[SEGMENTS];

    static {
        for (int i = 0; i < SEGMENTS; i++) {
            double angle = Math.PI * 2.0 * i / SEGMENTS;
            COS[i] = (float) Math.cos(angle);
            SIN[i] = (float) Math.sin(angle);
        }
    }

    private final NumberValue radius = new NumberValue("Circle Radius", this, 1.5, 0.1, 3.0, 0.1);
    private final NumberValue width = new NumberValue("Circle Width", this, 1.0, 0.1, 7.0, 0.1);
    private final NumberValue ticksBetween = new NumberValue("Ticks Between", this, 5.0, 0.0, 10.0, 1.0);
    private final NumberValue animationTime = new NumberValue("Animation Time (ms)", this, 500.0, 50.0, 1500.0, 50.0);
    private final ColorValue color = new ColorValue("Color", this, new Color(75, 209, 242));

    private final List<Circle> circles = new ArrayList<>();
    private int ticksSinceLast;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        if (!aEg.thePlayer.onGround) {
            return;
        }
        if (!MoveUtil.isMoving()) {
            return;
        }
        if (this.ticksSinceLast++ < this.ticksBetween.wo().intValue()) {
            return;
        }
        this.ticksSinceLast = 0;
        if (this.circles.size() >= MAX_CIRCLES) {
            this.circles.remove(0);
        }
        this.circles.add(new Circle(aEg.thePlayer.posX, aEg.thePlayer.posY, aEg.thePlayer.posZ, System.currentTimeMillis()));
    };

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || this.circles.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        long dur = Math.max(1L, this.animationTime.wo().longValue());
        double maxR = this.radius.wo().doubleValue();
        float lineWidth = this.width.wo().floatValue();
        Color base = this.color.wo();

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        GL11.glLineWidth(lineWidth);

        Iterator<Circle> iterator = this.circles.iterator();
        while (iterator.hasNext()) {
            Circle circle = iterator.next();
            long elapsed = now - circle.start;
            if (elapsed >= dur) {
                iterator.remove();
                continue;
            }
            double t = (double) elapsed / (double) dur;
            double eased = 1.0 - (1.0 - t) * (1.0 - t);
            double r = maxR * eased;
            int alpha = (int) (base.getAlpha() * (1.0 - t));
            double x = circle.x - RenderManager.bUO;
            double y = circle.y + 0.03 - RenderManager.bUP;
            double z = circle.z - RenderManager.bUQ;
            ColorUtil.glColor(new Color(base.getRed(), base.getGreen(), base.getBlue(), Math.max(0, alpha)));
            GL11.glBegin(GL11.GL_LINE_LOOP);
            for (int i = 0; i < SEGMENTS; i++) {
                GL11.glVertex3d(x + COS[i] * r, y, z + SIN[i] * r);
            }
            GL11.glEnd();
        }

        GL11.glLineWidth(1.0F);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GlStateManager.depthMask(true);
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.circles.clear();
        this.ticksSinceLast = 0;
    };

    @Override
    public void onDisable() {
        this.circles.clear();
        this.ticksSinceLast = 0;
    }

    private static final class Circle {
        final double x;
        final double y;
        final double z;
        final long start;

        Circle(double x, double y, double z, long start) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.start = start;
        }
    }
}
