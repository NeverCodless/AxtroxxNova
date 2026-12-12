package com.alan.clients.module.impl.player;

import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.Module;
import com.alan.clients.module.impl.combat.KillAura;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.util.rotation.RotationUtil;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.util.vector.Vector3d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBrewingStand;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockFurnace;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.server.S24PacketBlockAction;
import net.minecraft.network.play.server.S2DPacketOpenWindow;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBrewingStand;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

/**
 * ChestAura 公用底座，行为对照 Myau/Komorebi 的 ChestAura：
 * 扫描已加载的箱子/熔炉/酿造台，延迟到点后转向并用 C08 打开，记录已开过的坐标防止反复开。
 * 支持隔墙、射线可见性、挥臂/仅动画包、以及玩家正在用物品/爬梯/开容器/战斗时暂停。
 */
public abstract class ChestAuraBase extends Module {

    private static final EnumFacing[] HORIZONTALS = {
            EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.WEST, EnumFacing.EAST
    };

    protected NumberValue range;
    protected BooleanValue throughWalls;
    protected NumberValue delay;
    protected NumberValue rotationSpeed;
    protected BooleanValue swing;
    protected BooleanValue openFurnace;

    private static final long RETRY_TIMEOUT = 2000L;

    private final Set<Long> opened = ConcurrentHashMap.newKeySet();
    private final List<BlockPos> candidates = new ArrayList<>();
    /** 已发交互但还没被服务端确认的坐标 → 发出时间，超时后放开重试 */
    private final Map<Long, Long> pending = new ConcurrentHashMap<>();
    private volatile boolean containerOpened;
    private long lastOpen;
    private Object lastWorld;
    private int expandedCount = -1;

    protected ChestAuraBase(double rangeDefault, boolean throughWallsDefault, double delayDefault,
                            double speedDefault, boolean swingDefault, boolean openFurnaceDefault) {
        this.range = new NumberValue("Range", this, rangeDefault, 1.0, 6.0, 0.5);
        this.throughWalls = new BooleanValue("Through Walls", this, throughWallsDefault);
        this.delay = new NumberValue("Open Delay", this, delayDefault, 0.0, 1000.0, 10.0);
        this.rotationSpeed = new NumberValue("Rotation Speed", this, speedDefault, 5.0, 180.0, 5.0);
        this.swing = new BooleanValue("Swing", this, swingDefault);
        this.openFurnace = new BooleanValue("Furnaces", this, openFurnaceDefault);
    }

    @EventLink
    public final Listener<PacketReceiveEvent> onPacket = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (!this.isEnabled()) {
            return;
        }
        // 服务端真的打开容器了，说明刚才那次交互成功
        if (event.getPacket() instanceof S2DPacketOpenWindow) {
            this.containerOpened = true;
            return;
        }
        if (!(event.getPacket() instanceof S24PacketBlockAction) || ((S24PacketBlockAction) (event.getPacket())).getData2() != 1) {
            return;
        }
        // 网络线程只记坐标，方块查询与邻接展开留到主线程
        this.opened.add(((S24PacketBlockAction) (event.getPacket())).getBlockPosition().toLong());
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        if (this.lastWorld != aEg.theWorld) {
            this.lastWorld = aEg.theWorld;
            this.opened.clear();
            this.pending.clear();
            this.expandedCount = -1;
        }
        this.flushPending();
        if (aEg.thePlayer.isUsingItem() || aEg.thePlayer.isOnLadder()) {
            return;
        }
        KillAura aura = this.e(KillAura.class);
        if (aura != null && aura.isEnabled() && aura.jE != null) {
            return;
        }
        if (System.currentTimeMillis() - this.lastOpen < this.delay.wo().doubleValue()) {
            return;
        }
        // 每 20 tick 放一帧，避免高刷新率下每帧都发交互包
        if (aEg.thePlayer.ticksExisted % 20 == 0) {
            return;
        }

        this.markChestsInUse();
        this.expandOpenedChests();

        // 复用同一个列表，避免每 tick 分配（每 20 tick 才真正走一次）
        this.candidates.clear();
        List<BlockPos> candidates = this.candidates;
        for (TileEntity tile : aEg.theWorld.loadedTileEntityList) {
            if (!(tile instanceof TileEntityChest)
                    && !(this.openFurnace.wo() && (tile instanceof TileEntityFurnace
                    || tile instanceof TileEntityBrewingStand))) {
                continue;
            }
            BlockPos pos = tile.getPos();
            if (pos == null || this.opened.contains(pos.toLong())) {
                continue;
            }
            Block block = aEg.theWorld.getBlockState(pos).getBlock();
            if (!(block instanceof BlockChest)
                    && !(this.openFurnace.wo() && (block instanceof BlockFurnace
                    || block instanceof BlockBrewingStand))) {
                continue;
            }
            double distance = aEg.thePlayer.getDistanceSq(pos);
            double max = Math.min(this.range.wo().doubleValue(), aEg.playerController.getBlockReachDistance());
            if (distance > max * max) {
                continue;
            }
            candidates.add(pos);
        }
        if (candidates.isEmpty()) {
            return;
        }
        candidates.sort(Comparator.comparingDouble(pos -> aEg.thePlayer.getDistanceSq(pos)));

        for (BlockPos pos : candidates) {
            Vec3 eyes = new Vec3(aEg.thePlayer.posX, aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight(), aEg.thePlayer.posZ);
            Vec3 center = new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            if (!this.throughWalls.wo()) {
                MovingObjectPosition ray = aEg.theWorld.rayTraceBlocks(eyes, center, false, true, false);
                if (ray == null || ray.getBlockPos() == null || !ray.getBlockPos().equals(pos)) {
                    continue;
                }
            }

            Vector2f rotations = RotationUtil.c(
                    new Vector3d(eyes.xCoord, eyes.yCoord, eyes.zCoord),
                    new Vector3d(center.xCoord, center.yCoord, center.zCoord));
            RotationComponent.setRotations(rotations, this.rotationSpeed.wo().doubleValue(), MovementFix.NORMAL);
            // 交互面用 UP，命中点取方块上表面中心；服务端主要校验距离与朝向
            PacketUtil.send(new C08PacketPlayerBlockPlacement(pos, EnumFacing.UP.getIndex(),
                    aEg.thePlayer.getHeldItem(), 0.5F, 1.0F, 0.5F));
            if (this.swing.wo()) {
                aEg.thePlayer.swingItem();
            }
            this.markOpened(pos, true);
            this.lastOpen = System.currentTimeMillis();
            return;
        }
    };

    private void markChestsInUse() {
        for (TileEntity tile : aEg.theWorld.loadedTileEntityList) {
            if (tile instanceof TileEntityChest && ((TileEntityChest) (tile)).numPlayersUsing > 0) {
                // 别人正在用的箱子只标脏，不进重试队列，避免反复撞锁
                this.markOpened(((TileEntityChest) (tile)).getPos(), false);
            }
        }
    }

    /** 大箱子两半共享一个 GUI，两个坐标都要记，否则下一 tick 会点另一半。 */
    private void markOpened(BlockPos pos, boolean track) {
        long key = pos.toLong();
        this.opened.add(key);
        if (track) {
            this.pending.put(key, System.currentTimeMillis());
        }
    }

    /**
     * 主线程结算待确认的交互：
     * 收到打开窗口包说明成功，清空队列；超时仍未收到说明这次交互被服务端丢了（距离/朝向/区块未加载），
     * 从 opened 里放开坐标以便下一轮重新尝试。每 tick 只扫 pending，不遍历世界。
     */
    private void flushPending() {
        if (this.containerOpened) {
            this.containerOpened = false;
            this.pending.clear();
            return;
        }
        if (this.pending.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        boolean changed = false;
        for (Map.Entry<Long, Long> entry : new ArrayList<>(this.pending.entrySet())) {
            if (now - entry.getValue() < RETRY_TIMEOUT) {
                continue;
            }
            this.pending.remove(entry.getKey());
            this.release(BlockPos.fromLong(entry.getKey()));
            changed = true;
        }
        if (changed) {
            // 坐标集合变了，强制下一轮重新展开大箱子邻接
            this.expandedCount = -1;
        }
    }

    /**
     * 放开一个开失败的坐标；大箱子两半共享 GUI，必须一起放开，
     * 否则下一轮 expandOpenedChests 会通过另一半把坐标重新加回来，导致永远不重试。
     */
    private void release(BlockPos pos) {
        this.opened.remove(pos.toLong());
        Block block = aEg.theWorld.getBlockState(pos).getBlock();
        if (!(block instanceof BlockChest)) {
            return;
        }
        for (EnumFacing facing : HORIZONTALS) {
            BlockPos neighbor = pos.offset(facing);
            if (aEg.theWorld.getBlockState(neighbor).getBlock() == block) {
                this.opened.remove(neighbor.toLong());
            }
        }
    }

    /** 主线程展开：给已记录的箱子补上相邻的另一半坐标。 */
    private void expandOpenedChests() {
        // 没有新增坐标就不必每 tick 重扫一遍，避免已开箱子越多越卡
        if (this.opened.size() == this.expandedCount) {
            return;
        }
        for (long key : new ArrayList<>(this.opened)) {
            BlockPos pos = BlockPos.fromLong(key);
            Block block = aEg.theWorld.getBlockState(pos).getBlock();
            if (!(block instanceof BlockChest)) {
                continue;
            }
            for (EnumFacing facing : HORIZONTALS) {
                BlockPos neighbor = pos.offset(facing);
                if (aEg.theWorld.getBlockState(neighbor).getBlock() == block) {
                    this.opened.add(neighbor.toLong());
                }
            }
        }
        this.expandedCount = this.opened.size();
    }

    @Override
    public void onEnable() {
        this.opened.clear();
        this.pending.clear();
        this.containerOpened = false;
        this.expandedCount = -1;
        this.lastOpen = 0L;
    }

    @Override
    public void onDisable() {
        this.opened.clear();
        this.pending.clear();
        this.containerOpened = false;
        this.expandedCount = -1;
        this.lastWorld = null;
    }
}
