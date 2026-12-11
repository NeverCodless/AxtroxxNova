package com.alan.clients.module.impl.combat;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.other.TeamsExhibition;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.util.player.BlockPlaceUtil;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * AutoTrap，移植自 AirClient / LiquidBounce legacy（GPL-3.0，按逻辑独立重写）：
 * 自动在目标四周/头顶放方块困人（Full/Top/Feet）。用计算朝向 raytrace 校验能看见点击面，
 * 静默切槽放置（BlockPlaceUtil），放置前发 C05 视角包。排除好友/同队/机器人。
 * 原版对空气格取碰撞箱判实体遮挡（恒 null）的写法改为目标格整块 AABB 判遮挡。
 */
@ModuleInfo(aliases = {"AutoTrap - AirClient"}, description = "自动放方块困人（移植自 AirClient）", category = Category.COMBAT)
public final class AutoTrapAirClient extends Module {

    private static final EnumFacing[] HORIZONTAL = {EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.EAST, EnumFacing.WEST};

    private final NumberValue range = new NumberValue("Range", this, 5.0, 1.0, 6.0, 0.5);
    private final NumberValue placeDelay = new NumberValue("Place Delay", this, 300.0, 0.0, 1000.0, 25.0);
    private final BooleanValue swing = new BooleanValue("Swing", this, true);
    private final BooleanValue mark = new BooleanValue("Mark", this, true);
    private final ModeValue trapMode = new ModeValue("Trap Mode", this)
            .add(new SubMode("Full")).add(new SubMode("Top")).add(new SubMode("Feet")).setDefault("Full");

    private long lastPlace;
    private BlockPos currentTarget;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        EntityPlayer target = this.findTarget();
        if (target == null) {
            this.currentTarget = null;
            return;
        }
        int blockSlot = BlockPlaceUtil.findBlockSlot();
        if (blockSlot == -1) {
            this.currentTarget = null;
            return;
        }
        BlockPos targetPos = new BlockPos(target.posX, target.posY, target.posZ);
        List<BlockPos> positions = new ArrayList<>();
        String mode = this.trapMode.wo().getName();
        if (!"Top".equals(mode)) {
            for (EnumFacing side : HORIZONTAL) {
                positions.add(targetPos.offset(side));
            }
        }
        if (!"Feet".equals(mode)) {
            // 头顶格用 up(2)：up(1) 是目标身体所在格，会被实体遮挡判定恒拒
            positions.add(targetPos.up(2));
        }
        List<BlockPos> valid = new ArrayList<>();
        Map<BlockPos, BlockPlaceUtil.PlaceData> dataMap = new HashMap<>();
        for (BlockPos pos : positions) {
            if (aEg.theWorld.isAirBlock(pos)) {
                BlockPlaceUtil.PlaceData data = BlockPlaceUtil.findPlaceData(pos);
                if (data != null) {
                    valid.add(pos);
                    dataMap.put(pos, data);
                }
            }
        }
        valid.sort(Comparator.comparingDouble(aEg.thePlayer::getDistanceSq));
        long now = System.currentTimeMillis();
        for (BlockPos pos : valid) {
            BlockPlaceUtil.PlaceData data = dataMap.get(pos);
            Vec3 face = BlockPlaceUtil.faceCenter(data.clickPos, data.side);
            float[] rot = BlockPlaceUtil.rotationTo(face);
            MovingObjectPosition raytrace = BlockPlaceUtil.raytrace(rot[0], rot[1], aEg.playerController.getBlockReachDistance());
            if (raytrace == null || raytrace.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK
                    || !raytrace.getBlockPos().equals(data.clickPos) || raytrace.sideHit != data.side) {
                continue;
            }
            this.currentTarget = pos;
            if (now - this.lastPlace >= this.placeDelay.wo().longValue()) {
                PacketUtil.sendNoEvent(new C03PacketPlayer.C05PacketPlayerLook(rot[0], rot[1], aEg.thePlayer.onGround));
                BlockPlaceUtil.place(blockSlot, data.clickPos, data.side, face, this.swing.wo());
                this.lastPlace = now;
            }
            break;
        }
    };

    private EntityPlayer findTarget() {
        double maxSq = this.range.wo().doubleValue() * this.range.wo().doubleValue();
        EntityPlayer best = null;
        double bestSq = maxSq;
        for (EntityPlayer player : aEg.theWorld.playerEntities) {
            if (player == aEg.thePlayer || player.isDead
                    || FriendManager.isFriend(player.getName())
                    || TeamsExhibition.isSameTeam(player)
                    || Client.a.getBotManager().a(player)) {
                continue;
            }
            double distSq = aEg.thePlayer.getDistanceSqToEntity(player);
            if (distSq < bestSq) {
                bestSq = distSq;
                best = player;
            }
        }
        return best;
    }

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (this.mark.wo() && this.currentTarget != null && aEg.theWorld != null) {
            RenderUtil.color(new Color(255, 50, 50, 100));
            RenderUtil.drawBoundingBox(new AxisAlignedBB(this.currentTarget, this.currentTarget.add(1, 1, 1)));
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorld = event -> {
        this.currentTarget = null;
        this.lastPlace = 0L;
    };

    @Override
    public void onDisable() {
        this.currentTarget = null;
        this.lastPlace = 0L;
    }
}