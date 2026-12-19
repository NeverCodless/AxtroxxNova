package com.alan.clients.module.impl.other;

import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.util.rotation.RotationUtil;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.util.vector.Vector3d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.init.Blocks;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Extinguish，移植自 FDPClient（GPL-3.0，按逻辑独立重写）：
 * 自动破坏玩家周围的火焰方块（贴近后发 C07 START/STOP 秒破），可隔墙、可调范围/延迟，可选 ESP。
 * 原版挥手包 C0A 在本 jar 被裁，Swing 模式只保留 Normal（swingItem）与 None。
 */
@ModuleInfo(aliases = {"Extinguish - FDPClient"}, description = "自动灭火（移植自 FDPClient）", category = Category.PLAYER)
public final class ExtinguishFDPClient extends Module {

    private final NumberValue range = new NumberValue("Range", this, 4.5, 1.0, 6.0, 0.5);
    private final BooleanValue throughWalls = new BooleanValue("Through Walls", this, false);
    private final NumberValue delay = new NumberValue("Delay", this, 0.0, 0.0, 20.0, 1.0);
    private final BooleanValue swing = new BooleanValue("Swing", this, true);
    private final BooleanValue esp = new BooleanValue("ESP", this, true);

    private final List<BlockPos> fireBlocks = new ArrayList<>();
    private long lastBreak;
    /** 每 3 tick 重扫一次火方块：11³~15³ 次 getBlockState 每 tick 全跑会明显掉帧，ESP 与拆火共用扫描结果。 */
    private int scanTicks;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.scanTicks++ % 3 == 0) {
            this.fireBlocks.clear();
            int r = this.range.wo().intValue() + 1;
            double maxSq = this.range.wo().doubleValue() * this.range.wo().doubleValue();
            BlockPos origin = new BlockPos(aEg.thePlayer.posX, aEg.thePlayer.posY, aEg.thePlayer.posZ);
            for (int x = -r; x <= r; x++) {
                for (int y = -r; y <= r; y++) {
                    for (int z = -r; z <= r; z++) {
                        BlockPos pos = origin.add(x, y, z);
                        if (aEg.thePlayer.getDistanceSq(pos) > maxSq) {
                            continue;
                        }
                        if (!aEg.theWorld.isBlockLoaded(pos) || aEg.theWorld.getBlockState(pos).getBlock() != Blocks.fire) {
                            continue;
                        }
                        this.fireBlocks.add(pos);
                    }
                }
            }
        }
        if (this.fireBlocks.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.lastBreak < this.delay.wo().longValue() * 50L) {
            return;
        }
        this.fireBlocks.sort(Comparator.comparingDouble(aEg.thePlayer::getDistanceSq));
        Vec3 eyes = aEg.thePlayer.getPositionEyes(1.0F);
        for (BlockPos pos : this.fireBlocks) {
            if (!this.throughWalls.wo()) {
                Vec3 center = new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
                MovingObjectPosition hit = aEg.theWorld.rayTraceBlocks(eyes, center, false, true, false);
                if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK
                        || !hit.getBlockPos().equals(pos)) {
                    continue;
                }
            }
            Vector3d eye = new Vector3d(eyes.xCoord, eyes.yCoord, eyes.zCoord);
            Vector3d aim = new Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            Vector2f rotations = RotationUtil.c(eye, aim);
            RotationComponent.setRotations(rotations, 360.0F, MovementFix.NORMAL);
            PacketUtil.sendNoEvent(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.START_DESTROY_BLOCK, pos, EnumFacing.UP));
            PacketUtil.sendNoEvent(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.STOP_DESTROY_BLOCK, pos, EnumFacing.UP));
            if (this.swing.wo()) {
                aEg.thePlayer.swingItem();
            }
            this.lastBreak = now;
            break;
        }
    };

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (!this.esp.wo() || aEg.theWorld == null || this.fireBlocks.isEmpty()) {
            return;
        }
        RenderUtil.color(new Color(255, 120, 40, 160));
        for (BlockPos pos : this.fireBlocks) {
            RenderUtil.drawBoundingBox(new AxisAlignedBB(pos, pos.add(1, 1, 1)));
        }
    };

    @Override
    public void onDisable() {
        this.fireBlocks.clear();
        this.lastBreak = 0L;
        this.scanTicks = 0;
    }
}