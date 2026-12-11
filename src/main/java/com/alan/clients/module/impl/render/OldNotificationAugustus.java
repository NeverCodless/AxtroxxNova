package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.ModuleToggleEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.awt.Color;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.gui.ScaledResolution;

/**
 * OldNotification，移植自 Augustus（Basic 样式）：
 * 模块开关时在屏幕上滑入一条通知，按住时间后在 Animation Time 内淡出。
 * 参考的 Windows 模式走系统托盘通知（非游戏内 UI），本工程不复刻。
 */
@ModuleInfo(aliases = {"OldNotification - Augustus"}, description = "模块开关通知（移植自 Augustus）", category = Category.RENDER)
public final class OldNotificationAugustus extends Module {

    private final ModeValue side = new ModeValue("Side", this)
            .add(new SubMode("Left")).add(new SubMode("Right"))
            .setDefault("Right");
    private final NumberValue y = new NumberValue("Y", this, 100.0, 0.0, 100.0, 1.0);
    private final NumberValue animationTime = new NumberValue("Animation Time", this, 400.0, 0.0, 1000.0, 10.0);
    private final NumberValue animationDuration = new NumberValue("Animation Duration", this, 2000.0, 0.0, 5000.0, 50.0);
    private final ColorValue color = new ColorValue("Color", this, new Color(0x7E85DE));
    private final BooleanValue onlyInGame = new BooleanValue("Only In Game", this, true);

    // ModuleToggleEvent 可能在 Netty 线程（模块自关）触发，用并发列表避免与渲染线程冲突
    private final List<Entry> entries = new CopyOnWriteArrayList<>();
    private Font cachedFont;

    private static final class Entry {
        final String text;
        final long createdAt;

        Entry(String text) {
            this.text = text;
            this.createdAt = System.currentTimeMillis();
        }
    }

    @EventLink
    public final Listener<ModuleToggleEvent> onToggle = event -> {
        Module module = event.getModule();
        if (module == null || module == this) {
            return;
        }
        if (this.onlyInGame.wo() && (aEg.thePlayer == null || aEg.theWorld == null)) {
            return;
        }
        // 渲染不派发时（无世界/隐藏 GUI）条目不会被清理，这里顺手修剪并限制上限，避免无界增长
        long now = System.currentTimeMillis();
        long life = this.animationDuration.wo().longValue() + Math.max(1L, this.animationTime.wo().longValue());
        this.entries.removeIf(e -> now - e.createdAt > life);
        while (this.entries.size() >= 8) {
            this.entries.remove(0);
        }
        this.entries.add(new Entry(module.getName() + " toggled " + (module.isEnabled() ? "on" : "off")));
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (this.entries.isEmpty() || aEg.gameSettings == null || aEg.gameSettings.hideGUI) {
            return;
        }
        long now = System.currentTimeMillis();
        long duration = this.animationDuration.wo().longValue();
        long fade = Math.max(1L, this.animationTime.wo().longValue());
        this.entries.removeIf(e -> now - e.createdAt > duration + fade);

        ScaledResolution sr = event.getScaledResolution();
        // 字号固定，缓存 Font 引用，避免每帧走 FontManager 的 map 查找
        if (this.cachedFont == null) {
            this.cachedFont = FontManager.MAIN.a(14, FontWeight.REGULAR);
        }
        Font font = this.cachedFont;
        int baseY = (int) ((sr.getScaledHeight() - 60) * (this.y.wo().doubleValue() / 100.0));
        for (int i = 0; i < this.entries.size(); i++) {
            Entry entry = this.entries.get(i);
            long age = now - entry.createdAt;
            float alpha;
            if (age < fade) {
                alpha = (float) age / fade;
            } else if (age > duration) {
                alpha = 1.0F - (float) (age - duration) / fade;
            } else {
                alpha = 1.0F;
            }
            alpha = Math.max(0.0F, Math.min(1.0F, alpha));

            double width = font.getStringWidth(entry.text) + 12.0;
            double x = "Right".equals(this.side.wo().getName())
                    ? sr.getScaledWidth() - width - 4.0
                    : 4.0;
            // 默认 Y=100 在屏幕底部，向下堆叠会出屏；改为向上堆叠并夹在屏幕内
            double yPos = Math.min(baseY - i * 24.0, sr.getScaledHeight() - 24.0);
            Color base = this.color.wo();
            Color blended = new Color(base.getRed(), base.getGreen(), base.getBlue(),
                    (int) (base.getAlpha() * alpha));
            RenderUtil.e(x, yPos, width, 20.0, blended);
            font.a(entry.text, x + 6.0, yPos + 5.0,
                    new Color(255, 255, 255, (int) (255 * alpha)).getRGB());
        }
    };

    @Override
    public void onEnable() {
        this.entries.clear();
    }

    @Override
    public void onDisable() {
        this.entries.clear();
    }
}
