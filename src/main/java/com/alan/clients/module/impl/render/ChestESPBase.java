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
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.tileentity.TileEntityEnderChest;
import net.minecraft.util.AxisAlignedBB;
import org.lwjgl.opengl.GL11;

/**
 * ChestESP 公用底座：给已加载的箱子 / 末影箱画方框。
 * 直接读 loadedTileEntityList，不做方块扫描，零额外开销。
 */
public abstract class ChestESPBase extends Module {

    protected NumberValue range;
    protected BooleanValue enderChests;
    protected ColorValue color;

    protected ChestESPBase(int rgb, double rangeDefault, boolean enderChestsDefault) {
        this.color = new ColorValue("Color", this, new Color(rgb));
        this.range = new NumberValue("Range", this, rangeDefault, 8.0, 128.0, 1.0);
        this.enderChests = new BooleanValue("Ender Chests", this, enderChestsDefault);
    }

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        List<TileEntity> tiles;
        try {
            tiles = new ArrayList<>(aEg.theWorld.loadedTileEntityList);
        } catch (Exception exception) {
            return;
        }

        double max = this.range.wo().doubleValue();
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        RenderUtil.color(ColorUtil.withAlpha(this.color.wo(), 110));

        int drawn = 0;
        for (TileEntity tile : tiles) {
            boolean chest = tile instanceof TileEntityChest;
            boolean ender = tile instanceof TileEntityEnderChest;
            if (!chest && !(ender && this.enderChests.wo())) {
                continue;
            }
            if (aEg.thePlayer.getDistanceSq(tile.getPos()) > max * max) {
                continue;
            }
            if (drawn++ >= 128) {
                break;
            }
            AxisAlignedBB box = new AxisAlignedBB(tile.getPos(), tile.getPos().add(1, 1, 1)).expand(0.02, 0.02, 0.02);
            RenderUtil.drawBoundingBox(box);
        }

        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GlStateManager.depthMask(true);
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    };
}
