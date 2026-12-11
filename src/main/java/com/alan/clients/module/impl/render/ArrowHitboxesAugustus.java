package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.ColorValue;
import java.awt.Color;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityArrow;
import org.lwjgl.opengl.GL11;

/**
 * ArrowHitboxes，移植自 Augustus：
 * 在 3D 场景中为所有飞行中的箭画出碰撞箱，便于判断弹道。
 */
@ModuleInfo(aliases = {"ArrowHitboxes - Augustus"}, description = "箭只碰撞箱（移植自 Augustus）", category = Category.RENDER)
public final class ArrowHitboxesAugustus extends Module {

    private final ColorValue color = new ColorValue("Color", this, new Color(255, 0, 255, 120));

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.pushAttrib();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GL11.glDepthMask(false);
        RenderUtil.color(this.color.wo());

        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (entity instanceof EntityArrow) {
                RenderUtil.drawBoundingBox(entity.getEntityBoundingBox().expand(0.02, 0.02, 0.02));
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
}
