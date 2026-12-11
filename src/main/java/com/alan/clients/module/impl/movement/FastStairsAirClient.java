package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.player.MoveUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.block.BlockStairs;
import net.minecraft.util.BlockPos;

/**
 * FastStairs，移植自 AirClient / LiquidBounce legacy（GPL-3.0，按逻辑独立重写）：
 * 上/下楼梯时叠加速率（Step/NCP/AAC 多模式），AAC 系可选 LongJump 跳离楼梯。
 * 原版用 prevChasingPosY 判断下行，这里用 lastTickPosY 等价替代；
 * 原版「Speed 启用时让位」的联动省略（本项目 Speed 为多变体，避免误判）。
 */
@ModuleInfo(aliases = {"FastStairs - AirClient"}, description = "楼梯加速（移植自 AirClient）", category = Category.MOVEMENT)
public final class FastStairsAirClient extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Step")).add(new SubMode("NCP")).add(new SubMode("AAC3.1.0"))
            .add(new SubMode("AAC3.3.6")).add(new SubMode("AAC3.3.13"))
            .setDefault("NCP");
    private final BooleanValue longJump = new BooleanValue("Long Jump", this, false);

    private boolean canJump;
    private boolean walkingDown;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || !MoveUtil.isMoving()) {
            return;
        }
        // 每 tick 按位置重算下行状态，避免锁存态在平地不解除导致持续下砸
        this.walkingDown = aEg.thePlayer.posY < aEg.thePlayer.lastTickPosY;
        String current = this.mode.wo().getName();
        if (!aEg.thePlayer.onGround) {
            return;
        }
        BlockPos pos = new BlockPos(aEg.thePlayer.posX, aEg.thePlayer.posY, aEg.thePlayer.posZ);
        if (aEg.theWorld.getBlockState(pos).getBlock() instanceof BlockStairs && !this.walkingDown) {
            aEg.thePlayer.setPosition(aEg.thePlayer.posX, aEg.thePlayer.posY + 0.5, aEg.thePlayer.posZ);
                        double axtroxx$switch0;
            switch ((current)) {
                case "NCP":
                    axtroxx$switch0 = 1.4;
                    break;
                case "AAC3.1.0":
                    axtroxx$switch0 = 1.5;
                    break;
                case "AAC3.3.13":
                    axtroxx$switch0 = 1.2;
                    break;
                default:
                    axtroxx$switch0 = 1.0;
                    break;
            }
double motion = axtroxx$switch0;
            aEg.thePlayer.motionX *= motion;
            aEg.thePlayer.motionZ *= motion;
        }
        if (aEg.theWorld.getBlockState(pos.down()).getBlock() instanceof BlockStairs) {
            if (this.walkingDown) {
                if ("NCP".equals(current)) {
                    aEg.thePlayer.motionY = -1.0;
                } else if ("AAC3.3.13".equals(current)) {
                    aEg.thePlayer.motionY -= 0.014;
                }
                return;
            }
                        double axtroxx$switch1;
            switch ((current)) {
                case "AAC3.3.6":
                    axtroxx$switch1 = 1.48;
                    break;
                case "AAC3.3.13":
                    axtroxx$switch1 = 1.52;
                    break;
                default:
                    axtroxx$switch1 = 1.3;
                    break;
            }
double motion = axtroxx$switch1;
            aEg.thePlayer.motionX *= motion;
            aEg.thePlayer.motionZ *= motion;
            this.canJump = true;
        } else if (current.startsWith("AAC") && this.canJump) {
            if (this.longJump.wo()) {
                aEg.thePlayer.motionY = 0.42;
                aEg.thePlayer.motionX *= 1.35;
                aEg.thePlayer.motionZ *= 1.35;
            }
            this.canJump = false;
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorld = event -> {
        this.canJump = false;
        this.walkingDown = false;
    };

    @Override
    public void onDisable() {
        this.canJump = false;
        this.walkingDown = false;
    }
}