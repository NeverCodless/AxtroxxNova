package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.render.ColorUtil;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityFallingBlock;
import org.lwjgl.opengl.GL11;

/**
 * HiderESP，移植自 NightX：
 * 高亮范围内的下落方块（沙子/沙砾/铁砧）。BedWars 里有人用下落方块把自己埋起来，
 * NightX 原版还能追踪被替换的方块坐标，但数据源在它自己的 mixin 里，这里只保留实体高亮。
 */
@ModuleInfo(aliases = {"HiderESP"}, description = "高亮下落方块（移植自 NightX）", category = Category.RENDER)
public final class HiderESP extends Module {

    private final NumberValue range = new NumberValue("Range", this, 32.0, 8.0, 64.0, 1.0);
    // 下落方块列表每 4 帧重建，坐标逐帧读取
    private final java.util.List<EntityFallingBlock> cache = new java.util.ArrayList<>();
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
                if (!(entity instanceof EntityFallingBlock) || entity.isDead) {
                    continue;
                }
                if (aEg.thePlayer.getDistanceSqToEntity(entity) > maxSq) {
                    continue;
                }
                this.cache.add((EntityFallingBlock) entity);
            }
        }
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        RenderUtil.color(ColorUtil.withAlpha(Color.WHITE, 120));

        for (EntityFallingBlock entity : this.cache) {
            if (entity.isDead || entity.worldObj != aEg.theWorld) {
                continue;
            }
            RenderUtil.drawBoundingBox(entity.getEntityBoundingBox());
        }

        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GlStateManager.depthMask(true);
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    };
}
