package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.player.Scaffold;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.input.MoveInputEvent;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.player.MoveUtil;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;

/**
 * HeadHitter，移植自 Augustus：
 * 头顶两格是实心方块时自动反复起跳，让跳跃计时归零，配合 45° 头撞加速。
 */
@ModuleInfo(aliases = {"HeadHitter - Augustus"}, description = "头顶方块自动撞头（移植自 Augustus）", category = Category.MOVEMENT)
public final class HeadHitterAugustus extends Module {

    private final BooleanValue onlyWhileMoving = new BooleanValue("Only While Moving", this, true);
    private final BooleanValue onlyWhileJumping = new BooleanValue("Only While Jumping", this, true);
    private final BooleanValue notWhileSneaking = new BooleanValue("Not While Sneaking", this, true);
    private final BooleanValue inInventory = new BooleanValue("In Inventory", this, false);
    private final BooleanValue notWhileScaffold = new BooleanValue("Not While Scaffold", this, false);

    @EventLink
    public final Listener<MoveInputEvent> onMoveInput = event -> {
        if (!event.isJump() && this.shouldHeadHit()) {
            event.setJump(true);
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (this.shouldHeadHit()) {
            aEg.thePlayer.jumpTicks = 0;
        }
    };

    private boolean shouldHeadHit() {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return false;
        }
        if (!this.inInventory.wo() && aEg.currentScreen != null) {
            return false;
        }
        if (this.notWhileSneaking.wo() && GameSettings.isKeyDown(aEg.gameSettings.keyBindSneak)) {
            return false;
        }
        if (this.onlyWhileJumping.wo() && !GameSettings.isKeyDown(aEg.gameSettings.keyBindJump)) {
            return false;
        }
        if (this.onlyWhileMoving.wo() && !MoveUtil.isMoving()) {
            return false;
        }
        // 施工（Scaffold 开启）时不撞头，避免与放置方块冲突
        if (this.notWhileScaffold.wo()) {
            Scaffold scaffold = this.e(Scaffold.class);
            if (scaffold != null && scaffold.isEnabled()) {
                return false;
            }
        }
        double groundY = aEg.thePlayer.getEntityBoundingBox().minY;
        BlockPos head = new BlockPos(aEg.thePlayer.posX, groundY + 2.0, aEg.thePlayer.posZ);
        return aEg.theWorld.getBlockState(head).getBlock().isFullBlock();
    }
}
