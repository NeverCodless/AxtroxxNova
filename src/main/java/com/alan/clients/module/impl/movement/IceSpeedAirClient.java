package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.player.MoveUtil;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;

/**
 * IceSpeed，移植自 AirClient / LiquidBounce legacy（GPL-3.0，按逻辑独立重写）：
 * 改写冰/浮冰的 slipperiness 并在冰面疾跑时叠加速率，实现冰面加速。
 * NCP 用低摩擦 0.39；AAC/Spartan 用 0.6 摩擦 + motion 倍率。关闭时还原原版 0.98。
 */
@ModuleInfo(aliases = {"IceSpeed - AirClient"}, description = "冰面加速（移植自 AirClient）", category = Category.MOVEMENT)
public final class IceSpeedAirClient extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("NCP")).add(new SubMode("AAC")).add(new SubMode("Spartan"))
            .setDefault("NCP");

    @Override
    public void onEnable() {
        if ("NCP".equals(this.mode.wo().getName())) {
            Blocks.ice.slipperiness = 0.39F;
            Blocks.packed_ice.slipperiness = 0.39F;
        }
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        String current = this.mode.wo().getName();
        if ("NCP".equals(current)) {
            Blocks.ice.slipperiness = 0.39F;
            Blocks.packed_ice.slipperiness = 0.39F;
        } else {
            Blocks.ice.slipperiness = 0.98F;
            Blocks.packed_ice.slipperiness = 0.98F;
        }
        if (!aEg.thePlayer.onGround || aEg.thePlayer.isOnLadder() || aEg.thePlayer.isSneaking()
                || !aEg.thePlayer.isSprinting() || !MoveUtil.isMoving()) {
            return;
        }
        BlockPos below = new BlockPos(aEg.thePlayer.posX, aEg.thePlayer.posY, aEg.thePlayer.posZ).down();
        Block block = aEg.theWorld.getBlockState(below).getBlock();
        if (block != Blocks.ice && block != Blocks.packed_ice) {
            return;
        }
        switch (current) {
            case "AAC": {
                aEg.thePlayer.motionX *= 1.342;
                aEg.thePlayer.motionZ *= 1.342;
                Blocks.ice.slipperiness = 0.6F;
                Blocks.packed_ice.slipperiness = 0.6F;
            
                break;
            }
            case "Spartan": {
                Block up = aEg.theWorld.getBlockState(
                        new BlockPos(aEg.thePlayer.posX, aEg.thePlayer.posY, aEg.thePlayer.posZ).up(2)).getBlock();
                double factor = up != Blocks.air ? 1.342 : 1.18;
                aEg.thePlayer.motionX *= factor;
                aEg.thePlayer.motionZ *= factor;
                Blocks.ice.slipperiness = 0.6F;
                Blocks.packed_ice.slipperiness = 0.6F;
            
                break;
            }
            default: {
            
                break;
            }
        }
    };

    @Override
    public void onDisable() {
        Blocks.ice.slipperiness = 0.98F;
        Blocks.packed_ice.slipperiness = 0.98F;
    }
}