package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;

/**
 * Performance：低配机帧率优化。
 * 打开时压渲染距离、关掉花哨图形/垂直同步/云层，并开 VBO；
 * 关闭时把原值全部还原，避免污染用户设置。
 * 注意：这个 jar 的 OptiFine 类全部被混淆成单字母，反射 of* 字段无效，所以不做假开关。
 */
@ModuleInfo(aliases = {"Performance", "FPS Boost"}, description = "帧率优化（渲染距离 / 图形 / 云层 / 粒子）", category = Category.PLAYER, autoEnabled = true)
public final class Performance extends Module {

    private final NumberValue renderDistance = new NumberValue("Render Distance", this, 6.0, 2.0, 12.0, 1.0);
    private final BooleanValue fastGraphics = new BooleanValue("Fast Graphics", this, true);
    private final BooleanValue fastClouds = new BooleanValue("Fast Clouds", this, true);
    private final BooleanValue disableVsync = new BooleanValue("Disable VSync", this, true);
    private final BooleanValue dynamicDistance = new BooleanValue("Dynamic Distance", this, false);

    private int oldDistance;
    private boolean oldFancy;
    private boolean oldVsync;
    private int oldParticles;
    private boolean oldVbo;
    private int oldAo;
    private int oldClouds;
    private int dynamicTarget;
    private boolean applied;
    private int ticks;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.gameSettings == null || aEg.theWorld == null) {
            return;
        }
        // 每 5 秒复检一次，防止被设置界面或其它模块改回去
        if (++this.ticks % 100 == 0 && this.applied) {
            if (this.dynamicDistance.wo()) {
                this.adjustForFps();
            } else {
                this.dynamicTarget = this.renderDistance.wo().intValue();
            }
            this.apply();
        }
    };

    /** FPS 低于 30 逐级降距离，高于 55 再逐级升回配置上限。 */
    private void adjustForFps() {
        int fps = net.minecraft.client.Minecraft.getDebugFPS();
        int max = this.renderDistance.wo().intValue();
        if (fps < 30) {
            this.dynamicTarget = Math.max(2, this.dynamicTarget - 1);
        } else if (fps > 55) {
            this.dynamicTarget = Math.min(max, this.dynamicTarget + 1);
        }
    }

    @Override
    public void onEnable() {
        if (aEg.gameSettings == null) {
            return;
        }
        this.oldDistance = aEg.gameSettings.renderDistanceChunks;
        this.oldFancy = aEg.gameSettings.fancyGraphics;
        this.oldVsync = aEg.gameSettings.enableVsync;
        this.oldParticles = aEg.gameSettings.particleSetting;
        this.oldVbo = aEg.gameSettings.useVbo;
        this.oldAo = aEg.gameSettings.ambientOcclusion;
        this.oldClouds = aEg.gameSettings.clouds;
        this.dynamicTarget = this.renderDistance.wo().intValue();
        this.applied = true;
        this.apply();
    }

    private void apply() {
        // Dynamic Distance 开启时使用动态调整后的值；同时受配置上限约束，
        // 避免把配置从 10 降到 4 后动态值还停在 8
        int max = Math.min(12, this.renderDistance.wo().intValue());
        int target = Math.max(2, Math.min(max, this.dynamicTarget));
        boolean reload = aEg.gameSettings.renderDistanceChunks != target;
        aEg.gameSettings.renderDistanceChunks = target;
        aEg.gameSettings.useVbo = true;
        aEg.gameSettings.particleSetting = 2;
        if (this.fastGraphics.wo()) {
            aEg.gameSettings.fancyGraphics = false;
            aEg.gameSettings.ambientOcclusion = 0;
        }
        if (this.disableVsync.wo()) {
            aEg.gameSettings.enableVsync = false;
        }
        if (this.fastClouds.wo()) {
            // 0 = 关闭云层，省一笔全屏几何开销
            aEg.gameSettings.clouds = 0;
        }
        if (reload && aEg.renderGlobal != null) {
            aEg.renderGlobal.loadRenderers();
        }
    }

    @Override
    public void onDisable() {
        if (!this.applied || aEg.gameSettings == null) {
            return;
        }
        aEg.gameSettings.renderDistanceChunks = this.oldDistance;
        aEg.gameSettings.fancyGraphics = this.oldFancy;
        aEg.gameSettings.enableVsync = this.oldVsync;
        aEg.gameSettings.particleSetting = this.oldParticles;
        aEg.gameSettings.useVbo = this.oldVbo;
        aEg.gameSettings.ambientOcclusion = this.oldAo;
        aEg.gameSettings.clouds = this.oldClouds;
        if (aEg.renderGlobal != null) {
            aEg.renderGlobal.loadRenderers();
        }
        this.applied = false;
    }
}
