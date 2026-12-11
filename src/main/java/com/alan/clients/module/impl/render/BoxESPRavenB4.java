package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityGolem;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import org.lwjgl.opengl.GL11;

/**
 * BoxESP，移植自 RavenB4（PlayerESP 的实体包围盒模式）：
 * 为玩家/生物绘制带插值的半透明包围盒，可选从自己视线到实体的 3D 追踪线。
 * 与内置基于着色器的 ESP（Glow/Chams/Skeletal）互补，本条是纯几何盒子，开销更低。
 */
@ModuleInfo(aliases = {"BoxESP - RavenB4"}, description = "实体包围盒 + 追踪线（移植自 RavenB4）", category = Category.RENDER)
public final class BoxESPRavenB4 extends Module {

    private final ColorValue color = new ColorValue("Color", this, new Color(255, 60, 60, 110));
    private final BooleanValue players = new BooleanValue("Players", this, true);
    private final BooleanValue mobs = new BooleanValue("Mobs", this, false);
    private final BooleanValue showInvis = new BooleanValue("Show Invis", this, false);
    private final BooleanValue tracers = new BooleanValue("Tracers", this, false);
    private final NumberValue tracerWidth = new NumberValue("Tracer Width", this, 1.5, 0.5, 5.0, 0.5);

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        float pt = event.getPartialTicks();
        Color c = this.color.wo();
        GlStateManager.pushMatrix();
        GlStateManager.pushAttrib();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GL11.glDepthMask(false);

        double eyeX = aEg.thePlayer.posX;
        double eyeY = aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight();
        double eyeZ = aEg.thePlayer.posZ;

        RenderUtil.color(c);
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || entity == aEg.thePlayer) {
                continue;
            }
            EntityLivingBase living = (EntityLivingBase) entity;
            if (living.deathTime != 0) {
                continue;
            }
            if (!this.showInvis.wo() && living.isInvisible()) {
                continue;
            }
            if (living instanceof EntityPlayer) {
                if (!this.players.wo()) {
                    continue;
                }
            } else if (!(this.mobs.wo() && isMob(living))) {
                continue;
            }
            double ix = living.lastTickPosX + (living.posX - living.lastTickPosX) * pt - living.posX;
            double iy = living.lastTickPosY + (living.posY - living.lastTickPosY) * pt - living.posY;
            double iz = living.lastTickPosZ + (living.posZ - living.lastTickPosZ) * pt - living.posZ;
            AxisAlignedBB bb = living.getEntityBoundingBox().offset(ix, iy, iz);
            RenderUtil.drawBoundingBox(bb);
            if (this.tracers.wo()) {
                RenderUtil.drawLine(eyeX, eyeY, eyeZ,
                        (bb.minX + bb.maxX) / 2.0, (bb.minY + bb.maxY) / 2.0, (bb.minZ + bb.maxZ) / 2.0,
                        c, this.tracerWidth.wo().floatValue());
            }
        }

        GlStateManager.enableTexture2D();
        GlStateManager.enableLighting();
        GL11.glDepthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.popAttrib();
        GlStateManager.popMatrix();
        GlStateManager.resetColor();
    };

    private static boolean isMob(Entity e) {
        return e instanceof EntityMob || e instanceof EntityGolem || e instanceof EntitySlime;
    }
}