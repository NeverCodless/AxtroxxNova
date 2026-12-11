package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.block.Block;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.client.C03PacketPlayer.C04PacketPlayerPosition;
import net.minecraft.util.BlockPos;

/**
 * BugUp，移植自 Augustus（虚空上移核心）：
 * 摔落超过阈值且下方为虚空（一定深度内无实心方块）时，把玩家拉回最后一次落地的位置。
 * Teleport 发位置包让服务端拉回；SetPosition 本地设回；OnGround 仅补发 onGround 标记。
 * 原版 Collision/AirStuck/NCP/AutoPlatform 依赖 getCollidingBoundingBoxesCapped / SilentSlotManager /
 * 预测物理等私有子系统，未复刻（已记录），这里实现最常用的虚空自救三模式。
 */
@ModuleInfo(aliases = {"BugUp - Augustus"}, description = "虚空上移自救（移植自 Augustus 核心）", category = Category.MOVEMENT)
public final class BugUpAugustus extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Teleport"))
            .add(new SubMode("SetPosition"))
            .add(new SubMode("OnGround"))
            .setDefault("Teleport");
    private final NumberValue maxFallDistance = new NumberValue("Max Fall Distance", this, 6.0, 3.0, 30.0, 0.5);
    private final BooleanValue onlyVoid = new BooleanValue("Only Void", this, true);

    private final double[] lastGround = new double[3];
    private boolean hasGround;
    private long nextTeleport;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        if (aEg.thePlayer.capabilities.isFlying || aEg.thePlayer.capabilities.isCreativeMode) {
            return;
        }
        if (aEg.thePlayer.onGround) {
            this.lastGround[0] = aEg.thePlayer.posX;
            this.lastGround[1] = aEg.thePlayer.posY;
            this.lastGround[2] = aEg.thePlayer.posZ;
            this.hasGround = true;
            return;
        }
        if (!this.hasGround || aEg.thePlayer.fallDistance < this.maxFallDistance.wo().floatValue()) {
            return;
        }
        if (this.onlyVoid.wo() && this.blockBelow(8)) {
            return;
        }
        String current = this.mode.wo().getName();
        if (current.equals("SetPosition")) {
            aEg.thePlayer.setPosition(this.lastGround[0], this.lastGround[1], this.lastGround[2]);
        } else if (current.equals("OnGround")) {
            PacketUtil.send(new C03PacketPlayer(true));
        } else {
            long now = System.currentTimeMillis();
            if (now >= this.nextTeleport) {
                this.nextTeleport = now + 200L;
                PacketUtil.send(new C04PacketPlayerPosition(
                        this.lastGround[0], this.lastGround[1], this.lastGround[2], true));
            }
        }
    };

    private boolean blockBelow(int depth) {
        int x = (int) Math.floor(aEg.thePlayer.posX);
        int y = (int) Math.floor(aEg.thePlayer.posY);
        int z = (int) Math.floor(aEg.thePlayer.posZ);
        for (int i = 1; i <= depth; i++) {
            int yy = y - i;
            if (yy < 0) {
                break;
            }
            Block block = aEg.theWorld.getBlockState(new BlockPos(x, yy, z)).getBlock();
            if (block.getMaterial().isSolid()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void onDisable() {
        this.hasGround = false;
        this.nextTeleport = 0L;
    }
}
