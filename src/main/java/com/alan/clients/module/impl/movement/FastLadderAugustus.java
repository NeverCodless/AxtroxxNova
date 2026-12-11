package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;

/**
 * FastLadder，移植自 Augustus：
 * 爬梯/爬藤时按 `Timer` 加速游戏速度；`StopOnEnd` 在离开梯子时给一个向上的动量以衔接跳跃；
 * `Vines` 开启时藤蔓也视为可攀爬方块。
 * 与既有 `FastLadder`（NightX 变体，按自定义位移速度爬梯）来源不同，按“按来源保留变体”并存。
 * 注意：timerSpeed 是持久全局状态，离开梯子与关闭模块时都必须复位为 1.0，否则游戏会一直加速/减速。
 */
@ModuleInfo(aliases = {"FastLadder - Augustus"}, description = "加速爬梯（移植自 Augustus）", category = Category.MOVEMENT)
public final class FastLadderAugustus extends Module {

    private final NumberValue timer = new NumberValue("Timer", this, 1.0, 0.1, 2.0, 0.1);
    private final BooleanValue stopOnEnd = new BooleanValue("Stop On End", this, true);
    private final BooleanValue vines = new BooleanValue("Vines", this, true);

    private boolean timerModified;
    private boolean wasOnClimbable;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        boolean onClimbable = this.isOnClimbable();
        if (this.stopOnEnd.wo() && !onClimbable && this.wasOnClimbable) {
            // 离开梯子时给一个向上动量，配合跳跃衔接
            aEg.thePlayer.motionY = 0.2F;
        }
        this.wasOnClimbable = onClimbable;
    };

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.isClimbing()) {
            // 爬梯时按设置加速全局 tick 速度
            aEg.timer.dzD = Math.max(0.1F, this.timer.wo().floatValue());
            this.timerModified = true;
        } else if (this.timerModified) {
            aEg.timer.dzD = 1.0F;
            this.timerModified = false;
        }
    };

    private boolean isClimbing() {
        return this.isOnClimbable() && aEg.thePlayer.isCollidedHorizontally;
    }

    private boolean isOnClimbable() {
        if (aEg.thePlayer.isSpectator()) {
            return false;
        }
        int x = MathHelper.floor_double(aEg.thePlayer.posX);
        int y = MathHelper.floor_double(aEg.thePlayer.getEntityBoundingBox().minY);
        int z = MathHelper.floor_double(aEg.thePlayer.posZ);
        Block block = aEg.theWorld.getBlockState(new BlockPos(x, y, z)).getBlock();
        return block == Blocks.ladder || block == Blocks.vine && this.vines.wo();
    }

    @Override
    public void onDisable() {
        // 复位全局 tick 速度，避免关闭模块后游戏仍处于加速/减速状态
        if (this.timerModified) {
            aEg.timer.dzD = 1.0F;
            this.timerModified = false;
        }
        this.wasOnClimbable = false;
    }
}
