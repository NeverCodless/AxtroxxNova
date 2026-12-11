package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.util.player.BlockPlaceUtil;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * BedDefender，移植自 AirClient / LiquidBounce legacy（GPL-3.0，按逻辑独立重写）：
 * 扫描附近的床，自动在其五面（上/北/南/东/西）的空气格放方块护床（BedWars 实用）。
 * 默认仅潜行时生效。放置走「找实心邻居点击 + raytrace 校验」的正确路径
 * （原版对空气格直接 onPlayerRightClick 的写法不可靠，已修正）。扫描每 5 tick 一次。
 */
@ModuleInfo(aliases = {"BedDefender - AirClient"}, description = "自动放方块护床（移植自 AirClient）", category = Category.PLAYER)
public final class BedDefenderAirClient extends Module {

    private static final EnumFacing[] DEFENCE_FACES = {EnumFacing.UP, EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.EAST, EnumFacing.WEST};
    private static final int SCAN_RADIUS = 4;

    private final NumberValue placeDelay = new NumberValue("Place Delay", this, 500.0, 0.0, 1000.0, 25.0);
    private final BooleanValue swing = new BooleanValue("Swing", this, true);
    private final BooleanValue mark = new BooleanValue("Mark", this, false);
    private final BooleanValue onSneakOnly = new BooleanValue("On Sneak Only", this, true);

    private final List<BlockPos> defenceBlocks = new ArrayList<>();
    private BlockPos blockPosition;
    private long lastPlace;
    private int scanTicks;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        if (this.onSneakOnly.wo() && !aEg.gameSettings.keyBindSneak.isKeyDown()) {
            return;
        }
        if (this.scanTicks++ % 5 == 0) {
            this.rebuildDefenceBlocks();
        }
        if (this.defenceBlocks.isEmpty()) {
            this.blockPosition = null;
            return;
        }
        int blockSlot = BlockPlaceUtil.findBlockSlot();
        if (blockSlot == -1) {
            this.blockPosition = null;
            return;
        }
        long now = System.currentTimeMillis();
        // 按距离逐个尝试，最近格被遮挡/不可见时继续下一格，避免卡死在一格
        for (BlockPos pos : this.defenceBlocks) {
            BlockPlaceUtil.PlaceData data = BlockPlaceUtil.findPlaceData(pos);
            if (data == null) {
                continue;
            }
            Vec3 face = BlockPlaceUtil.faceCenter(data.clickPos, data.side);
            float[] rot = BlockPlaceUtil.rotationTo(face);
            MovingObjectPosition raytrace = BlockPlaceUtil.raytrace(rot[0], rot[1], aEg.playerController.getBlockReachDistance());
            if (raytrace == null || raytrace.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK
                    || !raytrace.getBlockPos().equals(data.clickPos) || raytrace.sideHit != data.side) {
                continue;
            }
            this.blockPosition = pos;
            if (now - this.lastPlace >= this.placeDelay.wo().longValue()) {
                PacketUtil.sendNoEvent(new C03PacketPlayer.C05PacketPlayerLook(rot[0], rot[1], aEg.thePlayer.onGround));
                BlockPlaceUtil.place(blockSlot, data.clickPos, data.side, face, this.swing.wo());
                this.lastPlace = now;
            }
            break;
        }
    };

    private void rebuildDefenceBlocks() {
        this.defenceBlocks.clear();
        int px = (int) Math.floor(aEg.thePlayer.posX);
        int py = (int) Math.floor(aEg.thePlayer.posY);
        int pz = (int) Math.floor(aEg.thePlayer.posZ);
        Set<BlockPos> beds = new HashSet<>();
        for (int x = px - SCAN_RADIUS; x <= px + SCAN_RADIUS; x++) {
            for (int y = py - SCAN_RADIUS; y <= py + SCAN_RADIUS; y++) {
                for (int z = pz - SCAN_RADIUS; z <= pz + SCAN_RADIUS; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (!aEg.theWorld.isBlockLoaded(pos)) {
                        continue;
                    }
                    if (aEg.theWorld.getBlockState(pos).getBlock() == Blocks.bed) {
                        beds.add(pos);
                    }
                }
            }
        }
        Set<BlockPos> seen = new HashSet<>();
        for (BlockPos bed : beds) {
            for (EnumFacing face : DEFENCE_FACES) {
                BlockPos pos = bed.offset(face);
                if (!beds.contains(pos) && aEg.theWorld.isAirBlock(pos) && seen.add(pos)) {
                    this.defenceBlocks.add(pos);
                }
            }
        }
        this.defenceBlocks.sort(Comparator.comparingDouble(aEg.thePlayer::getDistanceSq));
    }

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (this.mark.wo() && this.blockPosition != null && aEg.theWorld != null) {
            RenderUtil.color(new Color(68, 117, 255, 100));
            RenderUtil.drawBoundingBox(new AxisAlignedBB(this.blockPosition, this.blockPosition.add(1, 1, 1)));
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorld = event -> this.reset();

    private void reset() {
        this.defenceBlocks.clear();
        this.blockPosition = null;
        this.lastPlace = 0L;
        this.scanTicks = 0;
    }

    @Override
    public void onDisable() {
        this.reset();
    }
}