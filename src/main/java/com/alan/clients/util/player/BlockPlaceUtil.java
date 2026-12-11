package com.alan.clients.util.player;

import com.alan.clients.component.impl.player.SlotComponent;
import com.alan.clients.util.interfaces.InstanceAccess;
import com.alan.clients.util.packet.PacketUtil;
import net.minecraft.block.BlockBush;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.play.client.C0BPacketEntityAction;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.util.Vec3i;

/**
 * 放置类模块（AutoTrap/BedDefender 等）共享基建：
 * 找方块槽、算朝向、按朝向 raytrace、找可点击的实心邻居、静默切槽放置。
 * 全部主线程调用；raytrace 用计算出的朝向而非客户端真实视角，避免污染玩家视角。
 */
public final class BlockPlaceUtil implements InstanceAccess {

    private BlockPlaceUtil() {
    }

    /** 快捷栏里第一个可用方块（非花/树苗类），返回槽位或 -1。 */
    public static int findBlockSlot() {
        if (aEg.thePlayer == null) {
            return -1;
        }
        for (int i = 0; i < 9; i++) {
            ItemStack stack = aEg.thePlayer.inventory.mainInventory[i];
            if (stack != null && stack.stackSize > 0 && stack.getItem() instanceof ItemBlock
                    && !(((ItemBlock) (stack.getItem())).getBlock() instanceof BlockBush)) {
                return i;
            }
        }
        return -1;
    }

    public static float[] rotationTo(Vec3 target) {
        Vec3 eyes = aEg.thePlayer.getPositionEyes(1.0F);
        double dx = target.xCoord - eyes.xCoord;
        double dy = target.yCoord - eyes.yCoord;
        double dz = target.zCoord - eyes.zCoord;
        double sqrt = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, sqrt));
        return new float[]{yaw, pitch};
    }

    public static MovingObjectPosition raytrace(float yaw, float pitch, double reach) {
        Vec3 eyes = aEg.thePlayer.getPositionEyes(1.0F);
        Vec3 look = aEg.thePlayer.getVectorForRotation(pitch, yaw);
        Vec3 end = eyes.addVector(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach);
        return aEg.theWorld.rayTraceBlocks(eyes, end, false, true, false);
    }

    public static Vec3 center(BlockPos pos) {
        return new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
    }

    /** 点击面（side 朝向）的绝对中心坐标，作为 onPlayerRightClick 的 hitVec。 */
    public static Vec3 faceCenter(BlockPos pos, EnumFacing side) {
        Vec3i dir = side.getDirectionVec();
        return new Vec3(pos.getX() + 0.5 + dir.getX() * 0.5,
                pos.getY() + 0.5 + dir.getY() * 0.5,
                pos.getZ() + 0.5 + dir.getZ() * 0.5);
    }

    /**
     * 为空气目标格找可点击的实心邻居：要求目标格没有被实体占据，
     * 且至少一个邻居有碰撞箱。返回最近邻居 + 点击面，找不到返回 null。
     */
    public static PlaceData findPlaceData(BlockPos pos) {
        AxisAlignedBB targetBox = new AxisAlignedBB(pos, pos.add(1, 1, 1));
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            // 掉落物/经验球/箭不阻止服务端放置，只对生物判遮挡
            if (entity instanceof EntityLivingBase && entity != aEg.thePlayer
                    && entity.getEntityBoundingBox().intersectsWith(targetBox)) {
                return null;
            }
        }
        PlaceData best = null;
        double bestDist = Double.MAX_VALUE;
        for (EnumFacing side : EnumFacing.values()) {
            BlockPos neighbor = pos.offset(side);
            if (aEg.theWorld.isAirBlock(neighbor)) {
                continue;
            }
            IBlockState state = aEg.theWorld.getBlockState(neighbor);
            if (state.getBlock().getCollisionBoundingBox(aEg.theWorld, neighbor, state) == null) {
                continue;
            }
            double dist = aEg.thePlayer.getDistanceSq(neighbor);
            if (dist < bestDist) {
                bestDist = dist;
                best = new PlaceData(neighbor, side.getOpposite());
            }
        }
        return best;
    }

    /** 静默切到 slot 放置，点击 clickPos 的 side 面，完成后还原槽位。 */
    public static boolean place(int slot, BlockPos clickPos, EnumFacing side, Vec3 hit, boolean swing) {
        int original = aEg.thePlayer.inventory.currentItem;
        boolean wasSneaking = aEg.thePlayer.isSneaking();
        try {
            SlotComponent.setSlot(slot);
            // 强制潜行状态：否则右键箱子/工作台/床等会先触发激活而非放置
            if (!wasSneaking) {
                PacketUtil.sendNoEvent(new C0BPacketEntityAction(aEg.thePlayer, C0BPacketEntityAction.Action.START_SNEAKING));
            }
            ItemStack stack = SlotComponent.getItemStack();
            if (stack == null) {
                return false;
            }
            boolean ok = aEg.playerController.onPlayerRightClick(aEg.thePlayer, aEg.theWorld, stack, clickPos, side, hit);
            if (ok && swing) {
                aEg.thePlayer.swingItem();
            }
            return ok;
        } finally {
            if (!wasSneaking) {
                PacketUtil.sendNoEvent(new C0BPacketEntityAction(aEg.thePlayer, C0BPacketEntityAction.Action.STOP_SNEAKING));
            }
            SlotComponent.setSlot(original);
        }
    }

    public static final class PlaceData {
        public final BlockPos clickPos;
        public final EnumFacing side;

        public PlaceData(BlockPos clickPos, EnumFacing side) {
            this.clickPos = clickPos;
            this.side = side;
        }
    }
}