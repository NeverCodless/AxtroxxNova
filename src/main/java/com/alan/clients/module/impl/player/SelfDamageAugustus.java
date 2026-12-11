package com.alan.clients.module.impl.player;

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
import net.minecraft.network.play.client.C03PacketPlayer;

/**
 * SelfDamage，移植自 Augustus（简化版）：
 * 主动给自身制造摔落/位移伤害。Motion 模式直接把 motionY 拉高后下落；
 * Custom 模式连发带上抬偏移的 C04 位置包，让服务端认为玩家腾空。
 * 源中的 Packet1/Packet2/Fake/SetPosition/3Jump 依赖 Augustus 私有工具，未复刻。
 */
@ModuleInfo(aliases = {"SelfDamage - Augustus"}, description = "自身伤害制造（移植自 Augustus）", category = Category.PLAYER)
public final class SelfDamageAugustus extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Motion"))
            .add(new SubMode("Custom"))
            .setDefault("Motion");
    private final NumberValue motion = new NumberValue("Motion", this, 5.0, 0.0, 10.0, 0.1);
    private final NumberValue loops = new NumberValue("Loops", this, 51.0, 1.0, 100.0, 1.0);
    private final NumberValue yAddInLoop = new NumberValue("Y Add In Loop", this, 0.02, 0.0, 1.0, 0.01);
    private final BooleanValue onlyOnGround = new BooleanValue("Only On Ground", this, false);
    private final BooleanValue repeat = new BooleanValue("Repeat", this, false);
    private final NumberValue repeatTicks = new NumberValue("Repeat Ticks", this, 20.0, 1.0, 100.0, 1.0);

    private boolean triggered;
    private int tickCounter;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (this.triggered) {
            // Repeat：按间隔重新武装，周期性再次制造伤害
            if (this.repeat.wo() && ++this.tickCounter >= this.repeatTicks.wo().intValue()) {
                this.triggered = false;
                this.tickCounter = 0;
            }
            return;
        }
        if (this.onlyOnGround.wo() && !aEg.thePlayer.onGround) {
            return;
        }
        this.triggered = true;
        if ("Motion".equals(this.mode.wo().getName())) {
            aEg.thePlayer.motionY = this.motion.wo().doubleValue();
        } else {
            double baseY = aEg.thePlayer.posY;
            int count = this.loops.wo().intValue();
            for (int i = 0; i < count; i++) {
                PacketUtil.sendNoEvent(new C03PacketPlayer.C04PacketPlayerPosition(
                        aEg.thePlayer.posX, baseY + this.yAddInLoop.wo().doubleValue() * (i + 1), aEg.thePlayer.posZ, false));
            }
            PacketUtil.sendNoEvent(new C03PacketPlayer.C04PacketPlayerPosition(
                    aEg.thePlayer.posX, baseY, aEg.thePlayer.posZ, true));
        }
    };

    @Override
    public void onEnable() {
        this.triggered = false;
        this.tickCounter = 0;
    }
}
