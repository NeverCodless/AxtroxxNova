package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.input.MoveInputEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockSlime;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;

/**
 * AutoJump，移植自 Augustus：
 * 站在地面时，脚下是黏液块/楼梯/下半板这类需要跳的方块时自动起跳。
 * 通过 MoveInputEvent 置 jump，与原版输入处理一致。
 */
@ModuleInfo(aliases = {"AutoJump - Augustus"}, description = "自动跳上特殊方块（移植自 Augustus）", category = Category.MOVEMENT)
public final class AutoJumpAugustus extends Module {

    private final BooleanValue slimeBlocks = new BooleanValue("Slime Blocks", this, false);
    private final BooleanValue stairs = new BooleanValue("Stairs", this, true);
    private final BooleanValue halfSlabs = new BooleanValue("Half Slabs", this, false);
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
        IBlockState state = aEg.theWorld.getBlockState(feet);
        if (state == null || state.getBlock() == Blocks.air) {
            return;
        }
        if (this.shouldJumpOn(state)) {
            event.setJump(true);
        }
    };

    private boolean shouldJumpOn(IBlockState state) {
        if (this.slimeBlocks.wo() && state.getBlock() instanceof BlockSlime) {
            return true;
        }
        if (this.stairs.wo() && state.getBlock() instanceof BlockStairs) {
            return aEg.thePlayer.posY % 1.0 != 0.0 || aEg.thePlayer.isCollidedHorizontally;
        }
        if (this.halfSlabs.wo() && state.getBlock() instanceof BlockSlab
                && state.getBlock().getBlockBoundsMaxY() == 0.5f
                && state.getValue(BlockSlab.HALF) == BlockSlab.EnumBlockHalf.BOTTOM) {
            return true;
        }
        return false;
    }
}
