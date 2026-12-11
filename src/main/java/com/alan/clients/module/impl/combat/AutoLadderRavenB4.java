package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.RayCastUtil;
import com.alan.clients.util.rotation.RotationUtil;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.util.vector.Vector3d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;

/**
 * AutoLadder，移植自 RavenB4：
 * 下落时在脚下/头部旁边的实体墙上放梯子；只处理已有墙面的梯子放置，
 * 源的“先放垫脚方块再放梯子”与多段路径未复刻。
 */
@ModuleInfo(aliases = {"AutoLadder - RavenB4"}, description = "下落自动放梯子（RavenB4 简化变体）", category = Category.COMBAT)
public final class AutoLadderRavenB4 extends Module {

    private final NumberValue minimumFallDistance = new NumberValue("Minimum Fall Distance", this, 3.0, 1.0, 6.0, 0.5);
    private final BooleanValue onlyWhileHoldingLadder = new BooleanValue("Only while holding ladder", this, false);

    private int previousSlot = -1;
    private long placedAt;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                || aEg.thePlayer.capabilities.isFlying || aEg.thePlayer.capabilities.isCreativeMode
                || aEg.thePlayer.onGround || aEg.thePlayer.isOnLadder()
                || aEg.thePlayer.fallDistance < this.minimumFallDistance.wo().floatValue()
                || System.currentTimeMillis() - this.placedAt < 1000L) {
            this.restore();
            return;
        }
        int ladderSlot = this.findLadderSlot();
        if (ladderSlot == -1 || this.onlyWhileHoldingLadder.wo() && aEg.thePlayer.inventory.currentItem != ladderSlot) {
            this.restore();
            return;
        }
        BlockPos own = new BlockPos(aEg.thePlayer.posX, aEg.thePlayer.posY, aEg.thePlayer.posZ);
        for (EnumFacing facing : new EnumFacing[]{EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.WEST, EnumFacing.EAST}) {
            BlockPos support = own.offset(facing);
            Block block = aEg.theWorld.getBlockState(support).getBlock();
            if (block == null || !block.getMaterial().isSolid()) {
                continue;
            }
            BlockPos target = own;
            if (!aEg.theWorld.getBlockState(target).getBlock().isReplaceable(aEg.theWorld, target)) {
                target = own.up();
                if (!aEg.theWorld.getBlockState(target).getBlock().isReplaceable(aEg.theWorld, target)) {
                    continue;
                }
            }
            Vector3d eyes = new Vector3d(aEg.thePlayer.posX,
                    aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight(), aEg.thePlayer.posZ);
            EnumFacing face = facing.getOpposite();
            Vector3d point = new Vector3d(support.getX() + 0.5 + face.getDirectionVec().getX() * 0.5,
                    support.getY() + 0.5 + face.getDirectionVec().getY() * 0.5,
                    support.getZ() + 0.5 + face.getDirectionVec().getZ() * 0.5);
            Vector2f rotations = RotationUtil.c(eyes, point);
            MovingObjectPosition hit = RayCastUtil.c(rotations, aEg.playerController.getBlockReachDistance());
            if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK
                    || !hit.getBlockPos().equals(support)) {
                continue;
            }
            this.previousSlot = aEg.thePlayer.inventory.currentItem;
            aEg.thePlayer.inventory.currentItem = ladderSlot;
            aEg.playerController.syncCurrentPlayItem();
            ItemStack held = aEg.thePlayer.getHeldItem();
            if (held != null && aEg.playerController.onPlayerRightClick(aEg.thePlayer, aEg.theWorld,
                    held, target, hit.sideHit, hit.hitVec)) {
                aEg.thePlayer.swingItem();
                this.placedAt = System.currentTimeMillis();
            }
            this.restore();
            return;
        }
    };

    private int findLadderSlot() {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = aEg.thePlayer.inventory.mainInventory[i];
            if (stack != null && stack.getItem() instanceof ItemBlock && ((ItemBlock) (stack.getItem())).getBlock() == Blocks.ladder) {
                return i;
            }
        }
        return -1;
    }

    private void restore() {
        if (this.previousSlot != -1 && aEg.thePlayer != null
                && aEg.thePlayer.inventory.currentItem != this.previousSlot) {
            aEg.thePlayer.inventory.currentItem = this.previousSlot;
            aEg.playerController.syncCurrentPlayItem();
        }
        this.previousSlot = -1;
    }

    @Override
    public void onDisable() {
        this.restore();
    }
}