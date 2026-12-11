package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.MouseOverEvent;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

/**
 * AntiObbyTrap，移植自 LeaderClient（按逻辑独立重写）：
 * 头被卡进实心整块（如黑曜石陷阱）时，常规准星 raytrace 会一直命中陷阱块、选不到外部方块。
 * 本模块在 MouseOverEvent 里跳过陷阱块重新 raytrace，把命中结果覆盖为外部方块（或 MISS），
 * 让玩家能选中/挖掘外部方块自救。原版逻辑在 MixinWorld 的 rayTrace redirect，这里用
 * MouseOverEvent.a(hit) 覆盖实现等效（已核实钩子：dC() 非 null 时直接覆盖 objectMouseOver）。
 */
@ModuleInfo(aliases = {"AntiObbyTrap - LeaderClient"}, description = "卡方块时透视选中外部方块自救（移植自 LeaderClient）", category = Category.PLAYER)
public final class AntiObbyTrapLeaderClient extends Module {

    @EventLink
    public final Listener<MouseOverEvent> onMouseOver = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        Vec3 eyes = aEg.thePlayer.getPositionEyes(1.0F);
        BlockPos headPos = new BlockPos(eyes.xCoord, eyes.yCoord, eyes.zCoord);
        if (!this.isInsideBlock(headPos, eyes)) {
            return;
        }
        Vec3 look = aEg.thePlayer.getLook(1.0F);
        double range = aEg.playerController.getBlockReachDistance();
        Vec3 end = eyes.addVector(look.xCoord * range, look.yCoord * range, look.zCoord * range);
        Vec3 start = eyes;
        MovingObjectPosition result = null;
        for (int i = 0; i < 8; i++) {
            MovingObjectPosition mop = aEg.theWorld.rayTraceBlocks(start, end, false, false, false);
            if (mop == null) {
                result = new MovingObjectPosition(MovingObjectPosition.MovingObjectType.MISS, end, null, null);
                break;
            }
            if (mop.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK || !mop.getBlockPos().equals(headPos)) {
                result = mop;
                break;
            }
            // 命中陷阱块：沿视线越过它继续 raytrace
            start = mop.hitVec.addVector(look.xCoord * 0.01, look.yCoord * 0.01, look.zCoord * 0.01);
            if (start.squareDistanceTo(end) < 1.0E-4) {
                result = new MovingObjectPosition(MovingObjectPosition.MovingObjectType.MISS, end, null, null);
                break;
            }
        }
        if (result != null) {
            event.a(result);
        }
    };

    private boolean isInsideBlock(BlockPos pos, Vec3 eyes) {
        IBlockState state = aEg.theWorld.getBlockState(pos);
        Block block = state.getBlock();
        if (!block.getMaterial().isSolid() || !block.isFullBlock()) {
            return false;
        }
        AxisAlignedBB box = block.getCollisionBoundingBox(aEg.theWorld, pos, state);
        return box != null && box.isVecInside(eyes);
    }
}