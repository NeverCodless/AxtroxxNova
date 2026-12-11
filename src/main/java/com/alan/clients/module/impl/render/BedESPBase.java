package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.render.ColorUtil;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.BlockBed;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import org.lwjgl.opengl.GL11;

/**
 * BedESP 公用底座：扫描附近的床并画穿墙方框（BedWars 找床用）。
 * 8 个变体共用一份静态扫描结果，避免每个开启的变体都扫一遍 65³ 个方块。
 */
public abstract class BedESPBase extends Module {

    private static final int SCAN_RADIUS = 32;
    private static final long SCAN_INTERVAL = 100L;

    private static final List<BlockPos> CACHE = new ArrayList<>();
    private static WeakReference<Object> cacheWorld = new WeakReference<>(null);
    private static long cacheTime = Long.MIN_VALUE;
    private static int cacheX;
    private static int cacheY;
    private static int cacheZ;

    protected NumberValue range;
    protected ColorValue color;
    private final List<BlockPos> beds = new ArrayList<>();
    private int tick;

    protected BedESPBase(int rgb, double rangeDefault) {
        this.color = new ColorValue("Color", this, new Color(rgb));
        this.range = new NumberValue("Range", this, rangeDefault, 8.0, 64.0, 1.0);
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || this.tick++ % 100 != 0) {
            return;
        }
        double max = Math.min(SCAN_RADIUS, this.range.wo().doubleValue());
        double maxSq = max * max;
        List<BlockPos> nearby = this.scanBeds();
        this.beds.clear();
        for (BlockPos pos : nearby) {
            // 静态缓存按 32 格扫描，这里再按各变体自己的范围过滤
            if (aEg.thePlayer.getDistanceSq(pos) <= maxSq) {
                this.beds.add(pos);
            }
        }
    };

    /** 100 tick 内复用同一份扫描结果；玩家移动超过 16 格或世界变化才重扫。 */
    private static List<BlockPos> scanBeds() {
        long now = aEg.theWorld.getTotalWorldTime();
        int px = (int) aEg.thePlayer.posX;
        int py = (int) aEg.thePlayer.posY;
        int pz = (int) aEg.thePlayer.posZ;
        if (cacheWorld.get() == aEg.theWorld
                && Math.abs(now - cacheTime) < SCAN_INTERVAL
                && Math.abs(px - cacheX) <= 16
                && Math.abs(py - cacheY) <= 16
                && Math.abs(pz - cacheZ) <= 16) {
            return CACHE;
        }
        cacheWorld = new WeakReference<>(aEg.theWorld);
        cacheTime = now;
        cacheX = px;
        cacheY = py;
        cacheZ = pz;
        CACHE.clear();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -SCAN_RADIUS; x <= SCAN_RADIUS; x++) {
            for (int y = -16; y <= 16; y++) {
                for (int z = -SCAN_RADIUS; z <= SCAN_RADIUS; z++) {
                    pos.set(px + x, py + y, pz + z);
                    if (aEg.theWorld.getBlockState(pos).getBlock() instanceof BlockBed) {
                        CACHE.add(new BlockPos(pos));
                    }
                }
            }
        }
        return CACHE;
    }

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || this.beds.isEmpty()) {
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        RenderUtil.color(ColorUtil.withAlpha(this.color.wo(), 120));

        for (BlockPos pos : this.beds) {
            if (!(aEg.theWorld.getBlockState(pos).getBlock() instanceof BlockBed)) {
                continue;
            }
            // 床实际高度约 0.5625，画满一格会糊到墙上，这里单独压扁
            RenderUtil.drawBoundingBox(new AxisAlignedBB(pos.getX(), pos.getY(), pos.getZ(),
                    pos.getX() + 1.0, pos.getY() + 0.5625, pos.getZ() + 1.0));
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
        this.beds.clear();
    }
}
