package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.player.ItemUtil;
import com.alan.clients.util.render.ColorUtil;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import org.lwjgl.opengl.GL11;

/**
 * ItemESP 公用底座：给掉落物画方框。
 * Valuable Only 时过滤掉 ItemUtil 判定为垃圾的物品，避免地上杂物刷屏。
 */
public abstract class ItemESPBase extends Module {

    protected NumberValue range;
    protected BooleanValue valuableOnly;
    protected ColorValue color;
    // 过滤结果每 5 帧重建一次，坐标/包围盒仍逐帧读取，观感不受影响
    private final java.util.List<EntityItem> cache = new java.util.ArrayList<>();
    private int cacheFrames;

    protected ItemESPBase(int rgb, double rangeDefault, boolean valuableOnlyDefault) {
        this.color = new ColorValue("Color", this, new Color(rgb));
        this.range = new NumberValue("Range", this, rangeDefault, 4.0, 64.0, 1.0);
        this.valuableOnly = new BooleanValue("Valuable Only", this, valuableOnlyDefault);
    }

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        double max = this.range.wo().doubleValue();
        if (this.cacheFrames++ % 5 == 0) {
            this.cache.clear();
            for (Entity entity : aEg.theWorld.loadedEntityList) {
                if (!(entity instanceof EntityItem) || ((EntityItem) (entity)).getEntityItem() == null) {
                    continue;
                }
                if (aEg.thePlayer.getDistanceToEntity(((EntityItem) (entity))) > max) {
                    continue;
                }
                if (this.valuableOnly.wo() && !ItemUtil.useful(((EntityItem) (entity)).getEntityItem())) {
                    continue;
                }
                this.cache.add(((EntityItem) (entity)));
                if (this.cache.size() >= 128) {
                    break;
                }
            }
        }
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);

        int drawn = 0;
        for (EntityItem item : this.cache) {
            if (item.isDead || item.worldObj != aEg.theWorld) {
                continue;
            }
            if (drawn++ >= 128) {
                break;
            }
            RenderUtil.color(ColorUtil.withAlpha(this.color.wo(), 120));
            RenderUtil.drawBoundingBox(item.getEntityBoundingBox().expand(0.15, 0.15, 0.15));
        }

        GlStateManager.depthMask(true);
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    };
}
