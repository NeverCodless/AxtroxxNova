package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;

/**
 * NoHurtCam：合并各客户端做法的单个模块。
 * 原版受击镜头抖动来自 EntityRenderer 对 hurtTime / attackedAtYaw 的采样，
 * 这里按客户端预设分别屏蔽镜头、偏航或两者。
 */
@ModuleInfo(aliases = {"NoHurtCam", "No Hurt Cam"}, description = "移除受击镜头抖动（各客户端做法合并）", category = Category.RENDER)
public final class NoHurtCam extends Module {

    private final ModeValue preset = new ModeValue("Preset", this)
            .add(new SubMode("Zen")).add(new SubMode("Vape")).add(new SubMode("Expo"))
            .add(new SubMode("Raven")).add(new SubMode("Myau")).add(new SubMode("Onyx"))
            .add(new SubMode("LiquidBounce")).add(new SubMode("Loftily"))
            .add(new SubMode("Both")).add(new SubMode("Camera Only")).add(new SubMode("Yaw Only"))
            .setDefault("Both");

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        String current = this.preset.wo().getName();
                boolean axtroxx$switch0;
        switch ((current)) {
            case "Zen":
            case "Raven":
            case "Onyx":
            case "LiquidBounce":
            case "Camera Only":
                axtroxx$switch0 = true;
                break;
            case "Expo":
            case "Loftily":
            case "Yaw Only":
                axtroxx$switch0 = false;
                break;
            default:
                axtroxx$switch0 = true;
                break;
        }
boolean camera = axtroxx$switch0;
                boolean axtroxx$switch1;
        switch ((current)) {
            case "Expo":
            case "Loftily":
            case "Yaw Only":
                axtroxx$switch1 = true;
                break;
            case "Zen":
            case "Raven":
            case "Onyx":
            case "LiquidBounce":
            case "Camera Only":
                axtroxx$switch1 = false;
                break;
            default:
                axtroxx$switch1 = true;
                break;
        }
boolean yaw = axtroxx$switch1;
        if (camera) {
            // 镜头抖动的强度直接由 hurtTime 驱动，清零即可完全消除
            aEg.thePlayer.hurtTime = 0;
        }
        if (yaw) {
            aEg.thePlayer.attackedAtYaw = 0.0F;
        }
    };

    @Override
    public void onDisable() {
        if (aEg.thePlayer != null) {
            aEg.thePlayer.attackedAtYaw = 0.0F;
        }
    }
}
