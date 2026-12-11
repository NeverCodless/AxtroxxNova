package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.network.play.client.C0BPacketEntityAction;

/**
 * SilentSneak，移植自 NightX：
 * Normal = 只给服务端发潜行包，本地不减速；
 * Legit  = 直接按住潜行键。
 */
@ModuleInfo(aliases = {"SilentSneak"}, description = "静默潜行（移植自 NightX）", category = Category.MOVEMENT)
public final class SilentSneak extends Module {

    private static final String MODE_NORMAL = "Normal";
    private static final String MODE_LEGIT = "Legit";

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode(MODE_NORMAL)).add(new SubMode(MODE_LEGIT)).setDefault(MODE_NORMAL);

    private boolean sentSneak;

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (!MODE_NORMAL.equals(this.mode.wo().getName())) {
            return;
        }
        // 玩家自己在潜行时交给原版发包，不要重复发
        if (aEg.thePlayer.isSneaking()) {
            this.sentSneak = false;
            return;
        }
        if (!this.sentSneak) {
            PacketUtil.sendNoEvent(new C0BPacketEntityAction(
                    aEg.thePlayer, C0BPacketEntityAction.Action.START_SNEAKING));
            this.sentSneak = true;
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (MODE_LEGIT.equals(this.mode.wo().getName())) {
            aEg.gameSettings.keyBindSneak.setPressed(true);
        }
    };

    @Override
    public void onEnable() {
        this.sentSneak = false;
    }

    @Override
    public void onDisable() {
        if (this.sentSneak) {
            if (aEg.thePlayer != null) {
                PacketUtil.sendNoEvent(new C0BPacketEntityAction(
                        aEg.thePlayer, C0BPacketEntityAction.Action.STOP_SNEAKING));
            }
            this.sentSneak = false;
        }
        if (!GameSettings.isKeyDown(aEg.gameSettings.keyBindSneak)) {
            aEg.gameSettings.keyBindSneak.setPressed(false);
        }
    }
}
