package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.render.RenderUtil;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityGhast;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.EntitySilverfish;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.util.AxisAlignedBB;
import org.lwjgl.opengl.GL11;

/**
 * MobESP，移植自 RavenB4：
 * 为常见敌对/中立生物按其类型颜色绘制插值包围盒，便于在复杂地形中辨认目标。
 * 仅本地绘制；不含血量条。
 */
@ModuleInfo(aliases = {"MobESP - RavenB4"}, description = "生物分类颜色包围盒（移植自 RavenB4）", category = Category.RENDER)
public final class MobESPRavenB4 extends Module {

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        float pt = event.getPartialTicks();
        GlStateManager.pushMatrix();
        GlStateManager.pushAttrib();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GL11.glDepthMask(false);
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || entity == aEg.thePlayer || ((EntityLivingBase) entity).deathTime != 0
                    || entity.isInvisible()) {
                continue;
            }
            java.awt.Color color = typeColor(entity);
            if (color == null) {
                continue;
            }
            EntityLivingBase living = (EntityLivingBase) entity;
            double ix = living.lastTickPosX + (living.posX - living.lastTickPosX) * pt - living.posX;
            double iy = living.lastTickPosY + (living.posY - living.lastTickPosY) * pt - living.posY;
            double iz = living.lastTickPosZ + (living.posZ - living.lastTickPosZ) * pt - living.posZ;
            AxisAlignedBB bb = living.getEntityBoundingBox().offset(ix, iy, iz);
            RenderUtil.color(color);
            RenderUtil.drawBoundingBox(bb);
        }
        GlStateManager.enableTexture2D();
        GlStateManager.enableLighting();
        GL11.glDepthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.popAttrib();
        GlStateManager.popMatrix();
        GlStateManager.resetColor();
    };

    private static java.awt.Color typeColor(Entity entity) {
        int argb = 0xFFFFFFFF;
        if (entity instanceof EntityBlaze) {
            argb = 0xFFFFA500;
        } else if (entity instanceof EntityCreeper || entity instanceof EntitySlime) {
            argb = 0xFF00C853;
        } else if (entity instanceof EntityEnderman || entity instanceof EntitySpider) {
            argb = 0xFF303030;
        } else if (entity instanceof EntityGhast || entity instanceof EntityIronGolem || entity instanceof EntitySkeleton
                || entity instanceof EntityWolf) {
            argb = 0xFFE0E0E0;
        } else if (entity instanceof EntitySilverfish) {
            argb = 0xFF9E9E9E;
        } else if (entity instanceof EntityWitch) {
            argb = 0xFFE040FB;
        } else if (entity instanceof EntityPigZombie) {
            argb = 0xFFFF80AB;
        } else if (entity instanceof EntityZombie) {
            argb = 0xFF448AFF;
        } else {
            return null;
        }
        return new java.awt.Color(argb, true);
    }
}