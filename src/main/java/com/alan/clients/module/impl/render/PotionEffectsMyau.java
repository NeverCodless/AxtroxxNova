package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

/**
 * PotionEffects，移植自 Myau：
 * 左上/自定义位置列出当前药水效果：图标 + 名称（含等级）+ 剩余时间，可调背景不透明度与偏移。
 * 文本与图标每 tick 缓存一次，渲染只画缓存；参考的 Modern 字体（UFontRenderer）在本工程没有等价实现，统一用内置字体。
 */
@ModuleInfo(aliases = {"PotionEffects - Myau"}, description = "药水效果列表（移植自 Myau）", category = Category.RENDER)
public final class PotionEffectsMyau extends Module {

    private final NumberValue background = new NumberValue("Background", this, 50.0, 0.0, 100.0, 1.0);
    private final NumberValue offsetX = new NumberValue("Offset X", this, 5.0, -1000.0, 1000.0, 1.0);
    private final NumberValue offsetY = new NumberValue("Offset Y", this, 80.0, -1000.0, 1000.0, 1.0);
    private final BooleanValue text = new BooleanValue("Text", this, true);
    private final BooleanValue icon = new BooleanValue("Icon", this, true);

    private static final int PADDING = 5;
    private static final int ICON_SIZE = 9;

    private final List<Row> rows = new ArrayList<>();
    private final List<PotionEffect> effectsBuffer = new ArrayList<>();
    private final Map<Integer, ItemStack> iconCache = new HashMap<>();
    private Font cachedFont;
    private int panelWidth;
    private int panelHeight;

    private static final class Row {
        final ItemStack icon;
        final String text;

        Row(ItemStack icon, String text) {
            this.icon = icon;
            this.text = text;
        }
    }

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            this.rows.clear();
            return;
        }
        // 效果全部消失时立即清空，别等下一次 250ms 刷新
        if (aEg.thePlayer.getActivePotionEffects().isEmpty()) {
            this.rows.clear();
            return;
        }
        // 文本含倒计时，但没必要每 tick 重建：250ms 刷新一次即可，且复用缓冲列表减少分配
        if (!this.rows.isEmpty() && aEg.thePlayer.ticksExisted % 5 != 0) {
            return;
        }
        this.rows.clear();
        this.panelWidth = 0;
        this.panelHeight = 0;
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        Collection<PotionEffect> active = aEg.thePlayer.getActivePotionEffects();
        if (active == null || active.isEmpty()) {
            return;
        }
        this.effectsBuffer.clear();
        this.effectsBuffer.addAll(active);
        this.effectsBuffer.sort(Comparator.comparingInt(PotionEffect::getDuration).reversed());
        List<PotionEffect> effects = this.effectsBuffer;
        Font font = this.font();
        int rowHeight = this.text.wo() ? Math.max(ICON_SIZE, font.height() > 0 ? (int) font.height() : 9) + PADDING : ICON_SIZE + PADDING;
        for (PotionEffect effect : effects) {
            // 服务端可发任意 id 的 S1E，potionTypes 长度固定，越界直接跳过
            int potionId = effect.getPotionID();
            if (potionId < 0 || potionId >= Potion.potionTypes.length) {
                continue;
            }
            Potion potion = Potion.potionTypes[potionId];
            if (potion == null) {
                continue;
            }
            int meta = effect.getPotionID() | (effect.isSplashPotion ? 0x4000 : 0);
            ItemStack stack = this.icon.wo() ? this.iconCache.computeIfAbsent(meta, m -> new ItemStack(Items.potionitem, 1, m)) : null;
            String label = this.text.wo() ? this.label(effect, potion) : "";
            this.rows.add(new Row(stack, label));
            int width = (this.icon.wo() ? ICON_SIZE + PADDING : 0)
                    + (this.text.wo() ? font.getStringWidth(label) : 0) + PADDING * 2;
            this.panelWidth = Math.max(this.panelWidth, width);
        }
        // 参考顶部有 "Potions" 标题，占一行高度
        this.panelWidth = Math.max(this.panelWidth, font.getStringWidth("Potions") + PADDING * 2);
        this.panelHeight = rowHeight * (this.rows.size() + 1) + PADDING;
    };

    private String label(PotionEffect effect, Potion potion) {
        StringBuilder sb = new StringBuilder(I18n.format(potion.getName(), new Object[0]));
        if (effect.getAmplifier() > 0) {
            sb.append(' ').append(I18n.format("enchantment.level." + (effect.getAmplifier() + 1), new Object[0]));
        }
        sb.append("  ").append(Potion.getDurationString(effect));
        return sb.toString();
    }

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (this.rows.isEmpty() || aEg.gameSettings == null || aEg.gameSettings.hideGUI) {
            return;
        }
        int x = (int) this.offsetX.wo().doubleValue();
        int y = (int) this.offsetY.wo().doubleValue();
        int alpha = (int) (this.background.wo().doubleValue() / 100.0 * 255.0);
        if (alpha > 0) {
            RenderUtil.e(x, y, this.panelWidth, this.panelHeight,
                    new Color(0, 0, 0, alpha));
        }
        Font font = this.font();
        int rowHeight = this.text.wo() ? Math.max(ICON_SIZE, font.height() > 0 ? (int) font.height() : 9) + PADDING : ICON_SIZE + PADDING;
        int rowY = y + PADDING / 2;
        font.a("Potions", x + PADDING, rowY + (rowHeight - PADDING - font.height()) / 2.0, 0xFFFFFFFF);
        rowY += rowHeight;
        for (Row row : this.rows) {
            int textX = x + PADDING;
            if (row.icon != null) {
                RenderUtil.a(textX, rowY, -1, row.icon);
                textX += ICON_SIZE + PADDING;
            }
            if (!row.text.isEmpty()) {
                font.a(row.text, textX, rowY + (rowHeight - PADDING - font.height()) / 2.0, 0xFFFFFFFF);
            }
            rowY += rowHeight;
        }
    };

    private Font font() {
        if (this.cachedFont == null) {
            this.cachedFont = FontManager.MAIN.a(14, FontWeight.REGULAR);
        }
        return this.cachedFont;
    }

    @Override
    public void onEnable() {
        this.rows.clear();
    }

    @Override
    public void onDisable() {
        this.rows.clear();
    }
}
