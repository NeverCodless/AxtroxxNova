package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.input.MoveInputEvent;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.util.player.MoveUtil;
import com.alan.clients.value.Mode;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

/**
 * AutoBlockIn，移植自 Myau：
 * 选用背包里最硬的方块（黑曜石→末地石→木板…），在脚下头顶与四周寻找可放置面，
 * 静默转头（PreMotion 只改组包角度，不转视角），对准后右键放置，把自己围起来。
 * Myau 的 SwapItemEvent 物品伪装依赖其私有交换器，这里改为直接切槽并记录原槽，关闭时还原；
 * item-spoof 设置因此移除，其余设置与原版一致。
 */
@ModuleInfo(aliases = {"AutoBlockIn - Myau"}, description = "自动用硬方块把自己围起来（移植自 Myau）", category = Category.PLAYER)
public final class AutoBlockInMyau extends Module {

    private static final int[][] DIRS = {{1, 0, 0}, {0, 0, 1}, {-1, 0, 0}, {0, 0, -1}};
    private static final double INSET = 0.05;
    private static final double STEP = 0.2;
    private static final double JIT = STEP * 0.1;

    private final NumberValue range = new NumberValue("Range", this, 4.5, 3.0, 6.0, 0.1);
    private final NumberValue speed = new NumberValue("Speed", this, 20.0, 5.0, 100.0, 1.0);
    private final NumberValue placeDelay = new NumberValue("Place Delay", this, 50.0, 0.0, 200.0, 1.0);
    private final NumberValue rotationTolerance = new NumberValue("Rotation Tolerance", this, 25.0, 5.0, 100.0, 1.0);
    private final BooleanValue showProgress = new BooleanValue("Show Progress", this, true);
    private final ModeValue moveFix = new ModeValue("Move Fix", this)
            .add(new Mode<AutoBlockInMyau>("None", this) {
            }, new Mode<AutoBlockInMyau>("Silent", this) {
            }, new Mode<AutoBlockInMyau>("Strict", this) {
            })
            .setDefault("Silent");

    private final Map<String, Integer> blockScore = new HashMap<>();

    private float serverYaw;
    private float serverPitch;
    private float progress;
    private int cachedPercent = -1;
    private String cachedText = "Blocking: 0%";
    private float aimYaw;
    private float aimPitch;
    private BlockPos targetBlock;
    private EnumFacing targetFacing;
    private Vec3 targetHitVec;
    private int lastSlot = -1;
    private long lastPlaceTime;

    public AutoBlockInMyau() {
        this.blockScore.put("obsidian", 0);
        this.blockScore.put("end_stone", 1);
        this.blockScore.put("planks", 2);
        this.blockScore.put("log", 2);
        this.blockScore.put("glass", 3);
        this.blockScore.put("stained_glass", 3);
        this.blockScore.put("hardened_clay", 4);
        this.blockScore.put("stained_hardened_clay", 4);
        this.blockScore.put("cloth", 5);
    }

    @Override
    public void onEnable() {
        if (aEg.thePlayer != null) {
            this.serverYaw = aEg.thePlayer.pl;
            this.serverPitch = aEg.thePlayer.rotationPitch;
            this.aimYaw = this.serverYaw;
            this.aimPitch = this.serverPitch;
            this.progress = 0.0F;
            this.lastSlot = aEg.thePlayer.inventory.currentItem;
            this.targetBlock = null;
            this.targetFacing = null;
            this.targetHitVec = null;
            this.lastPlaceTime = 0L;
        }
    }

    @Override
    public void onDisable() {
        if (this.lastSlot != -1 && aEg.thePlayer != null && aEg.thePlayer.inventory.currentItem != this.lastSlot) {
            aEg.thePlayer.inventory.currentItem = this.lastSlot;
        }
        this.progress = 0.0F;
        this.targetBlock = null;
        this.targetFacing = null;
        this.targetHitVec = null;
    }

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        this.serverYaw = event.getYaw();
        this.serverPitch = event.getPitch();

        this.updateProgress();

        int blockSlot = this.findBestBlockSlot();
        if (blockSlot != -1 && aEg.thePlayer.inventory.currentItem != blockSlot) {
            aEg.thePlayer.inventory.currentItem = blockSlot;
        }

        ItemStack held = aEg.thePlayer.inventory.getCurrentItem();
        if (held == null || !(held.getItem() instanceof ItemBlock)) {
            this.targetBlock = null;
            this.targetFacing = null;
            this.targetHitVec = null;
            return;
        }

        this.findBestPlacement();
        if (this.targetBlock == null || this.targetFacing == null || this.targetHitVec == null) {
            return;
        }

        Vec3 eyes = aEg.thePlayer.getPositionEyes(1.0F);
        double dx = this.targetHitVec.xCoord - eyes.xCoord;
        double dy = this.targetHitVec.yCoord - eyes.yCoord;
        double dz = this.targetHitVec.zCoord - eyes.zCoord;
        double dist = Math.sqrt(dx * dx + dz * dz);

        float targetYaw = MathHelper.wrapAngleTo180_float((float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F);
        float targetPitch = (float) -Math.toDegrees(Math.atan2(dy, dist));

        float maxTurn = this.speed.wo().floatValue();
        float yawStep = MathHelper.clamp_float(MathHelper.wrapAngleTo180_float(targetYaw - this.serverYaw), -maxTurn, maxTurn);
        float pitchStep = MathHelper.clamp_float(targetPitch - this.serverPitch, -maxTurn, maxTurn);

        this.aimYaw = this.serverYaw + yawStep;
        this.aimPitch = MathHelper.clamp_float(this.serverPitch + pitchStep, -90.0F, 90.0F);

        event.setYaw(this.aimYaw);
        event.setPitch(this.aimPitch);
    };

    @EventLink
    public final Listener<MoveInputEvent> onMoveInput = event -> {
        if (aEg.thePlayer == null || this.targetBlock == null) {
            return;
        }
        if ("None".equals(this.moveFix.wo().getName())) {
            return;
        }
        if (event.getForward() == 0.0F && event.getStrafe() == 0.0F) {
            return;
        }
        MoveUtil.fixMovement(event, this.aimYaw);
    };

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        if (this.targetBlock == null || this.targetFacing == null || this.targetHitVec == null) {
            return;
        }
        if (!this.withinRotationTolerance(this.aimYaw, this.aimPitch)) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.lastPlaceTime < this.placeDelay.wo().longValue()) {
            return;
        }
        this.lastPlaceTime = now;

        MovingObjectPosition mop = this.rayTraceBlock(this.aimYaw, this.aimPitch, this.range.wo().doubleValue());
        if (mop == null || mop.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            return;
        }
        if (!mop.getBlockPos().equals(this.targetBlock) || mop.sideHit != this.targetFacing) {
            return;
        }

        ItemStack held = aEg.thePlayer.inventory.getCurrentItem();
        if (held == null || !(held.getItem() instanceof ItemBlock)) {
            return;
        }
        if (aEg.playerController.onPlayerRightClick(aEg.thePlayer, aEg.theWorld, held, this.targetBlock, this.targetFacing, mop.hitVec)) {
            aEg.thePlayer.swingItem();
            this.targetBlock = null;
            this.targetFacing = null;
            this.targetHitVec = null;
        }
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (!this.showProgress.wo() || aEg.currentScreen != null
                || aEg.gameSettings == null || aEg.gameSettings.hideGUI) {
            return;
        }
        ScaledResolution sr = event.getScaledResolution();
        // progress 只在 tick 里更新，按整百分比缓存，避免每帧 String.format
        int percent = Math.round(this.progress * 100.0F);
        if (percent != this.cachedPercent) {
            this.cachedPercent = percent;
            this.cachedText = String.format(java.util.Locale.ROOT, "Blocking: %d%%", percent);
        }
        String text = this.cachedText;
        float width = FontManager.MAIN.a(20, FontWeight.REGULAR).getStringWidth(text);
        float x = sr.getScaledWidth() / 2.0F - width / 2.0F;
        float y = sr.getScaledHeight() / 5.0F * 2.0F;
        FontManager.MAIN.a(20, FontWeight.REGULAR).b(text, x, y, this.getProgressColor().getRGB() & 16777215 | -1090519040);
    };

    private int findBestBlockSlot() {
        int bestSlot = -1;
        int bestScore = Integer.MAX_VALUE;
        for (int slot = 0; slot <= 8; slot++) {
            ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(slot);
            if (stack == null || stack.stackSize == 0 || !(stack.getItem() instanceof ItemBlock)) {
                continue;
            }
            Block block = ((ItemBlock) stack.getItem()).getBlock();
            String name = block.getUnlocalizedName().replace("tile.", "");
            Integer score = this.blockScore.get(name);
            if (score != null && score < bestScore) {
                bestScore = score;
                bestSlot = slot;
                if (score == 0) {
                    break;
                }
            }
        }
        return bestSlot;
    }

    private void findBestPlacement() {
        Vec3 playerPos = aEg.thePlayer.getPositionVector();
        BlockPos feetPos = new BlockPos(playerPos.xCoord, playerPos.yCoord, playerPos.zCoord);
        Vec3 eye = aEg.thePlayer.getPositionEyes(1.0F);
        double reach = this.range.wo().doubleValue();
        double reachSq = reach * reach;
        double rp12 = (reach + 1.0) * (reach + 1.0);
        BlockPos roofTarget = feetPos.up(2);

        if (!this.isAir(roofTarget)) {
            this.sidesAim(eye, reach, feetPos);
            return;
        }

        List<BlockData> supports = new ArrayList<>();
        int minX = (int) Math.floor(eye.xCoord - reach);
        int maxX = (int) Math.floor(eye.xCoord + reach);
        int minY = (int) Math.floor(eye.yCoord - 1.0);
        int maxY = (int) Math.floor(eye.yCoord + reach);
        int minZ = (int) Math.floor(eye.zCoord - reach);
        int maxZ = (int) Math.floor(eye.zCoord + reach);

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (this.isAir(pos)) {
                        continue;
                    }
                    double dx = x + 0.5 - eye.xCoord;
                    double dy = y + 0.5 - eye.yCoord;
                    double dz = z + 0.5 - eye.zCoord;
                    if (dx * dx + dy * dy + dz * dz > rp12) {
                        continue;
                    }
                    double d2 = this.dist2PointAABB(eye, x, y, z);
                    if (d2 > reachSq) {
                        continue;
                    }
                    Vec3 mid = new Vec3(x + 0.5, y + 0.5, z + 0.5);
                    MovingObjectPosition mop = aEg.theWorld.rayTraceBlocks(eye, mid, false, false, false);
                    if (mop == null || !mop.getBlockPos().equals(pos)) {
                        continue;
                    }
                    supports.add(new BlockData(pos, d2));
                }
            }
        }

        if (supports.isEmpty()) {
            this.sidesAim(eye, reach, feetPos);
            return;
        }
        supports.sort(Comparator.comparingDouble(data -> data.distance));
        for (BlockData support : supports) {
            if (this.tryPlaceOnBlock(support.pos, eye, reach, roofTarget)) {
                return;
            }
        }

        Queue<BlockPos> queue = new LinkedList<>();
        Map<BlockPos, BlockPos> parent = new HashMap<>();
        Set<BlockPos> visited = new HashSet<>();
        for (BlockData support : supports) {
            for (EnumFacing facing : EnumFacing.values()) {
                BlockPos node = support.pos.offset(facing);
                if (!this.isAir(node) || visited.contains(node)) {
                    continue;
                }
                visited.add(node);
                parent.put(node, null);
                queue.add(node);
            }
        }

        BlockPos endNode = null;
        int nodesSeen = 0;
        while (!queue.isEmpty() && nodesSeen < 8964) {
            BlockPos cur = queue.poll();
            nodesSeen++;
            if (cur.distanceSq(roofTarget) <= 1.5) {
                endNode = cur;
                break;
            }
            for (EnumFacing facing : EnumFacing.values()) {
                BlockPos next = cur.offset(facing);
                if (visited.contains(next) || !this.isAir(next)) {
                    continue;
                }
                visited.add(next);
                parent.put(next, cur);
                queue.add(next);
            }
        }

        if (endNode == null) {
            this.sidesAim(eye, reach, feetPos);
            return;
        }

        List<BlockPos> path = new ArrayList<>();
        for (BlockPos cur = endNode; cur != null; cur = parent.get(cur)) {
            path.add(cur);
        }
        Collections.reverse(path);

        for (BlockPos place : path) {
            if (!this.isAir(place)) {
                continue;
            }
            for (BlockData support : supports) {
                if (this.isAdjacent(support.pos, place) && this.tryPlaceOnBlock(support.pos, eye, reach, place)) {
                    return;
                }
            }
            for (EnumFacing facing : EnumFacing.values()) {
                BlockPos support = place.offset(facing);
                if (!this.isAir(support) && this.tryPlaceOnBlock(support, eye, reach, place)) {
                    return;
                }
            }
        }
        this.sidesAim(eye, reach, feetPos);
    }

    private boolean isAdjacent(BlockPos a, BlockPos b) {
        return Math.abs(a.getX() - b.getX()) + Math.abs(a.getY() - b.getY()) + Math.abs(a.getZ() - b.getZ()) == 1;
    }

    private boolean tryPlaceOnBlock(BlockPos supportBlock, Vec3 eye, double reach, BlockPos targetPos) {
        for (EnumFacing facing : EnumFacing.values()) {
            if (!supportBlock.offset(facing).equals(targetPos)) {
                continue;
            }
            int n = (int) Math.round(1.0 / STEP);
            for (int r = 0; r <= n; r++) {
                double v = MathHelper.clamp_double(r * STEP + (Math.random() * JIT * 2.0 - JIT), 0.0, 1.0);
                for (int c = 0; c <= n; c++) {
                    double u = MathHelper.clamp_double(c * STEP + (Math.random() * JIT * 2.0 - JIT), 0.0, 1.0);
                    Vec3 hitPos = this.getHitPosOnFace(supportBlock, facing, u, v);
                    float[] rot = this.getRotationsWrapped(eye, hitPos.xCoord, hitPos.yCoord, hitPos.zCoord);
                    MovingObjectPosition mop = this.rayTraceBlock(rot[0], rot[1], reach);
                    if (mop != null
                            && mop.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK
                            && mop.getBlockPos().equals(supportBlock)
                            && mop.sideHit == facing) {
                        this.targetBlock = supportBlock;
                        this.targetFacing = facing;
                        this.targetHitVec = mop.hitVec;
                        this.aimYaw = rot[0];
                        this.aimPitch = rot[1];
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private void sidesAim(Vec3 eye, double reach, BlockPos feetPos) {
        List<BlockPos> goals = new ArrayList<>();
        for (int[] dir : DIRS) {
            BlockPos headPos = feetPos.add(dir[0], 1, dir[2]);
            if (this.isAir(headPos)) {
                goals.add(headPos);
            }
        }
        for (int[] dir : DIRS) {
            BlockPos feetGoal = feetPos.add(dir[0], 0, dir[2]);
            if (this.isAir(feetGoal)) {
                goals.add(feetGoal);
            }
        }
        this.findBestForGoals(goals, eye, reach);
    }

    private void findBestForGoals(List<BlockPos> goals, Vec3 eye, double reach) {
        for (BlockPos goal : goals) {
            for (EnumFacing facing : EnumFacing.values()) {
                BlockPos support = goal.offset(facing);
                if (this.isAir(support)) {
                    continue;
                }
                Vec3 center = new Vec3(support.getX() + 0.5, support.getY() + 0.5, support.getZ() + 0.5);
                if (eye.distanceTo(center) > reach) {
                    continue;
                }
                int n = (int) Math.round(1.0 / STEP);
                for (int r = 0; r <= n; r++) {
                    double v = MathHelper.clamp_double(r * STEP + (Math.random() * JIT * 2.0 - JIT), 0.0, 1.0);
                    for (int c = 0; c <= n; c++) {
                        double u = MathHelper.clamp_double(c * STEP + (Math.random() * JIT * 2.0 - JIT), 0.0, 1.0);
                        Vec3 hitPos = this.getHitPosOnFace(support, facing.getOpposite(), u, v);
                        float[] rot = this.getRotationsWrapped(eye, hitPos.xCoord, hitPos.yCoord, hitPos.zCoord);
                        MovingObjectPosition mop = this.rayTraceBlock(rot[0], rot[1], reach);
                        if (mop != null
                                && mop.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK
                                && mop.getBlockPos().equals(support)
                                && mop.sideHit == facing.getOpposite()) {
                            this.targetBlock = support;
                            this.targetFacing = facing.getOpposite();
                            this.targetHitVec = mop.hitVec;
                            this.aimYaw = rot[0];
                            this.aimPitch = rot[1];
                            return;
                        }
                    }
                }
            }
        }
    }

    private Vec3 getHitPosOnFace(BlockPos block, EnumFacing face, double u, double v) {
        double x = block.getX() + 0.5;
        double y = block.getY() + 0.5;
        double z = block.getZ() + 0.5;
        switch (face) {
            case DOWN:
                y = block.getY() + INSET;
                x = block.getX() + u;
                z = block.getZ() + v;
                break;
            case UP:
                y = block.getY() + 1.0 - INSET;
                x = block.getX() + u;
                z = block.getZ() + v;
                break;
            case NORTH:
                z = block.getZ() + INSET;
                x = block.getX() + u;
                y = block.getY() + v;
                break;
            case SOUTH:
                z = block.getZ() + 1.0 - INSET;
                x = block.getX() + u;
                y = block.getY() + v;
                break;
            case WEST:
                x = block.getX() + INSET;
                z = block.getZ() + u;
                y = block.getY() + v;
                break;
            case EAST:
                x = block.getX() + 1.0 - INSET;
                z = block.getZ() + u;
                y = block.getY() + v;
                break;
            default:
                break;
        }
        return new Vec3(x, y, z);
    }

    private boolean isAir(BlockPos pos) {
        Block block = aEg.theWorld.getBlockState(pos).getBlock();
        return block == Blocks.air
                || block == Blocks.water
                || block == Blocks.flowing_water
                || block == Blocks.lava
                || block == Blocks.flowing_lava
                || block == Blocks.fire;
    }

    private void updateProgress() {
        Vec3 playerPos = aEg.thePlayer.getPositionVector();
        BlockPos feetPos = new BlockPos(playerPos.xCoord, playerPos.yCoord, playerPos.zCoord);
        int filled = 0;
        if (!this.isAir(feetPos.up(2))) {
            filled++;
        }
        for (int[] dir : DIRS) {
            if (!this.isAir(feetPos.add(dir[0], 0, dir[2]))) {
                filled++;
            }
            if (!this.isAir(feetPos.add(dir[0], 1, dir[2]))) {
                filled++;
            }
        }
        this.progress = (float) filled / 9.0F;
    }

    private Color getProgressColor() {
        if (this.progress <= 0.33F) {
            return new Color(255, 85, 85);
        }
        return this.progress <= 0.66F ? new Color(255, 255, 85) : new Color(85, 255, 85);
    }

    private MovingObjectPosition rayTraceBlock(float yaw, float pitch, double reach) {
        float yawRad = (float) Math.toRadians(yaw);
        float pitchRad = (float) Math.toRadians(pitch);
        double x = -Math.sin(yawRad) * Math.cos(pitchRad);
        double y = -Math.sin(pitchRad);
        double z = Math.cos(yawRad) * Math.cos(pitchRad);
        Vec3 start = aEg.thePlayer.getPositionEyes(1.0F);
        Vec3 end = start.addVector(x * reach, y * reach, z * reach);
        return aEg.theWorld.rayTraceBlocks(start, end, false, false, false);
    }

    private boolean withinRotationTolerance(float targetYaw, float targetPitch) {
        float dy = Math.abs(MathHelper.wrapAngleTo180_float(targetYaw - this.serverYaw));
        float dp = Math.abs(MathHelper.wrapAngleTo180_float(targetPitch - this.serverPitch));
        float tolerance = this.rotationTolerance.wo().floatValue();
        return dy <= tolerance && dp <= tolerance;
    }

    private double dist2PointAABB(Vec3 point, int x, int y, int z) {
        double cx = MathHelper.clamp_double(point.xCoord, x, x + 1.0);
        double cy = MathHelper.clamp_double(point.yCoord, y, y + 1.0);
        double cz = MathHelper.clamp_double(point.zCoord, z, z + 1.0);
        double dx = point.xCoord - cx;
        double dy = point.yCoord - cy;
        double dz = point.zCoord - cz;
        return dx * dx + dy * dy + dz * dz;
    }

    private float[] getRotationsWrapped(Vec3 eye, double tx, double ty, double tz) {
        double dx = tx - eye.xCoord;
        double dy = ty - eye.yCoord;
        double dz = tz - eye.zCoord;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = MathHelper.wrapAngleTo180_float((float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F);
        float pitch = (float) Math.toDegrees(-Math.atan2(dy, horizontal));
        return new float[]{yaw, pitch};
    }

    private static final class BlockData {
        private final BlockPos pos;
        private final double distance;

        private BlockData(BlockPos pos, double distance) {
            this.pos = pos;
            this.distance = distance;
        }
    }
}
