package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.render.ColorUtil;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.init.Blocks;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.BlockPos;
import org.lwjgl.opengl.GL11;
import rip.vantage.commons.util.time.StopWatch;

/**
 * BarrierESP：扫描附近屏障方块并画透视框，每秒发起一次、每 tick 最多 2ms 分片。
 */
@ModuleInfo(aliases = {"BarrierESP"}, description = "屏障方块透视", category = Category.RENDER)
public final class BarrierESP extends Module {
    private final NumberValue range = new NumberValue("Range", this, 16.0, 4.0, 32.0, 1.0);
    private final BooleanValue throughWalls = new BooleanValue("Through Walls", this, true);
    private final ColorValue color = new ColorValue("Color", this, new Color(124, 156, 255, 120));
    private final List<BlockPos> positions = new ArrayList<>();
    private final List<BlockPos> scanBuffer = new ArrayList<>();
    private final StopWatch scanTimer = new StopWatch();
    private boolean scanning;
    private int startX;
    private int startY;
    private int startZ;
    private int scanRadius;
    private int offsetX;
    private int offsetY;
    private int offsetZ;
    private static final long SCAN_SLICE_NANOS = 2000000L;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (!this.scanning && this.scanTimer.T(1000L)) {
            this.beginScan();
            this.scanTimer.aX();
        }
        this.continueScan();
    };

    private void beginScan() {
        this.scanBuffer.clear();
        BlockPos center = new BlockPos(aEg.thePlayer.posX, aEg.thePlayer.posY, aEg.thePlayer.posZ);
        this.startX = center.getX();
        this.startY = center.getY();
        this.startZ = center.getZ();
        this.scanRadius = this.range.wo().intValue();
        this.offsetX = -this.scanRadius;
        this.offsetY = -this.scanRadius;
        this.offsetZ = -this.scanRadius;
        this.scanning = true;
    }

    /** 每 tick 最多扫 2ms，避免大半径一次 PreUpdate 卡顿。 */
    private void continueScan() {
        if (!this.scanning) {
            return;
        }
        if (aEg.theWorld == null) {
            this.cancelScan();
            return;
        }
        long deadline = System.nanoTime() + SCAN_SLICE_NANOS;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        while (this.scanning) {
            cursor.set(this.startX + this.offsetX, this.startY + this.offsetY, this.startZ + this.offsetZ);
            if (aEg.theWorld.isBlockLoaded(cursor)
                    && aEg.theWorld.getBlockState(cursor).getBlock() == Blocks.barrier) {
                this.scanBuffer.add(new BlockPos(cursor));
                if (this.scanBuffer.size() >= 4096) {
                    this.scanning = false;
                    break;
                }
            }
            this.advanceScanCursor();
            if (System.nanoTime() >= deadline) {
                break;
            }
        }
        if (!this.scanning) {
            this.positions.clear();
            this.positions.addAll(this.scanBuffer);
            this.scanBuffer.clear();
        }
    }

    private void advanceScanCursor() {
        if (++this.offsetX <= this.scanRadius) {
            return;
        }
        this.offsetX = -this.scanRadius;
        if (++this.offsetZ <= this.scanRadius) {
            return;
        }
        this.offsetZ = -this.scanRadius;
        if (++this.offsetY > this.scanRadius) {
            this.scanning = false;
        }
    }

    private void cancelScan() {
        this.scanning = false;
        this.scanBuffer.clear();
    }

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || this.positions.isEmpty()) {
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
        RenderUtil.color(this.color.wo());
        for (BlockPos pos : this.positions) {
            RenderUtil.drawBoundingBox(pos.getX(), pos.getY(), pos.getZ(),
                    pos.getX() + 1.0, pos.getY() + 1.0, pos.getZ() + 1.0);
        }
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GlStateManager.depthMask(true);
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = var1 -> {
        this.cancelScan();
        this.positions.clear();
    };

    @Override
    public void onDisable() {
        this.cancelScan();
        this.positions.clear();
    }
}