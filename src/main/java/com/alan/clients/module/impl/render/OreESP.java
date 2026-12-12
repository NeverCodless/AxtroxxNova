package com.alan.clients.module.impl.render;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.util.render.ColorUtil;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import org.lwjgl.opengl.GL11;
import rip.vantage.commons.util.time.StopWatch;

@ModuleInfo(aliases = {"XRay", "X-Ray", "Ore ESP"}, description = "Shows ores through walls with ESP and tracers", category = Category.RENDER)
public final class OreESP extends Module {
    public static int cachedOpacity;
    public static boolean xrayActive;
    public static List<Integer> XRAY_BLOCK_IDS = Arrays.asList(
        10, 11, 8, 9, 14, 15, 16, 21, 41, 42, 46, 48, 52, 56, 57, 61, 62, 73, 74, 84, 89, 103, 116, 117, 118, 120, 129, 133, 137, 145, 152, 153, 154
    );
    public static List<BlockPos> orePositions = new ArrayList<>();
    private final StopWatch updateTimer = new StopWatch();
    private final StopWatch scanTimer = new StopWatch();
    /**
     * 增量扫描状态：65³（半径 32 默认）一次 PreUpdate 要查 27 万个方块，半径 64 是 210 万个，
     * 低配机会整帧卡死。改成每 tick 最多占 2ms 的分片扫描，扫完再整体替换 orePositions，
     * 扫描期间旧结果继续渲染，不会闪空。
     */
    private final List<BlockPos> scanBuffer = new ArrayList<>();
    private boolean scanning;
    private int scanStartX;
    private int scanStartY;
    private int scanStartZ;
    private int scanRadius;
    private int scanOffsetX;
    private int scanOffsetY;
    private int scanOffsetZ;
    private static final long SCAN_SLICE_NANOS = 2000000L;
    private final NumberValue opacity = new NumberValue("Opacity", this, 160, 0, 255, 1);
    private final NumberValue worldOpacity = new NumberValue("World Opacity", this, 50, 0, 255, 1);
    private final BooleanValue eSP = new BooleanValue("ESP", this, true);
    private final BooleanValue tracers = new BooleanValue("Tracers", this, true);
    private final BooleanValue diamond = new BooleanValue("Diamond", this, true);
    private final BooleanValue redstone = new BooleanValue("Redstone", this, false);
    private final BooleanValue emerald = new BooleanValue("Emerald", this, false);
    private final BooleanValue lapis = new BooleanValue("Lapis", this, false);
    private final BooleanValue iron = new BooleanValue("Iron", this, false);
    private final BooleanValue coal = new BooleanValue("Coal", this, false);
    private final BooleanValue gold = new BooleanValue("Gold", this, false);
    private final NumberValue distance = new NumberValue("Distance", this, 32, 16, 64, 1);
    private final BooleanValue chunkUpdate = new BooleanValue("Chunk Update", this, false);
    private final NumberValue updateDelay = new NumberValue("Update Delay", this, 10.0, 1.0, 30.0, 0.5);
    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = var1 -> {
        if (cachedOpacity != this.opacity.wo().intValue()) {
            aEg.renderGlobal.loadRenderers();
            cachedOpacity = this.opacity.wo().intValue();
        } else if (this.chunkUpdate.wo() && this.updateTimer.T(this.updateDelay.wo().longValue() * 1000L)) {
            aEg.renderGlobal.loadRenderers();
            this.updateTimer.aX();
        }

        // 每 500ms 发起一次新扫描；扫描本身按 tick 分片推进
        if (!this.scanning && this.scanTimer.T(500L)) {
            this.beginScan();
            this.scanTimer.aX();
        }
        this.continueScan();
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = var1 -> {
        // 旧世界矿物坐标不能带到新世界渲染，扫描也必须重新开始
        this.cancelScan();
        orePositions.clear();
        this.scanTimer.aX();
    };
    @EventLink
    public final Listener<Render3DEvent> onRender3D = var1 -> {
        if (aEg.theWorld == null || aEg.thePlayer == null) {
            return;
        }
        if (this.eSP.wo() || this.tracers.wo()) {
            for (BlockPos blockpos : orePositions) {
                Block block = aEg.theWorld.getBlockState(blockpos).getBlock();
                Color color = this.getOreColor(block);
                if (color != null) {
                    this.renderOre(blockpos, color);
                }
            }
        }
    };

    public OreESP() {
    }

    @Override
    public void onEnable() {
        this.w(true);
    }

    @Override
    public void onDisable() {
        this.w(false);
        this.updateTimer.aX();
    }

    private void w(boolean var1) {
        this.cancelScan();
        orePositions.clear();
        aEg.renderGlobal.loadRenderers();
        xrayActive = var1;
    }

    private void beginScan() {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        this.scanBuffer.clear();
        BlockPos center = new BlockPos(aEg.thePlayer.posX, aEg.thePlayer.posY, aEg.thePlayer.posZ);
        this.scanStartX = center.getX();
        this.scanStartY = center.getY();
        this.scanStartZ = center.getZ();
        this.scanRadius = this.distance.wo().intValue();
        this.scanOffsetX = -this.scanRadius;
        this.scanOffsetY = -this.scanRadius;
        this.scanOffsetZ = -this.scanRadius;
        this.scanning = true;
    }

    /** 每 tick 扫一片，单片最多 SCAN_SLICE_NANOS；扫完在同一个主线程里整体替换，无并发窗口。 */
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
            cursor.set(this.scanStartX + this.scanOffsetX,
                    this.scanStartY + this.scanOffsetY, this.scanStartZ + this.scanOffsetZ);
            // 边界区块不强行加载；可变坐标只用于查询，命中矿石后再复制进结果列表
            if (aEg.theWorld.isBlockLoaded(cursor)) {
                Block block = aEg.theWorld.getBlockState(cursor).getBlock();
                if (block != Blocks.air && this.shouldRender(block)) {
                    this.scanBuffer.add(new BlockPos(cursor));
                }
            }
            this.advanceScanCursor();
            if (System.nanoTime() >= deadline) {
                break;
            }
        }
        if (!this.scanning) {
            orePositions.clear();
            orePositions.addAll(this.scanBuffer);
            this.scanBuffer.clear();
        }
    }

    private void advanceScanCursor() {
        if (++this.scanOffsetX <= this.scanRadius) {
            return;
        }
        this.scanOffsetX = -this.scanRadius;
        if (++this.scanOffsetZ <= this.scanRadius) {
            return;
        }
        this.scanOffsetZ = -this.scanRadius;
        if (++this.scanOffsetY > this.scanRadius) {
            this.scanning = false;
        }
    }

    private void cancelScan() {
        this.scanning = false;
        this.scanBuffer.clear();
    }

    private boolean shouldRender(Block block) {
        if (this.diamond.wo() && block == Blocks.diamond_ore) {
            return true;
        } else if (this.iron.wo() && block == Blocks.iron_ore) {
            return true;
        } else if (this.gold.wo() && block == Blocks.gold_ore) {
            return true;
        } else if (this.lapis.wo() && block == Blocks.lapis_ore) {
            return true;
        } else if (!this.redstone.wo() || block != Blocks.redstone_ore && block != Blocks.lit_redstone_ore) {
            return this.coal.wo() && block == Blocks.coal_ore ? true : this.emerald.wo() && block == Blocks.emerald_ore;
        }
        return true;
    }

    private int cachedColorAlpha = -1;
    private Color diamondColor;
    private Color ironColor;
    private Color lapisColor;
    private Color redstoneColor;
    private Color coalColor;
    private Color emeraldColor;
    private Color goldColor;

    /** 透明度变了才重建颜色，避免每帧每个矿石 new Color。 */
    private void ensureColors() {
        int alpha = this.opacity.wo().intValue();
        if (alpha == this.cachedColorAlpha) {
            return;
        }
        this.cachedColorAlpha = alpha;
        this.diamondColor = new Color(0, 255, 255, alpha);
        this.ironColor = new Color(225, 225, 225, alpha);
        this.lapisColor = new Color(0, 0, 255, alpha);
        this.redstoneColor = new Color(255, 0, 0, alpha);
        this.coalColor = new Color(64, 64, 64, alpha);
        this.emeraldColor = new Color(0, 255, 0, alpha);
        this.goldColor = new Color(255, 255, 0, alpha);
    }

    private Color getOreColor(Block block) {
        this.ensureColors();
        if (block == Blocks.diamond_ore) {
            return this.diamondColor;
        } else if (block == Blocks.iron_ore) {
            return this.ironColor;
        } else if (block == Blocks.lapis_ore) {
            return this.lapisColor;
        } else if (block == Blocks.redstone_ore || block == Blocks.lit_redstone_ore) {
            return this.redstoneColor;
        } else if (block == Blocks.coal_ore) {
            return this.coalColor;
        } else if (block == Blocks.emerald_ore) {
            return this.emeraldColor;
        }
        return block == Blocks.gold_ore ? this.goldColor : null;
    }

    private void renderOre(BlockPos pos, Color color) {
        if (this.eSP.wo()) {
            this.drawEspBox(pos, color);
        }

        if (this.tracers.wo()) {
            this.drawTracer(pos, color);
        }
    }

    private void drawEspBox(BlockPos pos, Color color) {
        double dx = pos.getX() - aEg.getRenderManager().viewerPosX;
        double dy = pos.getY() - aEg.getRenderManager().viewerPosY;
        double dz = pos.getZ() - aEg.getRenderManager().viewerPosZ;
        GL11.glPushMatrix();
        GL11.glEnable(3042);
        GL11.glBlendFunc(770, 771);
        GL11.glDisable(3553);
        GL11.glDisable(2929);
        GL11.glDepthMask(false);
        GL11.glDisable(2884);
        ColorUtil.glColor(color);
        this.drawFilledBox(dx, dy, dz, dx + 1.0, dy + 1.0, dz + 1.0);
        GL11.glEnable(2884);
        GL11.glDepthMask(true);
        GL11.glEnable(2929);
        GL11.glEnable(3553);
        GL11.glDisable(3042);
        GL11.glPopMatrix();
    }

    private void drawTracer(BlockPos pos, Color color) {
        double d0 = pos.getX() + 0.5 - aEg.getRenderManager().viewerPosX;
        double d1 = pos.getY() + 0.5 - aEg.getRenderManager().viewerPosY;
        double d2 = pos.getZ() + 0.5 - aEg.getRenderManager().viewerPosZ;
        double d3 = aEg.thePlayer.lastTickPosX + (aEg.thePlayer.posX - aEg.thePlayer.lastTickPosX) * aEg.timer.bWm - aEg.getRenderManager().viewerPosX;
        double d4 = aEg.thePlayer.lastTickPosY
            + (aEg.thePlayer.posY - aEg.thePlayer.lastTickPosY) * aEg.timer.bWm
            - aEg.getRenderManager().viewerPosY
            + aEg.thePlayer.getEyeHeight();
        double d5 = aEg.thePlayer.lastTickPosZ + (aEg.thePlayer.posZ - aEg.thePlayer.lastTickPosZ) * aEg.timer.bWm - aEg.getRenderManager().viewerPosZ;
        RenderUtil.drawLine(d3, d4, d5, d0, d1, d2, color, 2.0F);
    }

    private void drawFilledBox(double minX, double minY, double minZ,
                               double maxX, double maxY, double maxZ) {
        GL11.glBegin(7);
        GL11.glVertex3d(minX, minY, minZ);
        GL11.glVertex3d(maxX, minY, minZ);
        GL11.glVertex3d(maxX, minY, maxZ);
        GL11.glVertex3d(minX, minY, maxZ);
        GL11.glVertex3d(minX, maxY, minZ);
        GL11.glVertex3d(minX, maxY, maxZ);
        GL11.glVertex3d(maxX, maxY, maxZ);
        GL11.glVertex3d(maxX, maxY, minZ);
        GL11.glVertex3d(minX, minY, maxZ);
        GL11.glVertex3d(maxX, minY, maxZ);
        GL11.glVertex3d(maxX, maxY, maxZ);
        GL11.glVertex3d(minX, maxY, maxZ);
        GL11.glVertex3d(maxX, minY, minZ);
        GL11.glVertex3d(minX, minY, minZ);
        GL11.glVertex3d(minX, maxY, minZ);
        GL11.glVertex3d(maxX, maxY, minZ);
        GL11.glVertex3d(minX, minY, minZ);
        GL11.glVertex3d(minX, minY, maxZ);
        GL11.glVertex3d(minX, maxY, maxZ);
        GL11.glVertex3d(maxX, maxY, minZ);
        GL11.glVertex3d(maxX, minY, maxZ);
        GL11.glVertex3d(maxX, minY, minZ);
        GL11.glVertex3d(maxX, maxY, minZ);
        GL11.glVertex3d(maxX, maxY, maxZ);
        GL11.glEnd();
    }

    public static boolean isESPEnabled() {
        OreESP oreesp = Client.a.g().c(OreESP.class);
        return oreesp != null && oreesp.eSP.wo();
    }

    public static int getScanDistance() {
        OreESP oreesp = Client.a.g().c(OreESP.class);
        return oreesp != null ? oreesp.distance.wo().intValue() : 32;
    }

    public static boolean isModuleEnabled() {
        OreESP oreesp = Client.a.g().c(OreESP.class);
        return oreesp != null && oreesp.isEnabled();
    }

    public static float getWorldOpacity() {
        OreESP oreesp = Client.a.g().c(OreESP.class);
        return oreesp != null && oreesp.isEnabled() ? oreesp.worldOpacity.wo().floatValue() / 255.0F : 1.0F;
    }
}
