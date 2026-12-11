package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.render.ColorUtil;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBrewingStand;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.tileentity.TileEntityDispenser;
import net.minecraft.tileentity.TileEntityDropper;
import net.minecraft.tileentity.TileEntityEnderChest;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.tileentity.TileEntityHopper;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import org.lwjgl.opengl.GL11;

/**
 * StorageESP，移植自 Augustus：
 * 给箱子/末影箱/熔炉/漏斗/发射器/投掷器/酿造台画穿墙方框，按类型区分颜色。
 * 20 tick 扫一次已加载 tile 实体，避免每帧遍历。
 */
@ModuleInfo(aliases = {"StorageESP"}, description = "容器方块透视（移植自 Augustus）", category = Category.RENDER)
public final class StorageESP extends Module {

    private final NumberValue range = new NumberValue("Range", this, 32.0, 8.0, 64.0, 1.0);
    private final List<Entry> entries = new ArrayList<>();
    private Object lastWorld;
    private int tick;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        // 换世界先清空，避免旧世界的坐标在新世界画出错误的方框
        if (this.lastWorld != aEg.theWorld) {
            this.lastWorld = aEg.theWorld;
            this.entries.clear();
            this.tick = 0;
        }
        if (this.tick++ % 20 != 0) {
            return;
        }
        this.entries.clear();
        double max = this.range.wo().doubleValue();
        double maxSq = max * max;
        for (TileEntity tile : aEg.theWorld.loadedTileEntityList) {
            Color color = this.colorOf(tile);
            if (color == null) {
                continue;
            }
            BlockPos pos = tile.getPos();
            if (pos == null || aEg.thePlayer.getDistanceSq(pos) > maxSq) {
                continue;
            }
            this.entries.add(new Entry(pos, color));
        }
    };

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || this.entries.isEmpty()) {
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        GL11.glDisable(GL11.GL_DEPTH_TEST);

        for (Entry entry : this.entries) {
            RenderUtil.color(ColorUtil.withAlpha(entry.color, 150));
            BlockPos pos = entry.pos;
            RenderUtil.drawBoundingBox(new AxisAlignedBB(pos.getX(), pos.getY(), pos.getZ(),
                    pos.getX() + 1.0, pos.getY() + 1.0, pos.getZ() + 1.0));
        }

        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GlStateManager.depthMask(true);
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
        GlStateManager.resetColor();
    };

    private Color colorOf(TileEntity tile) {
        if (tile instanceof TileEntityChest) {
            return new Color(255, 200, 60);
        }
        if (tile instanceof TileEntityEnderChest) {
            return new Color(180, 80, 255);
        }
        if (tile instanceof TileEntityFurnace) {
            return new Color(160, 160, 160);
        }
        if (tile instanceof TileEntityHopper) {
            return new Color(110, 110, 120);
        }
        if (tile instanceof TileEntityDispenser || tile instanceof TileEntityDropper) {
            return new Color(160, 110, 60);
        }
        if (tile instanceof TileEntityBrewingStand) {
            return new Color(230, 150, 255);
        }
        return null;
    }

    @Override
    public void onDisable() {
        this.entries.clear();
        this.lastWorld = null;
    }

    private static final class Entry {
        private final BlockPos pos;
        private final Color color;

        private Entry(BlockPos pos, Color color) {
            this.pos = pos;
            this.color = color;
        }
    }
}
