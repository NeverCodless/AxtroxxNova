package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.input.MoveInputEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;

/**
 * AutoJumpAndRun，移植自 Augustus：
 * 移动中在地面上，撞到水平障碍时自动起跳（跑酷/上台阶）；`Jump On Gap` 打开时，
 * 移动方向上正前方脚下一层是空气（矮坑/沟）也会起跳跨过去。
 * 与 AutoJump（黏液块/台阶/半砖专用）互补，这里只管“撞墙跳/跨坑跳”。
 * 原版还包含自动转头找羊毛块与 license 校验，未复刻（无私有资产）。
 */
@ModuleInfo(aliases = {"AutoJumpAndRun - Augustus"}, description = "移动中撞墙/跨坑自动跳（移植自 Augustus）", category = Category.MOVEMENT)
public final class AutoJumpAndRunAugustus extends Module {

    private final BooleanValue onlyWhileMoving = new BooleanValue("Only While Moving", this, true);
    private final BooleanValue jumpOnGap = new BooleanValue("Jump On Gap", this, false);
    private final BooleanValue sprint = new BooleanValue("Sprint", this, true);
    private final BooleanValue inInventory = new BooleanValue("In Inventory", this, false);

    @EventLink
    public final Listener<MoveInputEvent> onMoveInput = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || !aEg.thePlayer.onGround) {
            return;
        }
        if (!this.inInventory.wo() && aEg.currentScreen != null) {
            return;
        }
        boolean moving = event.getForward() != 0.0F || event.getStrafe() != 0.0F;
        if (this.onlyWhileMoving.wo() && !moving) {
            return;
        }
        // “AndRun”：移动时强制疾跑
        if (this.sprint.wo() && moving) {
            aEg.thePlayer.setSprinting(true);
        }
        if (aEg.thePlayer.isCollidedHorizontally) {
            event.setJump(true);
            return;
        }
        if (this.jumpOnGap.wo()) {
            this.jumpOnGap(event);
        }
    };

    private void jumpOnGap(MoveInputEvent event) {
        double motionX = aEg.thePlayer.motionX;
        double motionZ = aEg.thePlayer.motionZ;
        double hypot = Math.sqrt(motionX * motionX + motionZ * motionZ);
        if (hypot < 0.05) {
            return;
        }
        double aheadX = aEg.thePlayer.posX + motionX / hypot * 0.6;
        double aheadZ = aEg.thePlayer.posZ + motionZ / hypot * 0.6;
        int y = (int) Math.floor(aEg.thePlayer.posY - 1.0);
        Block ahead = aEg.theWorld.getBlockState(new BlockPos((int) Math.floor(aheadX), y, (int) Math.floor(aheadZ))).getBlock();
        if (ahead == Blocks.air) {
            event.setJump(true);
        }
    }

    @Override
    public void onDisable() {
        // 关闭时取消强制疾跑，避免玩家身上残留疾跑状态
        if (aEg.thePlayer != null) {
            aEg.thePlayer.setSprinting(false);
        }
    }
}
