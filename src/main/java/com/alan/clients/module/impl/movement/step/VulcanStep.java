package com.alan.clients.module.impl.movement.step;

import com.alan.clients.module.impl.movement.Step;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.other.StepEvent;
import com.alan.clients.value.Mode;
import com.alan.clients.util.packet.PacketUtil;
import net.minecraft.network.play.client.C03PacketPlayer.C04PacketPlayerPosition;

public class VulcanStep extends Mode<Step> {
    @EventLink
    public final Listener<PreMotionEvent> onPreMotionEvent = var0 -> {
        if (aEg.thePlayer.cuz > 11) {
            aEg.thePlayer.stepHeight = 1.0F;
        } else {
            aEg.thePlayer.stepHeight = 0.6F;
        }
    };
    @EventLink
    public final Listener<StepEvent> onStep = var0 -> {
        if (var0.getHeight() > 0.6) {
            aEg.timer.dzD = 0.5F;
            PacketUtil.send(new C04PacketPlayerPosition(aEg.thePlayer.posX, aEg.thePlayer.posY + 0.5, aEg.thePlayer.posZ, true));
        }
    };

    public VulcanStep(String var1, Step step) {
        super(var1, step);
    }

    @Override
    public void onDisable() {
        if (aEg.thePlayer != null) {
            aEg.thePlayer.stepHeight = 0.6F;
        }
        // 关闭时必须把全局 timer 倍率复位，否则会永久沿用本模块最后一次写入的档位
        if (aEg.timer != null) {
            aEg.timer.dzD = 1.0F;
        }
    }
}
