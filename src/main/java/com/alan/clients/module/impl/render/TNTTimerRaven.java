package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityTNTPrimed;
import org.lwjgl.opengl.GL11;

/**
 * TNTTimer，移植自 Raven：
 * 高亮范围内的点燃 TNT，方框颜色随引信从绿渐变到红，越红越接近爆炸。
 * 1.8 的 TNT 引信默认 80 tick。
 */
@ModuleInfo(aliases = {"TNTTimer - Raven"}, description = "TNT 引信计时（移植自 Raven）", category = Category.RENDER)
public final class TNTTimerRaven extends Module {

    private static final float DEFAULT_FUSE = 80.0F;

    private final NumberValue range = new NumberValue("Range", this, 32.0, 8.0, 64.0, 1.0);
    // TNT 列表每 4 帧重建，引信与坐标逐帧读取
    private final java.util.List<EntityTNTPrimed> cache = new java.util.ArrayList<>();
    private int cacheFrames;

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        double max = this.range.wo().doubleValue();
        double maxSq = max * max;
        if (this.cacheFrames++ % 4 == 0) {
            this.cache.clear();
            for (Entity entity : aEg.theWorld.loadedEntityList) {
                if (!(entity instanceof EntityTNTPrimed) || ((EntityTNTPrimed) (entity)).isDead) {
                    continue;
                }
                if (aEg.thePlayer.getDistanceSqToEntity(((EntityTNTPrimed) (entity))) > maxSq) {
                    continue;
                }
                this.cache.add(((EntityTNTPrimed) (entity)));
            }
        }
        boolean drew = false;
        for (EntityTNTPrimed tnt : this.cache) {
            if (tnt.isDead || tnt.worldObj != aEg.theWorld) {
                continue;
            }
            if (!drew) {
                GlStateManager.pushMatrix();
                GlStateManager.enableBlend();
                GlStateManager.disableTexture2D();
                GlStateManager.disableLighting();
                GlStateManager.depthMask(false);
                GL11.glDisable(GL11.GL_DEPTH_TEST);
                drew = true;
            }
            // 1 = 刚点燃，0 = 即将爆炸
            float progress = Math.max(0.0F, Math.min(1.0F, tnt.fuse / DEFAULT_FUSE));
            int red = (int) (255.0F * (1.0F - progress));
            int green = (int) (255.0F * progress);
            RenderUtil.color(new Color(red, green, 60, 190));
            RenderUtil.drawBoundingBox(tnt.getEntityBoundingBox());
        }
        if (drew) {
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GlStateManager.depthMask(true);
            GlStateManager.enableLighting();
            GlStateManager.enableTexture2D();
            GlStateManager.disableBlend();
            GlStateManager.popMatrix();
            GlStateManager.resetColor();
        }
    };
}
