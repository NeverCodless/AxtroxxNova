package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.NumberValue;
import org.lwjgl.input.Keyboard;

/**
 * CustomZoom，移植自 Augustus：
 * 按住左 Ctrl（界面关闭时）把 fovSetting 除以缩放倍数实现望远镜缩放，松开恢复原 FOV。
 * 采用与 FovModifierAugustus 相同的 gameSettings.fovSetting 直接赋值方案，无额外渲染钩子。
 */
@ModuleInfo(aliases = {"CustomZoom - Augustus"}, description = "按住左 Ctrl 望远镜缩放（移植自 Augustus）", category = Category.RENDER)
public final class CustomZoomAugustus extends Module {

    private final NumberValue zoomFactor = new NumberValue("Zoom Factor", this, 4.0, 1.0, 10.0, 0.5);

    private boolean zooming;
    private float savedFov = -1.0F;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.gameSettings == null || aEg.thePlayer == null) {
            return;
        }
        boolean wantZoom = aEg.currentScreen == null && Keyboard.isKeyDown(Keyboard.KEY_LCONTROL);
        if (wantZoom) {
            if (!this.zooming) {
                this.savedFov = aEg.gameSettings.fovSetting;
                this.zooming = true;
            }
            aEg.gameSettings.fovSetting = (float) (this.savedFov / this.zoomFactor.wo().doubleValue());
        } else if (this.zooming) {
            aEg.gameSettings.fovSetting = this.savedFov;
            this.zooming = false;
        }
    };

    @Override
    public void onDisable() {
        if (this.zooming && aEg.gameSettings != null) {
            aEg.gameSettings.fovSetting = this.savedFov;
        }
        this.zooming = false;
        this.savedFov = -1.0F;
    }
}