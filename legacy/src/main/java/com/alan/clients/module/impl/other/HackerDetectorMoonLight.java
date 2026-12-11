package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;

import java.util.HashMap;
import java.util.Map;

/**
 * HackerDetector，移植自 MoonLight 的 AngleCheck / NoFallCheck / MotionCheck：
 * 用纯客户端数据盯附近玩家的异常行为，命中后聊天栏提示。
 * 只做展示，不会自动举报，也不会影响其他模块。
 */
@ModuleInfo(aliases = {"HackerDetector - MoonLight"}, description = "客户端侧作弊检测（移植自 MoonLight）", category = Category.PLAYER)
public final class HackerDetectorMoonLight extends Module {

    private final BooleanValue angleCheck = new BooleanValue("Angle Check", this, true);
    private final BooleanValue noFallCheck = new BooleanValue("NoFall Check", this, true);
    private final BooleanValue motionCheck = new BooleanValue("Motion Check", this, false);
    private final NumberValue range = new NumberValue("Range", this, 64.0, 8.0, 128.0, 8.0);

    private final Map<EntityPlayer, Data> dataMap = new HashMap<>();
    private int ticks;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        // 角度检测必须逐 tick 比（50° 阈值描述的是单 tick 瞬转），
        // 若按 5 tick 采样，正常快速转身也会超过 50°，这是之前挥手误报的根因。
        boolean sample = ++this.ticks % 5 == 0;
        double max = this.range.wo().doubleValue();
        for (EntityPlayer player : aEg.theWorld.playerEntities) {
            if (player == aEg.thePlayer || player.isDead
                    || player.getDistanceToEntity(aEg.thePlayer) > max) {
                continue;
            }
            Data data = this.dataMap.computeIfAbsent(player, key -> new Data(player));
            if (this.angleCheck.wo()) {
                this.checkAngle(player, data);
            }
            // NoFall / Motion 的采样窗本来就以 5 tick 计，保持降频
            if (sample) {
                if (this.noFallCheck.wo()) {
                    this.checkNoFall(player, data);
                }
                if (this.motionCheck.wo()) {
                    this.checkMotion(player, data);
                }
            }
        }
        // 换世界后实体引用会失效，定期清掉
        if (sample) {
            this.dataMap.keySet().removeIf(player -> player.worldObj != aEg.theWorld || player.isDead);
        }
    };

    private void checkAngle(EntityPlayer player, Data data) {
        float yawDiff = Math.abs(player.pl - data.lastYaw);
        if (yawDiff > 180.0F) {
            yawDiff = 360.0F - yawDiff;
        }
        // 原版判定：单 tick 转身超过 50 度且正在挥手
        if (yawDiff > 50.0F && player.swingProgress != 0.0F) {
            this.flag(player, "Angle", data);
        }
        if (player.rotationPitch > 90.0F || player.rotationPitch < -90.0F) {
            this.flag(player, "Pitch", data);
        }
        data.lastYaw = player.pl;
    }

    private void checkNoFall(EntityPlayer player, Data data) {
        // 与旧版「只在 fallDistance 恰好归零时判定」不同：落地后再起跳会让采样点落在 0~1 之间，
        // 旧写法会漏报。改为「上一样本下落 >3 且本样本回落 <1」，覆盖面更全。
        float fall = player.fallDistance;
        if (data.lastFall > 3.0F && fall <= 1.0F && player.hurtTime == 0
                && !player.isInWater() && !player.isInLava()
                && !player.isOnLadder() && !player.isInWeb
                && !this.softLanding(player)) {
            this.flag(player, "NoFall", data);
        }
        data.lastFall = fall;
    }

    /** 落在软方块上本来就不掉血，不能算 NoFall。 */
    private boolean softLanding(EntityPlayer player) {
        BlockPos below = new BlockPos(player.posX, player.posY - 0.2, player.posZ);
        if (!aEg.theWorld.isBlockLoaded(below)) {
            return false;
        }
        Block block = aEg.theWorld.getBlockState(below).getBlock();
        return block == Blocks.slime_block || block == Blocks.hay_block || block == Blocks.web;
    }

    private void checkMotion(EntityPlayer player, Data data) {
        // 5 tick 内的平均水平位移，冲刺约 0.28 格/tick，超过 0.5 基本不正常
        double dx = player.posX - data.lastX;
        double dz = player.posZ - data.lastZ;
        double speed = Math.sqrt(dx * dx + dz * dz) / 5.0;
        if (speed > 0.5 && !player.capabilities.isFlying && !player.isInWater()) {
            this.flag(player, "Motion", data);
        }
        data.lastX = player.posX;
        data.lastZ = player.posZ;
    }

    private void flag(EntityPlayer player, String check, Data data) {
        long now = System.currentTimeMillis();
        Long last = data.lastAlert.get(check);
        // 同类检测 10 秒冷却，避免一个加速玩家刷满聊天栏
        if (last != null && now - last < 10_000L) {
            return;
        }
        data.lastAlert.put(check, now);
        ChatUtil.b("%s failed %s", player.getName(), check);
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.dataMap.clear();
        this.ticks = 0;
    };

    @Override
    public void onEnable() {
        this.ticks = 0;
        this.dataMap.clear();
    }

    @Override
    public void onDisable() {
        this.dataMap.clear();
    }

    private static final class Data {
        private float lastYaw;
        private double lastX;
        private double lastZ;
        private float lastFall;
        private final Map<String, Long> lastAlert = new HashMap<>();

        private Data(EntityPlayer player) {
            this.lastYaw = player.pl;
            this.lastX = player.posX;
            this.lastZ = player.posZ;
        }
    }
}
