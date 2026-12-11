package com.alan.clients.module.impl.combat;

import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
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
import org.lwjgl.input.Mouse;

/**
 * AutoBlockin，移植自 RavenB4：
 * 在自己脚下/身体/头顶周围找可替换且邻接支撑的方块，切方块槽、瞄准支撑面并放置，把自己包进方块。
 * 源的 A* 寻路、百分比 HUD、完整朝向缓存未复刻，这里是六方向简化版。
 */
@ModuleInfo(aliases = {"AutoBlockin - RavenB4"}, description = "自动把自己包进方块（移植自 RavenB4）", category = Category.COMBAT)
public final class AutoBlockinRavenB4 extends Module {

    private final NumberValue delay = new NumberValue("Delay", this, 2.0, 0.0, 10.0, 1.0);
    private final BooleanValue disableInCreative = new BooleanValue("Disable in creative", this, true);
    private final BooleanValue disableObsidian = new BooleanValue("Disable obsidian", this, true);
    private final BooleanValue onlyWhileMiddleClicking = new BooleanValue("Only while middle clicking", this, true);
    private final BooleanValue silentAim = new BooleanValue("Silent aim", this, true);

    private int cooldown;
    private int previousSlot = -1;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                || this.disableInCreative.wo() && aEg.thePlayer.capabilities.isCreativeMode
                || this.onlyWhileMiddleClicking.wo() && !Mouse.isButtonDown(2)) {
            this.restoreSlot();
            return;
        }
        if (this.cooldown > 0 && --this.cooldown > 0) {
            return;
        }
        int blockSlot = this.findBlockSlot();
        if (blockSlot == -1) {
            return;
        }
        Placement placement = this.findPlacement();
        if (placement == null) {
            return;
        }
        Vector2f rotations = this.rotationsTo(placement.support, placement.face);
        if (this.silentAim.wo()) {
            RotationComponent.setRotations(rotations, 360.0F, MovementFix.NORMAL);
        } else {
            aEg.thePlayer.pl = rotations.getX();
            aEg.thePlayer.rotationPitch = rotations.getY();
        }
        MovingObjectPosition hit = RayCastUtil.c(rotations, aEg.playerController.getBlockReachDistance());
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK
                || !hit.getBlockPos().equals(placement.support)) {
            return;
        }
        this.previousSlot = aEg.thePlayer.inventory.currentItem;
        aEg.thePlayer.inventory.currentItem = blockSlot;
        aEg.playerController.syncCurrentPlayItem();
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (held != null && aEg.playerController.onPlayerRightClick(aEg.thePlayer, aEg.theWorld,
                held, placement.support, hit.sideHit, hit.hitVec)) {
            aEg.thePlayer.swingItem();
            this.cooldown = this.delay.wo().intValue();
            this.restoreSlot();
        } else {
            this.restoreSlot();
        }
    };

    private int findBlockSlot() {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = aEg.thePlayer.inventory.mainInventory[i];
            if (stack != null && stack.getItem() instanceof ItemBlock
                    && (!this.disableObsidian.wo() || stack.getItem() != net.minecraft.item.Item.getItemFromBlock(Blocks.obsidian))) {
                return i;
            }
        }
        return -1;
    }

    private Placement findPlacement() {
        BlockPos own = new BlockPos(aEg.thePlayer.posX, aEg.thePlayer.posY, aEg.thePlayer.posZ);
        Placement placement = this.tryCandidate(own.up(2));
        if (placement != null) {
            return placement;
        }
        for (EnumFacing facing : EnumFacing.values()) {
            placement = this.tryCandidate(own.offset(facing));
            if (placement != null) {
                return placement;
            }
            placement = this.tryCandidate(own.offset(facing).up());
            if (placement != null) {
                return placement;
            }
            placement = this.tryCandidate(own.down().offset(facing));
            if (placement != null) {
                return placement;
            }
        }
        return null;
    }

    private Placement tryCandidate(BlockPos target) {
        if (!this.replaceable(target)) {
            return null;
        }
        for (EnumFacing face : EnumFacing.values()) {
            BlockPos support = target.offset(face);
            if (!this.replaceable(support)) {
                return new Placement(target, support, face.getOpposite());
            }
        }
        return null;
    }

    private boolean replaceable(BlockPos pos) {
        Block block = aEg.theWorld.getBlockState(pos).getBlock();
        return block != null && block.isReplaceable(aEg.theWorld, pos);
    }

    private Vector2f rotationsTo(BlockPos support, EnumFacing face) {
        Vector3d eyes = new Vector3d(aEg.thePlayer.posX,
                aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight(), aEg.thePlayer.posZ);
        Vector3d point = new Vector3d(support.getX() + 0.5 + face.getDirectionVec().getX() * 0.5,
                support.getY() + 0.5 + face.getDirectionVec().getY() * 0.5,
                support.getZ() + 0.5 + face.getDirectionVec().getZ() * 0.5);
        return RotationUtil.c(eyes, point);
    }

    private void restoreSlot() {
        if (this.previousSlot != -1 && aEg.thePlayer != null
                && aEg.thePlayer.inventory.currentItem != this.previousSlot) {
            aEg.thePlayer.inventory.currentItem = this.previousSlot;
            aEg.playerController.syncCurrentPlayItem();
        }
        this.previousSlot = -1;
    }

    private static final class Placement {
        private final BlockPos target;
        private final BlockPos support;
        private final EnumFacing face;

        private Placement(BlockPos target, BlockPos support, EnumFacing face) {
            this.target = target;
            this.support = support;
            this.face = face;
        }

        public BlockPos target() {
            return this.target;
        }

        public BlockPos support() {
            return this.support;
        }

        public EnumFacing face() {
            return this.face;
        }

    

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof Placement)) return false;
            Placement that = (Placement) other;
            return java.util.Objects.equals(this.target, that.target) && java.util.Objects.equals(this.support, that.support) && java.util.Objects.equals(this.face, that.face);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(target, support, face);
        }

        @Override
        public String toString() {
            return "Placement[" + "target=" + this.target + ", " + "support=" + this.support + ", " + "face=" + this.face + "]";
        }
    }

    @Override
    public void onDisable() {
        this.restoreSlot();
    }
}