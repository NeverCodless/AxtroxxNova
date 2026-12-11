package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.network.play.server.S21PacketChunkData;
import net.minecraft.network.play.server.S22PacketMultiBlockChange;
import net.minecraft.network.play.server.S23PacketBlockChange;
import net.minecraft.network.play.server.S26PacketMapChunkBulk;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;

import java.awt.Color;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * NewChunks，移植自 FDPClient（GPL-3.0，按逻辑独立重写）：
 * 通过区块数据包区分「新生成」与「旧加载」区块——旧区块里出现流动水/岩浆的
 * 方块更新说明该区块是新生成的（旧区块的液体早已静止）。在地面高度画区块框。
 * 包事件在 Netty 线程，用 ConcurrentHashMap 存状态；key 用打包 long，避免每帧
 * 为邻近查询 new ChunkCoordIntPair；远处区块定期逐出，防止长途跑图无界增长。
 */
@ModuleInfo(aliases = {"NewChunks - FDPClient"}, description = "新生成区块标记（移植自 FDPClient）", category = Category.RENDER)
public final class NewChunksFDPClient extends Module {

    private final NumberValue renderDistance = new NumberValue("Render Distance", this, 32.0, 4.0, 128.0, 1.0);
    private final NumberValue renderY = new NumberValue("Render Y", this, 0.0, -64.0, 320.0, 1.0);
    private final BooleanValue autoY = new BooleanValue("Auto Y", this, false);
    private final BooleanValue smooth = new BooleanValue("Smooth", this, true);
    private final BooleanValue persist = new BooleanValue("Persist", this, true);
    private final ColorValue newColor = new ColorValue("New Color", this, new Color(0, 255, 0, 80));
    private final ColorValue oldColor = new ColorValue("Old Color", this, new Color(255, 0, 0, 80));

    private final Map<Long, Boolean> chunks = new ConcurrentHashMap<>();
    private int evictFrames;

    private static long key(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) | (chunkZ & 0xFFFFFFFFL);
    }

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        Object packet = event.getPacket();
        if (packet instanceof S21PacketChunkData) {
            long pos = key(((S21PacketChunkData) (packet)).getChunkX(), ((S21PacketChunkData) (packet)).getChunkZ());
            if (((S21PacketChunkData) (packet)).getExtractedSize() == 0) {
                if (!this.persist.wo()) {
                    this.chunks.remove(pos);
                }
            } else {
                this.chunks.putIfAbsent(pos, false);
            }
        } else if (packet instanceof S26PacketMapChunkBulk) {
            for (int i = 0; i < ((S26PacketMapChunkBulk) (packet)).getChunkCount(); i++) {
                this.chunks.putIfAbsent(key(((S26PacketMapChunkBulk) (packet)).getChunkX(i), ((S26PacketMapChunkBulk) (packet)).getChunkZ(i)), false);
            }
        } else if (packet instanceof S22PacketMultiBlockChange) {
            for (S22PacketMultiBlockChange.BlockUpdateData update : ((S22PacketMultiBlockChange) (packet)).getChangedBlocks()) {
                if (update != null && isFlowing(update.getBlockState().getBlock())) {
                    this.mark(update.getPos());
                }
            }
        } else if (packet instanceof S23PacketBlockChange) {
            if (isFlowing(((S23PacketBlockChange) (packet)).getBlockState().getBlock())) {
                this.mark(((S23PacketBlockChange) (packet)).getBlockPosition());
            }
        }
    };

    private static boolean isFlowing(Block block) {
        return block == Blocks.flowing_water || block == Blocks.flowing_lava;
    }

    private void mark(BlockPos pos) {
        this.chunks.put(key(pos.getX() >> 4, pos.getZ() >> 4), true);
    }

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || this.chunks.isEmpty()) {
            return;
        }
        double maxDist = this.renderDistance.wo().doubleValue() * 16.0;
        double maxDistSq = maxDist * maxDist;
        // 定期逐出远超渲染距离的区块，长途跑图不会无限累积
        if (++this.evictFrames % 60 == 0) {
            double farSq = maxDistSq * 4.0;
            this.chunks.entrySet().removeIf(entry -> {
                long k = entry.getKey();
                double cx = ((int) (k >> 32) << 4) + 8.0;
                double cz = ((int) k << 4) + 8.0;
                return aEg.thePlayer.getDistanceSq(cx, aEg.thePlayer.posY, cz) > farSq;
            });
        }
        double drawY = this.autoY.wo() ? aEg.thePlayer.posY - 100.0 : this.renderY.wo().doubleValue();
        Color newC = this.newColor.wo();
        Color oldC = this.oldColor.wo();

        for (Map.Entry<Long, Boolean> entry : this.chunks.entrySet()) {
            long k = entry.getKey();
            boolean isNew = entry.getValue();
            int chunkXPos = (int) (k >> 32);
            int chunkZPos = (int) k;
            int chunkX = chunkXPos << 4;
            int chunkZ = chunkZPos << 4;
            if (aEg.thePlayer.getDistanceSq(chunkX + 8.0, aEg.thePlayer.posY, chunkZ + 8.0) > maxDistSq) {
                continue;
            }
            Color color = isNew ? newC : oldC;
            if (this.smooth.wo() && !isNew) {
                double weight = 0.0;
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        if (dx == 0 && dz == 0) {
                            continue;
                        }
                        // long key 查询，零分配
                        Boolean neighbor = this.chunks.get(key(chunkXPos + dx, chunkZPos + dz));
                        if (Boolean.TRUE.equals(neighbor)) {
                            int dist = Math.max(Math.abs(dx), Math.abs(dz));
                            weight += (3.0 - dist) / 2.0;
                        }
                    }
                }
                if (weight > 0.0) {
                    float ratio = (float) Math.min(1.0, weight / 12.0);
                    color = lerp(oldC, newC, ratio);
                }
            }
            RenderUtil.color(color);
            RenderUtil.drawBoundingBox(new AxisAlignedBB(chunkX, drawY, chunkZ, chunkX + 16.0, drawY + 0.01, chunkZ + 16.0));
        }
    };

    private static Color lerp(Color a, Color b, float t) {
        return new Color(
                (int) (a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t),
                (int) (a.getAlpha() + (b.getAlpha() - a.getAlpha()) * t));
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.chunks.clear();

    @Override
    public void onDisable() {
        this.chunks.clear();
    }
}