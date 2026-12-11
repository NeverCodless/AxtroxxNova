package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.util.player.BlockPlaceUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.block.Block;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * AutoBlockIn，移植自 LeaderClient（按逻辑独立重写，简化版）：
 * 自动用方块把自己封起来（脚部四周 + 头部四周 + 头顶共 9 格），按材质评分优先选黑曜石等硬块。
 * 复用 BlockPlaceUtil 的「找实心邻居 + raytrace 校验 + 静默切槽放置」。
 * 原版含 BFS 空中寻路与渐进转头，本简化版直接对每个空气格找邻居放置，逻辑更稳；
 * 进度 HUD 显示已封比例。
 */
@ModuleInfo(aliases = {"AutoBlockIn - LeaderClient"}, description = "自动方块封身（移植自 LeaderClient，简化版）", category = Category.PLAYER)
public final class AutoBlockInLeaderClient extends Module {

    private static final EnumFacing[] HORIZONTAL = {EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.EAST, EnumFacing.WEST};
    private static final Map<String, Integer> BLOCK_SCORE = new HashMap<>();

    static {
        BLOCK_SCORE.put("obsidian", 0);
        BLOCK_SCORE.put("whiteStone", 1);
        BLOCK_SCORE.put("wood", 2);
        BLOCK_SCORE.put("log", 2);
        BLOCK_SCORE.put("glass", 3);
        BLOCK_SCORE.put("stainedGlass", 3);
        BLOCK_SCORE.put("clayHardened", 4);
        BLOCK_SCORE.put("clayHardenedStained", 4);
        BLOCK_SCORE.put("cloth", 5);
    }

    private final NumberValue range = new NumberValue("Range", this, 4.5, 3.0, 6.0, 0.5);
    private final NumberValue placeDelay = new NumberValue("Place Delay", this, 50.0, 0.0, 200.0, 10.0);
    private final BooleanValue showProgress = new BooleanValue("Show Progress", this, true);

    private long lastPlace;
    private float progress;
    private float cachedProgress = -1.0F;
    private String cachedText = "Blocking: 0%";
    private int cachedColor = 0xFFFFFFFF;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        int bestSlot = findBestBlockSlot();
        if (bestSlot == -1) {
            this.progress = 0.0F;
            return;
        }
        BlockPos feet = new BlockPos(aEg.thePlayer.posX, aEg.thePlayer.posY, aEg.thePlayer.posZ);
        List<BlockPos> surround = new ArrayList<>();
        for (EnumFacing side : HORIZONTAL) {
            surround.add(feet.offset(side));
            surround.add(feet.up().offset(side));
        }
        surround.add(feet.up(2));

        // 先廉价统计进度；冷却期内直接返回，避免每 tick 空跑 findPlaceData（遍历实体表）+ raytrace
        int filled = 0;
        for (BlockPos pos : surround) {
            if (!aEg.theWorld.isAirBlock(pos)) {
                filled++;
            }
        }
        this.progress = filled / (float) surround.size();
        long now = System.currentTimeMillis();
        if (now - this.lastPlace < this.placeDelay.wo().longValue()) {
            return;
        }
        double reachSq = this.range.wo().doubleValue() * this.range.wo().doubleValue();
        BlockPos best = null;
        BlockPlaceUtil.PlaceData bestData = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : surround) {
            if (!aEg.theWorld.isAirBlock(pos) || aEg.thePlayer.getDistanceSq(pos) > reachSq) {
                continue;
            }
            BlockPlaceUtil.PlaceData data = BlockPlaceUtil.findPlaceData(pos);
            if (data == null) {
                continue;
            }
            double dist = aEg.thePlayer.getDistanceSq(pos);
            if (dist < bestDist) {
                bestDist = dist;
                best = pos;
                bestData = data;
            }
        }
        if (best == null) {
            return;
        }
        Vec3 face = BlockPlaceUtil.faceCenter(bestData.clickPos, bestData.side);
        float[] rot = BlockPlaceUtil.rotationTo(face);
        MovingObjectPosition raytrace = BlockPlaceUtil.raytrace(rot[0], rot[1], aEg.playerController.getBlockReachDistance());
        if (raytrace == null || raytrace.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK
                || !raytrace.getBlockPos().equals(bestData.clickPos) || raytrace.sideHit != bestData.side) {
            return;
        }
        PacketUtil.sendNoEvent(new C03PacketPlayer.C05PacketPlayerLook(rot[0], rot[1], aEg.thePlayer.onGround));
        BlockPlaceUtil.place(bestSlot, bestData.clickPos, bestData.side, face, true);
        this.lastPlace = now;
    };

    private int findBestBlockSlot() {
        int bestSlot = -1;
        int bestScore = Integer.MAX_VALUE;
        int fallback = -1;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = aEg.thePlayer.inventory.mainInventory[slot];
            if (stack == null || stack.stackSize <= 0 || !(stack.getItem() instanceof ItemBlock)) {
                continue;
            }
            Block block = ((ItemBlock) (stack.getItem())).getBlock();
            if (fallback == -1 && !(block instanceof net.minecraft.block.BlockBush)) {
                fallback = slot;
            }
            String name = block.getUnlocalizedName().replace("tile.", "");
            Integer score = BLOCK_SCORE.get(name);
            if (score != null && score < bestScore) {
                bestScore = score;
                bestSlot = slot;
                if (score == 0) {
                    break;
                }
            }
        }
        return bestSlot != -1 ? bestSlot : fallback;
    }

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (!this.showProgress.wo() || aEg.thePlayer == null || aEg.currentScreen != null || aEg.gameSettings.hideGUI) {
            return;
        }
        if (this.progress != this.cachedProgress) {
            this.cachedProgress = this.progress;
            this.cachedText = String.format("Blocking: %.0f%%", this.progress * 100.0F);
            int green = (int) (255 * this.progress);
            int red = (int) (255 * (1.0F - this.progress));
            this.cachedColor = new Color(red, green, 60).getRGB();
        }
        int width = aEg.fontRendererObj.getStringWidth(this.cachedText);
        float x = event.getScaledResolution().getScaledWidth() / 2.0F - width / 2.0F;
        float y = event.getScaledResolution().getScaledHeight() / 5.0F * 2.0F;
        aEg.fontRendererObj.b(this.cachedText, x, y, this.cachedColor);
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorld = event -> {
        this.lastPlace = 0L;
        this.progress = 0.0F;
    };

    @Override
    public void onDisable() {
        this.lastPlace = 0L;
        this.progress = 0.0F;
    }
}