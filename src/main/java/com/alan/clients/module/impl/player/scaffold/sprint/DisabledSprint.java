package com.alan.clients.module.impl.player.scaffold.sprint;

import com.alan.clients.module.impl.player.Scaffold;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.StrafeEvent;
import com.alan.clients.value.Mode;

public class DisabledSprint extends Mode<Scaffold> {
    @EventLink(value = 0)
    public final Listener<StrafeEvent> onPreMotionEvent = var0 -> {
        aEg.gameSettings.cgG.setPressed(false);
        aEg.thePlayer.setSprinting(false);
    };

    @Override
    public void onDisable() {
        // 模式被切走时同样要按物理输入还回疾跑键，否则 Scaffold 还开着但疾跑被永久锁死
        if (aEg.gameSettings != null && aEg.gameSettings.cgG != null) {
            aEg.gameSettings.cgG.setPressed(net.minecraft.client.settings.GameSettings.isKeyDown(aEg.gameSettings.cgG));
        }
    }

    public DisabledSprint(String var1, Scaffold scaffold) {
        super(var1, scaffold);
    }
}
