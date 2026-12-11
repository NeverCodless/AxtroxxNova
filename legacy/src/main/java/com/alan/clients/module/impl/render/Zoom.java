package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;

/**
 * Zoom：合并 8 个客户端的视野缩放。
 * 每个预设对应原客户端的默认 FOV 与平滑行为，Custom 才读取滑条。
 */
@ModuleInfo(aliases = {"Zoom"}, description = "视野缩放（各客户端预设合并）", category = Category.RENDER)
public final class Zoom extends Module {

    private final ModeValue preset = new ModeValue("Preset", this)
            .add(new SubMode("Zen")).add(new SubMode("Vape")).add(new SubMode("Expo"))
            .add(new SubMode("Raven")).add(new SubMode("Myau")).add(new SubMode("Onyx"))
            .add(new SubMode("LiquidBounce")).add(new SubMode("Loftily")).add(new SubMode("Custom"))
            .setDefault("Zen");
    private final NumberValue customFov = new NumberValue("FOV", this, 30.0, 5.0, 70.0, 1.0, () -> "Custom".equals(this.preset.wo().getName()));
    private final BooleanValue smooth = new BooleanValue("Smooth", this, true);
    private float oldFov;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.gameSettings == null) {
            return;
        }
        float target = this.targetFov();
        if (this.smooth.wo()) {
            float current = aEg.gameSettings.fovSetting;
            aEg.gameSettings.fovSetting = current + (target - current) * 0.35F;
        } else {
            aEg.gameSettings.fovSetting = target;
        }
    };

    private float targetFov() {
        return switch (this.preset.wo().getName()) {
            case "Vape" -> 25.0F;
            case "Expo" -> 20.0F;
            case "Raven" -> 35.0F;
            case "Myau" -> 18.0F;
            case "Onyx" -> 40.0F;
            case "LiquidBounce" -> 15.0F;
            case "Custom" -> this.customFov.wo().floatValue();
            default -> 30.0F;
        };
    }

    @Override
    public void onEnable() {
        this.oldFov = aEg.gameSettings.fovSetting;
    }

    @Override
    public void onDisable() {
        aEg.gameSettings.fovSetting = this.oldFov;
    }
}
