package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;

/**
 * PerspectiveSwap：锁定第一/第三人物视角，挥动或攻击时临时回第一人称。
 * 参考 FDPClient AutoF5 / QuickPerspectiveSwap，只改本地摄像机，不发包。
 */
@ModuleInfo(aliases = {"PerspectiveSwap"}, description = "锁定视角（FDPClient 参考）", category = Category.RENDER)
public final class PerspectiveSwap extends Module {
    private final ModeValue perspective = new ModeValue("Perspective", this)
            .add(new SubMode("Third Back"))
            .add(new SubMode("Third Front"))
            .add(new SubMode("First"))
            .setDefault("Third Back");
    private final BooleanValue autoReturnOnAttack = new BooleanValue("Auto Return On Attack", this, true);
    private int previousView;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.gameSettings == null) {
            return;
        }
        if (this.autoReturnOnAttack.wo()
                && (aEg.thePlayer.isSwingInProgress || aEg.gameSettings.cgK.pressTime != 0)) {
            aEg.gameSettings.thirdPersonView = 0;
            return;
        }
        aEg.gameSettings.thirdPersonView = this.targetView();
    };

    @Override
    public void onEnable() {
        if (aEg.gameSettings != null) {
            this.previousView = aEg.gameSettings.thirdPersonView;
            aEg.gameSettings.thirdPersonView = this.targetView();
        }
    }

    @Override
    public void onDisable() {
        if (aEg.gameSettings != null) {
            aEg.gameSettings.thirdPersonView = this.previousView;
        }
    }

    private int targetView() {
                int axtroxx$switch0;
        switch ((this.perspective.wo().getName())) {
            case "Third Front":
                axtroxx$switch0 = 2;
                break;
            case "First":
                axtroxx$switch0 = 0;
                break;
            default:
                axtroxx$switch0 = 1;
                break;
        }
return axtroxx$switch0;
    }
}