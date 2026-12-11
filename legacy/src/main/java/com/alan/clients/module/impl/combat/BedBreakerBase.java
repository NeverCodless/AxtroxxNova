package com.alan.clients.module.impl.combat;

import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.SlotComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.player.SlotUtil;
import com.alan.clients.util.rotation.RotationUtil;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.util.vector.Vector3d;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.block.BlockBed;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;

/**
 * BedBreaker 公用底座（Vape / Myau 的自动拆床）。
 * 每 10 tick 扫描最近的床，自动切工具、转向并用 PlayerController 持续挖掘。
 * 只处理已加载的方块，不做透墙预测。
 */
public abstract class BedBreakerBase extends Module {

    protected NumberValue range;
    protected NumberValue rotationSpeed;
    private BlockPos target;
    private BlockPos lastTarget;
    private int scanTick;

    protected BedBreakerBase(double rangeDefault, double speedDefault) {
        this.range = new NumberValue("Range", this, rangeDefault, 2.0, 8.0, 0.5);
        this.rotationSpeed = new NumberValue("Rotation Speed", this, speedDefault, 5.0, 180.0, 5.0);
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        if (this.scanTick++ % 10 == 0) {
            BlockPos found = this.findBed();
            if (found != null && !found.equals(this.lastTarget)) {
                // 换目标必须清掉上一张床的挖掘进度，否则进度会带过去
                aEg.playerController.resetBlockRemoving();
                this.lastTarget = found;
            }
            this.target = found;
        }
        if (this.target == null) {
            return;
        }
        if (!(aEg.theWorld.getBlockState(this.target).getBlock() instanceof BlockBed)) {
            this.target = null;
            return;
        }

        Vector2f rotations = RotationUtil.c(
                new Vector3d(aEg.thePlayer.posX, aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight(), aEg.thePlayer.posZ),
                new Vector3d(this.target.getX() + 0.5, this.target.getY() + 0.5, this.target.getZ() + 0.5));
        RotationComponent.setRotations(rotations, this.rotationSpeed.wo().doubleValue(), MovementFix.NORMAL);

        // 超出原版 4.5 格交互距离就只转向，不发无效挖掘包
        if (aEg.thePlayer.getDistanceSq(this.target) > 20.25) {
            return;
        }

        int tool = SlotUtil.findTool(this.target);
        if (tool >= 0 && tool != aEg.thePlayer.inventory.currentItem) {
            SlotComponent.setSlot(tool);
        }

        if (!aEg.playerController.isHittingBlock) {
            aEg.playerController.clickBlock(this.target, EnumFacing.UP);
        } else {
            aEg.playerController.onPlayerDamageBlock(this.target, EnumFacing.UP);
        }
        aEg.thePlayer.swingItem();
    };

    private BlockPos findBed() {
        int radius = this.range.wo().intValue();
        int px = (int) aEg.thePlayer.posX;
        int py = (int) aEg.thePlayer.posY;
        int pz = (int) aEg.thePlayer.posZ;
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int x = -radius; x <= radius; x++) {
            for (int y = -4; y <= 4; y++) {
                for (int z = -radius; z <= radius; z++) {
                    BlockPos pos = new BlockPos(px + x, py + y, pz + z);
                    if (!(aEg.theWorld.getBlockState(pos).getBlock() instanceof BlockBed)) {
                        continue;
                    }
                    double distance = aEg.thePlayer.getDistanceSq(pos);
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = pos;
                    }
                }
            }
        }
        return best;
    }

    @Override
    public void onDisable() {
        this.target = null;
    }
}
