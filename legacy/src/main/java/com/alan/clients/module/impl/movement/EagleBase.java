package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.BlockPos;

/**
 * Eagle 公用底座（Myau / Vape 桥接辅助）。
 * 站在方块边缘、按住前进且手持方块时自动潜行，离开边缘立即松开。
 * 不强制改写玩家自己的潜行状态：只接管自己按下的那一次。
 */
public abstract class EagleBase extends Module {

    protected NumberValue checkDistance;
    protected BooleanValue onlyBlocks;
    private boolean pressedByModule;

    protected EagleBase(double distanceDefault, boolean onlyBlocksDefault) {
        this.checkDistance = new NumberValue("Check Distance", this, distanceDefault, 0.1, 0.8, 0.05);
        this.onlyBlocks = new BooleanValue("Only Blocks", this, onlyBlocksDefault);
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        if (this.onlyBlocks.wo()) {
            if (aEg.thePlayer.getHeldItem() == null
                    || !(aEg.thePlayer.getHeldItem().getItem() instanceof ItemBlock)) {
                this.release();
                return;
            }
        }
        if (!aEg.thePlayer.onGround || !aEg.gameSettings.keyBindForward.isKeyDown()) {
            this.release();
            return;
        }

        double distance = this.checkDistance.wo().doubleValue();
        double yaw = Math.toRadians(aEg.thePlayer.pp);
        double x = aEg.thePlayer.posX - Math.sin(yaw) * distance;
        double z = aEg.thePlayer.posZ + Math.cos(yaw) * distance;
        BlockPos below = new BlockPos(x, aEg.thePlayer.posY - 0.5, z);
        boolean solid = aEg.theWorld.getBlockState(below).getBlock().getMaterial().isSolid();

        if (!solid) {
            // 只在边缘按下；如果玩家自己已经在潜行，保持不动
            if (!aEg.thePlayer.isSneaking()) {
                aEg.gameSettings.keyBindSneak.setPressed(true);
                this.pressedByModule = true;
            }
        } else {
            this.release();
        }
    };

    private void release() {
        if (this.pressedByModule) {
            if (aEg.gameSettings != null && !GameSettings.isKeyDown(aEg.gameSettings.keyBindSneak)) {
                aEg.gameSettings.keyBindSneak.setPressed(false);
            }
            this.pressedByModule = false;
        }
    }

    @Override
    public void onDisable() {
        this.release();
    }
}
