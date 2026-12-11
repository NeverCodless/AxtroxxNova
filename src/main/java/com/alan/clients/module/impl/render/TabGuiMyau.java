package com.alan.clients.module.impl.render;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.input.KeyboardInputEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.util.localization.Localization;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import java.awt.Color;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * TabGui，移植自 Myau：
 * 游戏内左侧的键盘导航标签菜单。↑/↓ 选分类，→ 或回车展开模块列表，展开后 ↑/↓ 选模块、回车开关、← 收起。
 * 模块按分类只构建一次缓存，绘制只画当前滚动窗口内的行（避免每帧遍历/绘制全部 500+ 模块）。
 */
@ModuleInfo(aliases = {"TabGui - Myau"}, description = "键盘导航的分类标签 GUI（移植自 Myau）", category = Category.RENDER)
public final class TabGuiMyau extends Module {

    private static final Category[] CATEGORIES = {
        Category.COMBAT, Category.MOVEMENT, Category.PLAYER,
        Category.RENDER, Category.EXPLOIT, Category.GHOST, Category.SCRIPT
    };
    private static final int KEY_UP = 200;
    private static final int KEY_DOWN = 208;
    private static final int KEY_LEFT = 203;
    private static final int KEY_RIGHT = 205;
    private static final int KEY_ENTER = 28;
    private static final int VISIBLE_ROWS = 12;

    private static final Color BG = new Color(0, 0, 0, 140);
    private static final Color SELECTED = new Color(60, 120, 255, 180);
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREY = 0xFFB0B0B0;
    private static final int GREEN = 0xFF55FF55;

    private final BooleanValue background = new BooleanValue("Background", this, true);

    private int selectedCategory;
    private int selectedModule;
    private boolean expanded;
    private Map<Category, List<Module>> cache;

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.gameSettings == null
                || aEg.gameSettings.hideGUI || aEg.currentScreen != null) {
            return;
        }
        List<Module> modules = this.modulesOf(CATEGORIES[this.selectedCategory]);
        if (this.selectedModule >= modules.size()) {
            this.selectedModule = Math.max(0, modules.size() - 1);
        }
        Font font = FontManager.MAIN.a(14, FontWeight.BOLD);
        double x = 4.0;
        double y = 28.0;
        double rowH = 13.0;
        double pad = 4.0;

        double catWidth = 0.0;
        for (Category category : CATEGORIES) {
            catWidth = Math.max(catWidth, font.getStringWidth(this.catName(category)));
        }
        catWidth += pad * 2;
        if (this.background.wo()) {
            RenderUtil.e(x, y, catWidth, rowH * CATEGORIES.length, BG);
        }
        for (int i = 0; i < CATEGORIES.length; i++) {
            boolean selected = i == this.selectedCategory;
            double rowY = y + i * rowH;
            if (selected) {
                RenderUtil.e(x, rowY, catWidth, rowH, SELECTED);
            }
            font.a(this.catName(CATEGORIES[i]), x + pad, rowY + 3.0, selected ? WHITE : GREY);
        }

        if (!this.expanded || modules.isEmpty()) {
            return;
        }
        double mx = x + catWidth + 2.0;
        int size = modules.size();
        int visible = Math.min(VISIBLE_ROWS, size);
        int offset = Math.max(0, Math.min(this.selectedModule - visible / 2, size - visible));
        double modWidth = 0.0;
        for (int i = offset; i < offset + visible; i++) {
            modWidth = Math.max(modWidth, font.getStringWidth(this.modName(modules.get(i))));
        }
        modWidth += pad * 2;
        if (this.background.wo()) {
            RenderUtil.e(mx, y, modWidth, rowH * visible, BG);
        }
        for (int i = offset; i < offset + visible; i++) {
            Module module = modules.get(i);
            boolean selected = i == this.selectedModule;
            double rowY = y + (i - offset) * rowH;
            if (selected) {
                RenderUtil.e(mx, rowY, modWidth, rowH, SELECTED);
            }
            int color = module.isEnabled() ? GREEN : (selected ? WHITE : GREY);
            font.a(this.modName(module), mx + pad, rowY + 3.0, color);
        }
    };

    @EventLink
    public final Listener<KeyboardInputEvent> onKey = event -> {
        if (aEg.thePlayer == null || event.getGuiScreen() != null) {
            return;
        }
        List<Module> modules = this.modulesOf(CATEGORIES[this.selectedCategory]);
        switch (event.getKeyCode()) {
            case KEY_UP:
                if (this.expanded) {
                    if (modules.isEmpty()) {
                        return;
                    }
                    this.selectedModule = (this.selectedModule - 1 + modules.size()) % modules.size();
                } else {
                    this.selectedCategory = (this.selectedCategory - 1 + CATEGORIES.length) % CATEGORIES.length;
                    this.selectedModule = 0;
                }
                break;
            case KEY_DOWN:
                if (this.expanded) {
                    if (modules.isEmpty()) {
                        return;
                    }
                    this.selectedModule = (this.selectedModule + 1) % modules.size();
                } else {
                    this.selectedCategory = (this.selectedCategory + 1) % CATEGORIES.length;
                    this.selectedModule = 0;
                }
                break;
            case KEY_RIGHT:
                if (!this.expanded) {
                    this.expanded = true;
                    this.selectedModule = 0;
                }
                break;
            case KEY_ENTER:
                if (!this.expanded) {
                    this.expanded = true;
                    this.selectedModule = 0;
                } else if (!modules.isEmpty()) {
                    modules.get(this.selectedModule).toggle();
                }
                break;
            case KEY_LEFT:
                this.expanded = false;
                break;
            default:
                break;
        }
    };

    private String catName(Category category) {
        return Localization.ce(category.getName());
    }

    private String modName(Module module) {
        return Localization.ce(module.getName());
    }

    private List<Module> modulesOf(Category category) {
        if (this.cache == null) {
            this.cache = new LinkedHashMap<>();
            for (Category c : CATEGORIES) {
                this.cache.put(c, new ArrayList<>());
            }
            for (Module module : Client.a.g().getAll()) {
                List<Module> list = this.cache.get(module.getModuleInfo().category());
                if (list != null) {
                    list.add(module);
                }
            }
        }
        List<Module> list = this.cache.get(category);
        return list == null ? new ArrayList<>() : list;
    }

    @Override
    public void onDisable() {
        this.cache = null;
        this.expanded = false;
        this.selectedCategory = 0;
        this.selectedModule = 0;
    }
}
