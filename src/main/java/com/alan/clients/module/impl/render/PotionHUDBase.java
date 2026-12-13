package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.SubMode;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.DragValue;
import java.awt.Color;
import java.util.Map;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

/**
 * PotionHUD 公用底座：列出当前药水效果与剩余秒数。
 * List 带背景板，Compact 只有文字。
 */
public abstract class PotionHUDBase extends Module {
    private static final Color POTION_BG = new Color(0, 0, 0, 120);
    private static final Color TIMELINE_BG = new Color(12, 14, 18, 185);
    private static final Color BAR_BG = new Color(255, 255, 255, 28);
    private static final Color LOW_TIME = new Color(255, 92, 72);

    protected final DragValue position = new DragValue("Position", this, new Vector2d(10.0, 150.0));
    private final Font listFont = FontManager.MAIN.a(12, FontWeight.REGULAR);
    private final Font compactFont = FontManager.MAIN.a(13, FontWeight.REGULAR);
    private final Font timelineFont = FontManager.MAIN.a(13, FontWeight.MEDIUM);
    private final Map<PotionEffect, Integer> maxDurations = new java.util.IdentityHashMap<>();
    private final java.util.IdentityHashMap<PotionEffect, Boolean> activeEffects = new java.util.IdentityHashMap<>();

    /** I18n.format 有资源查找开销，按 potion|amplifier 缓存显示名，避免每帧重复本地化。 */
    private final java.util.Map<String, String> nameCache = new java.util.HashMap<>();
    /** duration 只在每 tick 变化，按 tick 值缓存格式化结果，避免每帧重复走 Formatter。 */
    private final java.util.Map<Integer, String> timeCache = new java.util.HashMap<>();
    private ModeValue style;
    private ColorValue color;

    protected PotionHUDBase(int rgb) {
        this.style = new ModeValue("Style", this)
                .add(new SubMode("List"))
                .add(new SubMode("Compact"))
                .add(new SubMode("Timeline"))
                .setDefault("List");
        this.color = new ColorValue("Color", this, new Color(rgb));
    }

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI) {
            return;
        }
        double x = this.position.apP.x;
        double y = this.position.apP.y;
        int index = 0;
        String style = this.style.wo().getName();
        this.activeEffects.clear();
        for (PotionEffect effect : aEg.thePlayer.getActivePotionEffects()) {
            this.activeEffects.put(effect, Boolean.TRUE);
        }
        for (PotionEffect effect : aEg.thePlayer.getActivePotionEffects()) {
            int effectId = effect.getPotionID();
            // 服务端可以发任意 id 的 S1E，potionTypes 只有 32 项，越界会每帧崩 HUD
            if (effectId < 0 || effectId >= Potion.potionTypes.length) {
                continue;
            }
            Potion potion = Potion.potionTypes[effectId];
            if (potion == null) {
                continue;
            }
            int amplifierLevel = effect.getAmplifier();
            // 语言参与 key：切换语言后旧译文不能复用
            String cacheKey = effectId + "|" + amplifierLevel + "|" + aEg.gameSettings.language;
            String name = this.nameCache.get(cacheKey);
            if (name == null) {
                String base;
                try {
                    base = potion.getName() == null ? "Potion " + effectId
                            : net.minecraft.client.resources.I18n.format(potion.getName(), new Object[0]);
                } catch (Throwable throwable) {
                    base = "Potion " + effectId;
                }
                name = (amplifierLevel > 0 ? base + " " + this.roman(amplifierLevel + 1) : base);
                // 本地化字符串可能随语言切换变化，缓存上限保护即可（语言切换时数值不变但文本会变，
                // 这里以语言标识参与 key 之外，简单起见在 onDisable/世界切换时清空）
                if (this.nameCache.size() > 256) {
                    this.nameCache.clear();
                }
                this.nameCache.put(cacheKey, name);
            }
            boolean infinite = effect.getIsPotionDurationMax();
            String time;
            if (infinite) {
                time = "∞";
            } else {
                int durationTicks = effect.getDuration();
                String cachedTime = this.timeCache.get(durationTicks);
                if (cachedTime == null) {
                    if (this.timeCache.size() > 256) {
                        this.timeCache.clear();
                    }
                    cachedTime = String.format("%.1fs", durationTicks / 20.0F);
                    this.timeCache.put(durationTicks, cachedTime);
                }
                time = cachedTime;
            }
            if ("Timeline".equals(style)) {
                int duration = effect.getDuration();
                int maximum = this.maxDurations.getOrDefault(effect, duration);
                if (duration > maximum) {
                    maximum = duration;
                    this.maxDurations.put(effect, maximum);
                }
                float fraction = infinite ? 1.0F : Math.max(0.0F, Math.min(1.0F, duration / (float)Math.max(1, maximum)));
                double rowY = y + index * 25.0;
                RenderUtil.roundedRectangle(x, rowY, 164.0, 22.0, 4.0, TIMELINE_BG);
                if (potion.hasStatusIcon()) {
                    int icon = potion.getStatusIconIndex();
                    RenderUtil.a(GuiContainer.inventoryBackground, (float)x + 3.0F, (float)rowY + 2.0F,
                            icon % 8 * 18, 198 + icon / 8 * 19, 18, 18, 256, 256, 18.0F, 18.0F);
                }
                this.timelineFont.a(name, x + 26.0, rowY + 3.0, this.color.wo().getRGB());
                float timeWidth = this.timelineFont.getStringWidth(time);
                this.timelineFont.a(time, x + 158.0 - timeWidth, rowY + 3.0,
                        !infinite && duration < 100 ? LOW_TIME.getRGB() : 0xFFFFFFFF);
                RenderUtil.d(x + 26.0, rowY + 17.0, 132.0, 3.0, BAR_BG);
                RenderUtil.d(x + 26.0, rowY + 17.0, 132.0 * fraction, 3.0,
                        !infinite && duration < 100 ? LOW_TIME : this.color.wo());
            } else if ("Compact".equals(style)) {
                String text = name + "  " + time;
                this.compactFont.a(text, x, y + index * 11.0, this.color.wo().getRGB());
            } else {
                String text = name + "  " + time;
                RenderUtil.d(x, y + index * 13.0, 110.0, 12.0, POTION_BG);
                this.listFont.a(text, x + 3.0, y + index * 13.0 + 1.0, this.color.wo().getRGB());
            }
            index++;
        }
        this.maxDurations.keySet().retainAll(this.activeEffects.keySet());
        double timelineHeight = Math.max(22.0, index * 25.0 - 3.0);
        if ("Timeline".equals(style) && (this.position.aHe.x != 164.0 || this.position.aHe.y != timelineHeight)) {
            this.position.n(new Vector2d(164.0, timelineHeight));
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.maxDurations.clear();
        this.activeEffects.clear();
        this.timeCache.clear();
    };

    private String roman(int value) {
        switch (value) {
            case 2: return "II";
            case 3: return "III";
            case 4: return "IV";
            case 5: return "V";
            default: return String.valueOf(value);
        }
    }
}
