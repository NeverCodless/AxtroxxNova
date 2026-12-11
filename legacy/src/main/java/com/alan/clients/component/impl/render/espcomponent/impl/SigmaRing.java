package com.alan.clients.component.impl.render.espcomponent.impl;

import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.component.impl.render.espcomponent.api.ESP;
import com.alan.clients.component.impl.render.espcomponent.api.ESPColor;
import java.awt.Color;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import org.lwjgl.opengl.GL11;

public class SigmaRing extends ESP {
    private static final int SEGMENTS = 64;
    private static final double[] POSITION_SIN = new double[SEGMENTS + 1];
    private static final double[] POSITION_COS = new double[SEGMENTS + 1];
    private static final double[] WAVE_ANGLE = new double[SEGMENTS + 1];
    private static final double[] WAVE_SIN = new double[SEGMENTS + 1];
    private static final double[] WAVE_COS = new double[SEGMENTS + 1];

    static {
        for (int i = 0; i <= SEGMENTS; ++i) {
            double angle = i * ((Math.PI * 2.0) / SEGMENTS);
            POSITION_SIN[i] = Math.sin(angle);
            POSITION_COS[i] = Math.cos(angle);
            WAVE_ANGLE[i] = (double)i / SEGMENTS * Math.PI * 2.0;
            WAVE_SIN[i] = Math.sin(WAVE_ANGLE[i]);
            WAVE_COS[i] = Math.cos(WAVE_ANGLE[i]);
        }
    }

    public SigmaRing(ESPColor espColor) {
        super(espColor);
    }

    public SigmaRing(Entity target, ESPColor espColor) {
        super(espColor);
        this.target = target;
    }

    @Override
    public void render3D() {
        float partialTicks = aEg.timer.bWm;
        EntityLivingBase entitylivingbase = (EntityLivingBase)this.target;
        if (aEg.getRenderManager() != null && entitylivingbase != null) {
            double x = entitylivingbase.prevPosX + (entitylivingbase.posX - entitylivingbase.prevPosX) * partialTicks;
            double renderX = x - RenderManager.bUO;
            double z = entitylivingbase.prevPosZ + (entitylivingbase.posZ - entitylivingbase.prevPosZ) * partialTicks;
            double renderZ = z - RenderManager.bUQ;
            double radius = entitylivingbase.width * 1.1;
            long now = System.currentTimeMillis();
            double bob = Math.sin(now / 200.0);
            double y = entitylivingbase.prevPosY + (entitylivingbase.posY - entitylivingbase.prevPosY) * partialTicks
                    + entitylivingbase.height * 0.5445 + bob;
            double renderY = y - RenderManager.bUP;
            double lowerY = renderY - Math.cos(now / 200.0) * 0.5;
            Color color = this.espColor.getColor();
            Color color1 = this.espColor.cs();
            boolean nvidia = RendererInfo.NVIDIA;
            double wavePhase = now * 0.002;
            double waveSin = Math.sin(wavePhase);
            double waveCos = Math.cos(wavePhase);

            GL11.glPushMatrix();
            GL11.glDisable(3553);
            GL11.glEnable(2848);
            if (!nvidia) {
                GL11.glEnable(2881);
            }

            GL11.glEnable(3042);
            GL11.glBlendFunc(770, 771);
            GL11.glDepthMask(false);
            GL11.glDisable(2929);
            GlStateManager.disableCull();
            GL11.glShadeModel(7425);
            GL11.glBegin(5);

            for (int j = 0; j <= SEGMENTS; j++) {
                float blend = (float)((waveSin * WAVE_COS[j] + waveCos * WAVE_SIN[j] + 1.0) * 0.5);
                float red = (float)(color.getRed() + (color1.getRed() - color.getRed()) * blend) / 255.0F;
                float green = (float)(color.getGreen() + (color1.getGreen() - color.getGreen()) * blend) / 255.0F;
                float blue = (float)(color.getBlue() + (color1.getBlue() - color.getBlue()) * blend) / 255.0F;
                RenderUtil.f(red, green, blue, 63.0F / 255.0F);
                GL11.glVertex3d(renderX + radius * POSITION_COS[j], renderY, renderZ + radius * POSITION_SIN[j]);
                RenderUtil.f(red, green, blue, 0.0F);
                GL11.glVertex3d(renderX + radius * POSITION_COS[j], lowerY, renderZ + radius * POSITION_SIN[j]);
            }

            GL11.glEnd();
            GL11.glLineWidth(0.5F);
            GL11.glBegin(2);

            for (int j = 0; j < SEGMENTS; j++) {
                float blend = (float)((waveSin * WAVE_COS[j] + waveCos * WAVE_SIN[j] + 1.0) * 0.5);
                float red = (float)(color.getRed() + (color1.getRed() - color.getRed()) * blend) / 255.0F;
                float green = (float)(color.getGreen() + (color1.getGreen() - color.getGreen()) * blend) / 255.0F;
                float blue = (float)(color.getBlue() + (color1.getBlue() - color.getBlue()) * blend) / 255.0F;
                RenderUtil.f(red, green, blue, 1.0F);
                GL11.glVertex3d(renderX + radius * POSITION_COS[j], renderY, renderZ + radius * POSITION_SIN[j]);
            }

            GL11.glEnd();
            GL11.glLineWidth(1.0F);
            GL11.glShadeModel(7424);
            GL11.glDisable(3042);
            GL11.glDepthMask(true);
            GL11.glEnable(2929);
            GlStateManager.enableCull();
            GL11.glDisable(2848);
            if (!nvidia) {
                GL11.glDisable(2881);
            }

            GL11.glEnable(3553);
            GL11.glPopMatrix();
        }
    }

    /** GL 渲染器字符串在上下文存活期间不变，延迟到首次渲染再查询，避免类初始化时访问 GL。 */
    private static final class RendererInfo {
        private static final boolean NVIDIA;

        static {
            String renderer = GL11.glGetString(7936);
            NVIDIA = renderer != null && renderer.toLowerCase().contains("nvidia");
        }
    }
}
