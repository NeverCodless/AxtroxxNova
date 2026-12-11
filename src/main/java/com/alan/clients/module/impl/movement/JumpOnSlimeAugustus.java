package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.input.MoveInputEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.block.BlockSlime;
import net.minecraft.util.BlockPos;

/**
 * JumpOnSlime，移植自 Augustus：
 * 站在黏液块上时自动起跳，借助黏液块的反弹机制保持高度。
 * 通过 MoveInputEvent 置 jump，与原版输入处理一致。
 */
@ModuleInfo(aliases = {"JumpOnSlime - Augustus"}, description = "黏液块自动起跳（移植自 Augustus）", category = Category.MOVEMENT)
public final class JumpOnSlimeAugustus extends Module {

    private final BooleanValue inInventory = new BooleanValue("In Inventory", this, false);

    @EventLink
    public final Listener<MoveInputEvent> onMoveInput = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || !aEg.thePlayer.onGround) {
            return;
        }
        if (!this.inInventory.wo() && aEg.currentScreen != null) {
            return;
        }
        BlockPos feet = new BlockPos(aEg.thePlayer.posX, aEg.thePlayer.posY - 0.5, aEg.thePlayer.posZ);
        if (aEg.theWorld.getBlockState(feet).getBlock() instanceof BlockSlime) {
            event.setJump(true);
        }
    };
}
