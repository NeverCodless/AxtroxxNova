package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.util.BlockPos;

/**
 * AirStuck：把垂直速度钉住并可选伪造 onGround。
 * PreMotion 在原版移动包构造前触发，直接改事件 onGround，无需额外发包。
 */
@ModuleInfo(aliases = {"AirStuck"}, description = "原地悬空（OpenAugustus 参考）", category = Category.MOVEMENT)
public final class AirStuck extends Module {
    private final NumberValue vertical = new NumberValue("Vertical", this, 0.0, -1.0, 1.0, 0.01);
    private final BooleanValue onGround = new BooleanValue("On Ground", this, true);
    private final BooleanValue freezeXZ = new BooleanValue("Freeze XZ", this, false);

    @EventLink(value = 100)
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        aEg.thePlayer.motionY = this.vertical.wo().doubleValue();
        if (this.freezeXZ.wo()) {
            aEg.thePlayer.motionX = 0.0;
            aEg.thePlayer.motionZ = 0.0;
        }
        if (this.onGround.wo()) {
            aEg.thePlayer.onGround = true;
            event.setOnGround(true);
        }
    };

    @Override
    public void onDisable() {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.thePlayer.isInWater()
                || aEg.thePlayer.isOnLadder() || aEg.thePlayer.capabilities.isFlying) {
            return;
        }
        // 禁用时不要留下伪造的 onGround，按脚下实际方块恢复
        BlockPos below = new BlockPos(aEg.thePlayer.posX, aEg.thePlayer.posY - 0.5, aEg.thePlayer.posZ);
        aEg.thePlayer.onGround = aEg.theWorld.getBlockState(below).getBlock().getMaterial().isSolid();
    }
}