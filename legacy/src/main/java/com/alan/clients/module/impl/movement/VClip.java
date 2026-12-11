package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.network.play.client.C03PacketPlayer;

/**
 * VClip，移植自 Augustus：
 * 开启模块时垂直穿一段距离，向上/向下可选，建议绑键使用。
 * Augustus 原版用潜行键每 tick 触发，会让正常潜行不断下坠，这里改成开启即传送一次。
 */
@ModuleInfo(aliases = {"VClip"}, description = "垂直穿墙传送（移植自 Augustus）", category = Category.MOVEMENT)
public final class VClip extends Module {

    private static final String MODE_DOWN = "Down";
    private static final String MODE_UP = "Up";

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode(MODE_DOWN))
            .add(new SubMode(MODE_UP))
            .setDefault(MODE_DOWN);
    private final NumberValue distance = new NumberValue("Distance", this, 3.0, 1.0, 10.0, 1.0);

    @Override
    public void onEnable() {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.thePlayer.capabilities.isFlying) {
            return;
        }
        double dy = MODE_UP.equals(this.mode.wo().getName())
                ? this.distance.wo().doubleValue()
                : -this.distance.wo().doubleValue();
        double x = aEg.thePlayer.posX;
        double y = aEg.thePlayer.posY + dy;
        double z = aEg.thePlayer.posZ;
        aEg.thePlayer.setPosition(x, y, z);
        // 同步给服务端，能否接受取决于服务器反作弊
        PacketUtil.sendNoEvent(new C03PacketPlayer.C04PacketPlayerPosition(x, y, z, false));
    }
}
