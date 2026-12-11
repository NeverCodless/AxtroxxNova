package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.render.ColorUtil;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import org.lwjgl.opengl.GL11;

/**
 * BlockOverlay 公用底座：给准星指向的方块画高亮包围盒。
 * 只处理方块命中，实体命中不画，避免和 ESP 叠在一起。
 */
public abstract class BlockOverlayBase extends Module {

    protected NumberValue alpha;
    protected BooleanValue throughWalls;
    protected ColorValue color;

    protected BlockOverlayBase(int rgb, double alphaDefault, boolean throughWallsDefault) {
        this.color = new ColorValue("Color", this, new Color(rgb));
        this.alpha = new NumberValue("Alpha", this, alphaDefault, 0.0, 255.0, 5.0);
        this.throughWalls = new BooleanValue("Through Walls", this, throughWallsDefault);
    }

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.objectMouseOver == null
                || aEg.objectMouseOver.typeOfHit != MovingObjectType.BLOCK) {
            return;
        }
        BlockPos pos = aEg.objectMouseOver.getBlockPos();
        if (pos == null) {
            return;
        }

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        if (this.throughWalls.wo()) {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
        }
        // 稍微放大一点，避免和方块表面 z-fighting
        RenderUtil.color(ColorUtil.withAlpha(this.color.wo(), this.alpha.wo().intValue()));
        RenderUtil.drawBoundingBox(new AxisAlignedBB(pos, pos.add(1, 1, 1)).expand(0.002, 0.002, 0.002));

        if (this.throughWalls.wo()) {
            GL11.glEnable(GL11.GL_DEPTH_TEST);
        }
        GlStateManager.depthMask(true);
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    };
}
