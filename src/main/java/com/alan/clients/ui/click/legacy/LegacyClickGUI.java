package com.alan.clients.ui.click.legacy;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.Value;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.MathHelper;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * 第三方风格的列表式 ClickGUI（Vape / LiquidBounce 两套配色）。
 * 顶部是分类页签，左侧是模块开关，右侧是当前模块的设置。
 * 设置操作：布尔点击切换；数字左半减、右半加；模式点击循环。
 */
public class LegacyClickGUI extends GuiScreen {

    private static final Category[] TABS = {
            Category.COMBAT, Category.MOVEMENT, Category.PLAYER, Category.RENDER, Category.EXPLOIT, Category.GHOST
    };

    private final Color accent;
    private Category tab = Category.COMBAT;
    private Module selected;
    private double scroll;

    // 每帧重建的点击区域
    private final List<double[]> tabBounds = new ArrayList<>();
    private final List<Object[]> moduleBounds = new ArrayList<>();
    private final List<Object[]> valueBounds = new ArrayList<>();

    public LegacyClickGUI(int accentRgb) {
        this.accent = new Color(accentRgb);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.tabBounds.clear();
        this.moduleBounds.clear();
        this.valueBounds.clear();

        double windowWidth = Math.min(this.width - 40, 520);
        double windowHeight = Math.min(this.height - 40, 320);
        double left = (this.width - windowWidth) / 2.0;
        double top = (this.height - windowHeight) / 2.0;

        RenderUtil.d(0.0, 0.0, this.width, this.height, new Color(0, 0, 0, 120));
        RenderUtil.roundedRectangle(left, top, windowWidth, windowHeight, 6.0, new Color(16, 16, 20, 245));
        RenderUtil.roundedRectangle(left, top, windowWidth, 26.0, 6.0, new Color(24, 24, 30, 255));

        double tabWidth = windowWidth / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            Category category = TABS[i];
            double tabX = left + i * tabWidth;
            boolean active = category == this.tab;
            if (active) {
                RenderUtil.d(tabX, top, tabWidth, 26.0, new Color(this.accent.getRed(), this.accent.getGreen(), this.accent.getBlue(), 60));
                RenderUtil.d(tabX, top + 24.0, tabWidth, 2.0, this.accent);
            }
            String name = category == Category.COMBAT ? "Combat"
                    : category == Category.MOVEMENT ? "Movement"
                    : category == Category.PLAYER ? "Player"
                    : category == Category.RENDER ? "Render"
                    : category == Category.EXPLOIT ? "Exploit" : "Ghost";
            double textX = tabX + tabWidth / 2.0 - FontManager.MAIN.a(14, FontWeight.BOLD).getStringWidth(name) / 2.0;
            FontManager.MAIN.a(14, FontWeight.BOLD).a(name, textX, top + 7.0, active ? -1 : new Color(160, 160, 170).getRGB());
            this.tabBounds.add(new double[]{tabX, top, tabWidth, 26.0, i});
        }

        // 左侧模块列表
        List<Module> modules = new ArrayList<>();
        for (Module module : Client.a.g().getAll()) {
            if (module.getModuleInfo() != null && module.getModuleInfo().category() == this.tab) {
                modules.add(module);
            }
        }
        double listX = left + 6.0;
        double listY = top + 32.0;
        double listWidth = windowWidth * 0.55 - 10.0;
        double rowHeight = 15.0;
        int visibleRows = (int) ((windowHeight - 40.0) / rowHeight);
        this.scroll = MathHelper.clamp_double(this.scroll, 0.0, Math.max(0, modules.size() - visibleRows));

        RenderUtil.roundedRectangle(listX - 2.0, listY - 2.0, listWidth + 4.0, windowHeight - 38.0, 4.0, new Color(10, 10, 13, 160));
        int start = (int) this.scroll;
        for (int i = start; i < Math.min(modules.size(), start + visibleRows); i++) {
            Module module = modules.get(i);
            double rowY = listY + (i - start) * rowHeight;
            boolean hovered = mouseX >= listX && mouseX <= listX + listWidth && mouseY >= rowY && mouseY <= rowY + rowHeight;
            boolean isSelected = module == this.selected;
            if (isSelected) {
                RenderUtil.d(listX, rowY, listWidth, rowHeight, new Color(this.accent.getRed(), this.accent.getGreen(), this.accent.getBlue(), 45));
            } else if (hovered) {
                RenderUtil.d(listX, rowY, listWidth, rowHeight, new Color(255, 255, 255, 12));
            }
            int textColor = module.isEnabled() ? this.accent.getRGB() : new Color(190, 190, 200).getRGB();
            FontManager.MAIN.a(12, FontWeight.REGULAR).a(module.getName(), listX + 4.0, rowY + 2.0, textColor);
            this.moduleBounds.add(new Object[]{module, listX, rowY, listWidth, rowHeight});
        }

        // 右侧设置面板
        double panelX = left + windowWidth * 0.55 + 4.0;
        double panelWidth = windowWidth - (panelX - left) - 8.0;
        RenderUtil.roundedRectangle(panelX - 2.0, listY - 2.0, panelWidth + 4.0, windowHeight - 38.0, 4.0, new Color(10, 10, 13, 160));
        if (this.selected != null) {
            FontManager.MAIN.a(14, FontWeight.BOLD).a(this.selected.getName(), panelX + 4.0, listY + 2.0, this.accent.getRGB());
            double valueY = listY + 22.0;
            for (Value<?> value : this.selected.getValues()) {
                if (value.isVisible() || value.getHideIf() != null) {
                    // 隐藏条件由组件层处理，这里只跳过明确不可见的
                }
                String text;
                if (value instanceof BooleanValue) {
                    text = value.getName() + ": " + (((BooleanValue) (value)).wo() ? "ON" : "OFF");
                } else if (value instanceof NumberValue) {
                    text = value.getName() + ": " + ((NumberValue) (value)).wo().doubleValue();
                } else if (value instanceof ModeValue) {
                    text = value.getName() + ": " + ((ModeValue) (value)).wo().getName();
                } else {
                    continue;
                }
                FontManager.MAIN.a(12, FontWeight.REGULAR).a(text, panelX + 4.0, valueY, new Color(200, 200, 210).getRGB());
                this.valueBounds.add(new Object[]{value, panelX, valueY - 1.0, panelWidth, 12.0});
                valueY += 13.0;
            }
        } else {
            FontManager.MAIN.a(12, FontWeight.REGULAR).a("Click a module to edit", panelX + 4.0, listY + 2.0, new Color(140, 140, 150).getRGB());
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        for (double[] bounds : this.tabBounds) {
            if (this.inside(mouseX, mouseY, bounds[0], bounds[1], bounds[2], bounds[3])) {
                this.tab = TABS[(int) bounds[4]];
                this.scroll = 0.0;
                this.selected = null;
                return;
            }
        }

        for (Object[] entry : this.moduleBounds) {
            Module module = (Module) entry[0];
            if (this.inside(mouseX, mouseY, (Double) entry[1], (Double) entry[2], (Double) entry[3], (Double) entry[4])) {
                if (mouseButton == 1) {
                    this.selected = module;
                } else {
                    module.toggle();
                    this.selected = module;
                }
                return;
            }
        }

        for (Object[] entry : this.valueBounds) {
            Value<?> value = (Value<?>) entry[0];
            if (!this.inside(mouseX, mouseY, (Double) entry[1], (Double) entry[2], (Double) entry[3], (Double) entry[4])) {
                continue;
            }
            if (value instanceof BooleanValue) {
                ((BooleanValue) (value)).setValueAsObject(!((BooleanValue) (value)).wo());
            } else if (value instanceof ModeValue) {
                List<com.alan.clients.value.Mode<?>> modes = ((ModeValue) (value)).getModes();
                if (modes.size() > 1) {
                    int index = modes.indexOf(((ModeValue) (value)).wo());
                    ((ModeValue) (value)).update(modes.get((index + 1) % modes.size()));
                }
            } else if (value instanceof NumberValue) {
                double min = ((NumberValue) (value)).getMin().doubleValue();
                double max = ((NumberValue) (value)).getMax().doubleValue();
                double step = Math.max(0.01, ((NumberValue) (value)).getDecimalPlaces().doubleValue());
                double next = ((NumberValue) (value)).wo().doubleValue() + step;
                if (next > max) {
                    next = min;
                }
                ((NumberValue) (value)).setValueAsObject(next);
            }
            return;
        }

        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    private boolean inside(int mouseX, int mouseY, double x, double y, double width, double height) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            this.scroll -= Integer.signum(wheel) * 2;
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            aEg.displayGuiScreen(null);
            Client.a.g().c(com.alan.clients.module.impl.render.ClickGUI.class).setEnabled(false);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }
}
