package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import org.lwjgl.opengl.GL11;

/**
 * XRay 公用底座：按半径扫描矿石并画穿墙方框（可选从视线连线）。
 * 不替换区块渲染层，避免 loadRenderers 卡顿；扫描按 2ms/tick 分片，旧结果继续渲染。
 */
public abstract class XRayBase extends Module {

    protected NumberValue range;
    protected BooleanValue tracers;
    protected BooleanValue diamond;
    protected BooleanValue iron;
    protected BooleanValue gold;
    protected BooleanValue emerald;
    protected BooleanValue redstone;
    protected BooleanValue coal;
    protected BooleanValue lapis;
    private static final long SCAN_SLICE_NANOS = 2000000L;
    private static final Color DIAMOND_BOX = new Color(80, 220, 255, 130);
    private static final Color DIAMOND_LINE = new Color(80, 220, 255, 160);
    private static final Color IRON_BOX = new Color(216, 175, 147, 130);
    private static final Color IRON_LINE = new Color(216, 175, 147, 160);
    private static final Color GOLD_BOX = new Color(255, 215, 0, 130);
    private static final Color GOLD_LINE = new Color(255, 215, 0, 160);
    private static final Color EMERALD_BOX = new Color(0, 255, 120, 130);
    private static final Color EMERALD_LINE = new Color(0, 255, 120, 160);
    private static final Color REDSTONE_BOX = new Color(255, 60, 60, 130);
    private static final Color REDSTONE_LINE = new Color(255, 60, 60, 160);
    private static final Color COAL_BOX = new Color(120, 120, 120, 130);
    private static final Color COAL_LINE = new Color(120, 120, 120, 160);
    private static final Color LAPIS_BOX = new Color(60, 120, 255, 130);
    private static final Color LAPIS_LINE = new Color(60, 120, 255, 160);
    private final List<BlockPos> ores = new ArrayList<>();
    private final List<BlockPos> scanBuffer = new ArrayList<>();
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    private int tick;
    private boolean scanning;
    private int scanStartX;
    private int scanStartY;
    private int scanStartZ;
    private int scanRadius;
    private int scanOffsetX;
    private int scanOffsetY;
    private int scanOffsetZ;

    /** oreMask 位：0 钻石 1 铁 2 金 3 绿宝石 4 红石 5 煤 6 青金石 */
    protected XRayBase(double rangeDefault, int oreMask, boolean tracersDefault) {
        this.range = new NumberValue("Range", this, rangeDefault, 8.0, 48.0, 1.0);
        this.tracers = new BooleanValue("Tracers", this, tracersDefault);
        this.diamond = new BooleanValue("Diamond", this, (oreMask & 1) != 0);
        this.iron = new BooleanValue("Iron", this, (oreMask & 2) != 0);
        this.gold = new BooleanValue("Gold", this, (oreMask & 4) != 0);
        this.emerald = new BooleanValue("Emerald", this, (oreMask & 8) != 0);
        this.redstone = new BooleanValue("Redstone", this, (oreMask & 16) != 0);
        this.coal = new BooleanValue("Coal", this, (oreMask & 32) != 0);
        this.lapis = new BooleanValue("Lapis", this, (oreMask & 64) != 0);
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            this.cancelScan();
            return;
        }
        if (!this.scanning) {
            if (this.tick++ % 40 != 0) {
                return;
            }
            this.beginScan();
        }
        this.continueScan();
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.cancelScan();
        this.ores.clear();
    };

    private void beginScan() {
        this.scanBuffer.clear();
        this.scanStartX = (int)aEg.thePlayer.posX;
        this.scanStartY = (int)aEg.thePlayer.posY;
        this.scanStartZ = (int)aEg.thePlayer.posZ;
        this.scanRadius = this.range.wo().intValue();
        this.scanOffsetX = -this.scanRadius;
        this.scanOffsetY = -8;
        this.scanOffsetZ = -this.scanRadius;
        this.scanning = true;
    }

    private void continueScan() {
        long deadline = System.nanoTime() + SCAN_SLICE_NANOS;
        while (this.scanning) {
            this.cursor.set(this.scanStartX + this.scanOffsetX,
                    this.scanStartY + this.scanOffsetY,
                    this.scanStartZ + this.scanOffsetZ);
            if (aEg.theWorld.isBlockLoaded(this.cursor)
                    && this.selected(aEg.theWorld.getBlockState(this.cursor).getBlock())) {
                this.scanBuffer.add(new BlockPos(this.cursor));
                if (this.scanBuffer.size() >= 256) {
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
            this.ores.clear();
            this.ores.addAll(this.scanBuffer);
            this.scanBuffer.clear();
        }
    }

    private void advanceScanCursor() {
        if (++this.scanOffsetX <= this.scanRadius) {
            return;
        }
        this.scanOffsetX = -this.scanRadius;
        if (++this.scanOffsetY <= 8) {
            return;
        }
        this.scanOffsetY = -8;
        if (++this.scanOffsetZ > this.scanRadius) {
            this.scanning = false;
        }
    }

    private void cancelScan() {
        this.scanning = false;
        this.scanBuffer.clear();
    }

    private boolean selected(Block block) {
        return (block == Blocks.diamond_ore && this.diamond.wo())
                || (block == Blocks.iron_ore && this.iron.wo())
                || (block == Blocks.gold_ore && this.gold.wo())
                || (block == Blocks.emerald_ore && this.emerald.wo())
                || ((block == Blocks.redstone_ore || block == Blocks.lit_redstone_ore) && this.redstone.wo())
                || (block == Blocks.coal_ore && this.coal.wo())
                || (block == Blocks.lapis_ore && this.lapis.wo());
    }

    private Color colorOf(Block block, boolean tracer) {
        if (block == Blocks.diamond_ore) return tracer ? DIAMOND_LINE : DIAMOND_BOX;
        if (block == Blocks.iron_ore) return tracer ? IRON_LINE : IRON_BOX;
        if (block == Blocks.gold_ore) return tracer ? GOLD_LINE : GOLD_BOX;
        if (block == Blocks.emerald_ore) return tracer ? EMERALD_LINE : EMERALD_BOX;
        if (block == Blocks.redstone_ore || block == Blocks.lit_redstone_ore) return tracer ? REDSTONE_LINE : REDSTONE_BOX;
        if (block == Blocks.coal_ore) return tracer ? COAL_LINE : COAL_BOX;
        return tracer ? LAPIS_LINE : LAPIS_BOX;
    }

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || this.ores.isEmpty()) {
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        GL11.glDisable(GL11.GL_DEPTH_TEST);

        for (BlockPos pos : this.ores) {
            Block block = aEg.theWorld.getBlockState(pos).getBlock();
            // 区块被卸载后旧坐标会变成空气，必须重新校验，否则会画出假矿
            if (!this.selected(block)) {
                continue;
            }
            RenderUtil.color(this.colorOf(block, false));
            RenderUtil.drawBoundingBox(pos.getX(), pos.getY(), pos.getZ(),
                    pos.getX() + 1.0, pos.getY() + 1.0, pos.getZ() + 1.0);
            if (this.tracers.wo()) {
                RenderUtil.drawLine(aEg.thePlayer.posX, aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight(),
                        aEg.thePlayer.posZ, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        this.colorOf(block, true), 1.2F);
            }
        }

        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GlStateManager.depthMask(true);
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    };

    @Override
    public void onDisable() {
        this.cancelScan();
        this.ores.clear();
    }
}
