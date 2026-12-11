package com.alan.clients.module.impl.render;

import com.alan.clients.Client;
import com.alan.clients.component.impl.combat.TargetComponent;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.combat.KillAura;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.ui.vision.VisionTheme;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.EntityLivingBase;

/**
 * Nova Vision HUD：独立视觉系统的常驻层。
 * 左上渐变水印 + FPS/Ping，右侧模块列表，底部目标 HUD。
 * 所有绘制走 RenderUtil 的圆角/渐变，不依赖旧 Interface 模块。
 */
@ModuleInfo(aliases = {"Vision HUD", "NovaVision"}, description = "Nova Vision 视觉系统 HUD", category = Category.RENDER)
public final class VisionHud extends Module {

    private final BooleanValue watermark = new BooleanValue("Watermark", this, true);
    private final BooleanValue moduleList = new BooleanValue("Module List", this, true);
    private final BooleanValue targetHud = new BooleanValue("Target HUD", this, true);

    private final List<Module> activeModules = new ArrayList<>();
    private int refreshTicks;
    private String statsText = "";
    private ScaledResolution resolution;
    private EntityLivingBase cachedTarget;
    private int targetTicks;

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI) {
            return;
        }
        // 每帧复用一个 ScaledResolution，别在 width()/height() 里反复 new
        this.resolution = event.getScaledResolution();
        if (this.refreshTicks++ % 10 == 0) {
            this.refreshModules();
        }
        if (this.watermark.wo()) {
            this.drawWatermark();
        }
        if (this.moduleList.wo()) {
            this.drawModuleList();
        }
        if (this.targetHud.wo()) {
            this.drawTargetHud();
        }
    };

    private void refreshModules() {
        this.activeModules.clear();
        for (Module module : Client.a.g().getAll()) {
            if (module.isEnabled() && module.getModuleInfo() != null
                    && module.getModuleInfo().category() != Category.SCRIPT) {
                this.activeModules.add(module);
            }
        }
        Font font = FontManager.MAIN.a(11, FontWeight.BOLD);
        this.activeModules.sort(Comparator.comparingDouble(module -> -font.getStringWidth(module.getName())));

        // FPS/Ping 每 10 帧更新一次就够了，不用每帧拼接字符串和查玩家信息
        int fps = aEg.getDebugFPS();
        int ping = 0;
        if (!aEg.isSingleplayer() && aEg.thePlayer != null && aEg.getNetHandler() != null) {
            NetworkPlayerInfo info = aEg.getNetHandler().getPlayerInfo(aEg.thePlayer.getUniqueID());
            if (info != null) {
                ping = info.getResponseTime();
            }
        }
        this.statsText = fps + " FPS   " + ping + " ms";
    }

    private void drawWatermark() {
        double x = 10.0;
        double y = 10.0;
        RenderUtil.roundedRectangle(x, y, 128.0, 26.0, 9.0, VisionTheme.WINDOW_TOP);
        RenderUtil.horizontalGradient(x + 10.0, y + 8.0, 2.0, 10.0, VisionTheme.ACCENT, VisionTheme.ACCENT_ALT);
        FontManager.MAIN.a(13, FontWeight.BOLD).a("NOVA", x + 18.0, y + 6.0, VisionTheme.TEXT.getRGB());
        FontManager.MAIN.a(8, FontWeight.BOLD).a("VISION", x + 58.0, y + 9.0, VisionTheme.ACCENT.getRGB());

        int fps = aEg.getDebugFPS();
        Font small = FontManager.MAIN.a(9, FontWeight.BOLD);
        String stats = this.statsText.isEmpty() ? fps + " FPS   0 ms" : this.statsText;
        RenderUtil.roundedRectangle(x + 136.0, y, small.getStringWidth(stats) + 16.0, 26.0, 9.0, VisionTheme.WINDOW_TOP);
        small.a(stats, x + 144.0, y + 9.0, VisionTheme.SUBTEXT.getRGB());
    }

    private void drawModuleList() {
        Font font = FontManager.MAIN.a(11, FontWeight.BOLD);
        double right = this.width() - 10.0;
        double y = 10.0;
        int limit = Math.min(16, this.activeModules.size());
        for (int i = 0; i < limit; i++) {
            Module module = this.activeModules.get(i);
            double width = font.getStringWidth(module.getName()) + 18.0;
            double x = right - width;
            RenderUtil.roundedRectangle(x, y, width, 17.0, 6.0, VisionTheme.WINDOW_TOP);
            RenderUtil.horizontalGradient(x + 5.0, y + 4.0, 2.0, 9.0, VisionTheme.ACCENT, VisionTheme.ACCENT_ALT);
            font.a(module.getName(), x + 11.0, y + 5.0, VisionTheme.TEXT.getRGB());
            y += 19.0;
        }
    }

    private void drawTargetHud() {
        EntityLivingBase target = null;
        KillAura aura = this.e(KillAura.class);
        if (aura != null && aura.isEnabled() && aura.jE != null && !aura.jE.isDead) {
            target = aura.jE;
            this.cachedTarget = target;
        } else {
            // 没有 KillAura 目标时每 5 帧才扫一次实体，别每帧全量过滤
            if (this.targetTicks++ % 5 == 0) {
                List<EntityLivingBase> candidates = TargetComponent.f(6.0);
                this.cachedTarget = candidates.isEmpty() ? null : candidates.get(0);
            }
            target = this.cachedTarget;
            if (target != null && (target.isDead || target.worldObj != aEg.theWorld)) {
                target = null;
                this.cachedTarget = null;
            }
        }
        if (target == null) {
            return;
        }
        double width = 190.0;
        double height = 50.0;
        double x = (this.width() - width) / 2.0;
        double y = this.height() - height - 34.0;

        RenderUtil.roundedRectangle(x, y, width, height, 12.0, VisionTheme.WINDOW_TOP);
        RenderUtil.roundedRectangle(x, y, 2.5, height, 1.2, VisionTheme.ACCENT);
        FontManager.MAIN.a(12, FontWeight.BOLD).a(target.getName(), x + 12.0, y + 8.0, VisionTheme.TEXT.getRGB());
        FontManager.MAIN.a(9, FontWeight.BOLD).a(
                String.format("%.1f", aEg.thePlayer.getDistanceToEntity(target)) + "m",
                x + width - 34.0, y + 9.0, VisionTheme.SUBTEXT.getRGB());

        float health = target.getMaxHealth() <= 0.0F ? 0.0F
                : Math.max(0.0F, Math.min(1.0F, target.getHealth() / target.getMaxHealth()));
        RenderUtil.roundedRectangle(x + 12.0, y + 26.0, width - 24.0, 5.0, 2.5, VisionTheme.TRACK);
        RenderUtil.horizontalGradient(x + 12.0, y + 26.0, Math.max(3.0, (width - 24.0) * health), 5.0,
                health > 0.3F ? VisionTheme.ACCENT : VisionTheme.DANGER, VisionTheme.ACCENT_ALT);
        FontManager.MAIN.a(9, FontWeight.BOLD).a(
                Math.round(target.getHealth()) + " / " + Math.round(target.getMaxHealth()),
                x + 12.0, y + 36.0, VisionTheme.SUBTEXT.getRGB());
        FontManager.MAIN.a(9, FontWeight.BOLD).a(
                "ARMOR " + target.getTotalArmorValue(), x + width - 66.0, y + 36.0, VisionTheme.SUBTEXT.getRGB());
    }

    private double width() {
        return this.resolution != null ? this.resolution.getScaledWidth()
                : aEg.displayWidth / new net.minecraft.client.gui.ScaledResolution(aEg).getScaleFactor();
    }

    private double height() {
        return this.resolution != null ? this.resolution.getScaledHeight()
                : aEg.displayHeight / new net.minecraft.client.gui.ScaledResolution(aEg).getScaleFactor();
    }
}
