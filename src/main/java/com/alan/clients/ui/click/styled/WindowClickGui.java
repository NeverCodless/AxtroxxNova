package com.alan.clients.ui.click.styled;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.ui.click.styled.theme.ClickGuiThemes;
import com.alan.clients.util.file.config.ConfigFile;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.util.social.FriendManager;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.input.Keyboard;

/**
 * 窗口 + 左侧分类 + 模块卡片布局：Vape / Loftily / Onyx 使用。
 * 窗口可拖动，Vape 顶部带 Modules/Configs/Friends/Macros 页签与搜索框。
 */
public class WindowClickGui extends StyledClickGui {

    private int page;

    public WindowClickGui(ClickGuiTheme theme, Runnable onClose) {
        super(theme, onClose);
    }

    @Override
    protected void layout(int mouseX, int mouseY, double progress) {
        double windowWidth = this.theme.windowWidth;
        double windowHeight = this.theme.windowHeight;
        double x = (this.width - windowWidth) / 2.0 + this.dragX;
        double y = (this.height - windowHeight) / 2.0 + this.dragY;

        // 外层阴影 + 主体
        drawRect((int) x + 2, (int) y + 2, (int) (x + windowWidth) + 2, (int) (y + windowHeight) + 2,
                new Color(0, 0, 0, 130).getRGB());
        if (this.theme.radius > 0.0) {
            RenderUtil.roundedRectangle(x, y, windowWidth, windowHeight, this.theme.radius, this.theme.panel);
            RenderUtil.roundedRectangle(x, y, windowWidth, this.theme.headerHeight, this.theme.radius, this.theme.header);
        } else {
            drawRect((int) x, (int) y, (int) (x + windowWidth), (int) (y + windowHeight), this.theme.panel.getRGB());
            drawRect((int) x, (int) y, (int) (x + windowWidth), (int) (y + this.theme.headerHeight), this.theme.header.getRGB());
        }
        this.addHit("drag", null, x, y, windowWidth, this.theme.headerHeight);

        // 标题
        this.bold(15).a(this.theme.title, x + 8.0, y + this.theme.headerHeight / 2.0 - 5.0, this.theme.accent.getRGB());

        // Vape 顶部页签
        double contentX = x + 90.0;
        if (this.theme.sectionTabs) {
            String[] tabs = {"Modules", "Configs", "Friends", "Macros"};
            double tabX = x + 62.0;
            for (int i = 0; i < tabs.length; i++) {
                String tab = tabs[i];
                boolean active = i == this.page;
                this.bold(11).a(tab, tabX, y + 10.0, active ? this.theme.text.getRGB() : this.theme.subText.getRGB());
                if (active) {
                    drawRect((int) tabX, (int) (y + 26.0), (int) (tabX + this.bold(11).getStringWidth(tab)), (int) (y + 27.5),
                            this.theme.accent.getRGB());
                }
                this.addHit("page", i, tabX - 2.0, y + 6.0, this.bold(11).getStringWidth(tab) + 4.0, 18.0);
                tabX += this.bold(11).getStringWidth(tab) + 14.0;
            }
        }

        // Configs / Friends / Macros 是真实页面，不再只是页签装饰
        if (this.page != 0) {
            this.drawPage(x, y, windowWidth, windowHeight, mouseX, mouseY);
            return;
        }

        // 左侧分类
        double sidebarWidth = 88.0;
        double categoryY = y + this.theme.headerHeight + 6.0;
        for (Category category : CATEGORIES) {
            boolean active = category == this.activeCategory;
            if (active) {
                drawRect((int) x + 4, (int) categoryY, (int) (x + sidebarWidth), (int) (categoryY + 16.0),
                        new Color(this.theme.accent.getRed(), this.theme.accent.getGreen(), this.theme.accent.getBlue(), 45).getRGB());
                drawRect((int) x + 4, (int) categoryY, (int) x + 6, (int) (categoryY + 16.0), this.theme.accent.getRGB());
            }
            this.regular(12).a(this.categoryName(category), x + 12.0, categoryY + 4.0,
                    active ? this.theme.text.getRGB() : this.theme.subText.getRGB());
            this.addHit("category", category, x + 4, categoryY, sidebarWidth - 4, 16.0);
            categoryY += 17.0;
        }

        // 内容区
        double contentTop = y + this.theme.headerHeight + 6.0;
        // 选中模块时右侧让出 132px 给设置侧栏，避免卡片被侧栏盖住还能被点到
        double contentWidth = windowWidth - sidebarWidth - 12.0 - (this.selected != null ? 132.0 : 0.0);
        if (this.theme.showSearch) {
            this.drawSearchField(x + sidebarWidth + 4.0, contentTop, contentWidth, mouseX, mouseY);
            contentTop += 20.0;
        }

        List<Module> modules = this.modules(this.activeCategory);
        double cardWidth = (contentWidth - 6.0) / 2.0;
        double cardHeight = 22.0;
        int rows = (int) Math.max(1.0, (y + windowHeight - contentTop - 8.0) / (cardHeight + 4.0));
        double scroll = Math.min(this.scroll(this.activeCategory), Math.max(0.0, modules.size() / 2.0 - rows));
        int start = (int) scroll * 2;

        this.scissor(x + sidebarWidth + 4.0, contentTop, contentWidth, y + windowHeight - contentTop - 4.0);
        for (int index = start; index < modules.size(); index++) {
            int slot = index - start;
            int column = slot % 2;
            int row = slot / 2;
            if (row >= rows) {
                break;
            }
            Module module = modules.get(index);
            double cardX = x + sidebarWidth + 4.0 + column * (cardWidth + 6.0);
            double cardY = contentTop + row * (cardHeight + 4.0);
            this.drawCard(module, cardX, cardY, cardWidth, cardHeight, mouseX, mouseY);
        }
        this.endScissor();
        this.addHit("scroll", this.activeCategory, x + sidebarWidth + 4.0, contentTop, contentWidth,
                y + windowHeight - contentTop - 4.0);

        // 选中模块的设置侧栏（Vape 的 sidecar 风格）
        if (this.selected != null) {
            double panelWidth = 128.0;
            double panelX = x + windowWidth - panelWidth;
            drawRect((int) panelX, (int) (y + this.theme.headerHeight), (int) (x + windowWidth),
                    (int) (y + windowHeight), this.theme.header.darker().getRGB());
            drawRect((int) panelX, (int) (y + this.theme.headerHeight), (int) (panelX + 1),
                    (int) (y + windowHeight), this.theme.accent.getRGB());
            this.bold(12).a(this.selected.getName(), panelX + 6.0, y + this.theme.headerHeight + 6.0, this.theme.accent.getRGB());
            this.drawValueRows(this.selected, panelX + 4.0, y + this.theme.headerHeight + 22.0,
                    panelWidth - 8.0, mouseX, mouseY);
        }
    }

    private void drawCard(Module module, double x, double y, double width, double height, int mouseX, int mouseY) {
        boolean hovered = inside(mouseX, mouseY, x, y, width, height);
        Color fill = module.isEnabled() ? this.theme.enabledRow
                : hovered ? this.theme.rowHover : this.theme.row;
        drawRect((int) x, (int) y, (int) (x + width), (int) (y + height), fill.getRGB());
        if (module.isEnabled()) {
            drawRect((int) x, (int) y, (int) x + 2, (int) (y + height), this.theme.accent.getRGB());
        }
        this.regular(12).a(this.label(module.getName()), x + 6.0, y + height / 2.0 - 3.0,
                module.isEnabled() ? this.theme.text.getRGB() : this.theme.subText.getRGB());
        this.regular(10).a(module.isEnabled() ? "ON" : "OFF", x + width - 18.0, y + height / 2.0 - 2.0,
                module.isEnabled() ? this.theme.accent.getRGB() : this.theme.subText.getRGB());
        this.addHit("module", module, x, y, width, height);
    }

    /** Vape 的 Configs / Friends / Macros 页面。 */
    private void drawPage(double x, double y, double windowWidth, double windowHeight, int mouseX, int mouseY) {
        double left = x + 12.0;
        double top = y + this.theme.headerHeight + 10.0;
        double width = windowWidth - 24.0;
        String title = this.page == 1 ? "CONFIGS" : this.page == 2 ? "FRIENDS" : "MACROS";
        this.bold(11).a(title, left, top, this.theme.accent.getRGB());
        top += 16.0;

        if (this.page == 1) {
            List<ConfigFile> configs = new ArrayList<>(Client.a.getConfigManager());
            double cardWidth = (width - 6.0) / 2.0;
            for (int i = 0; i < Math.min(14, configs.size()); i++) {
                ConfigFile config = configs.get(i);
                double cardX = left + (i % 2) * (cardWidth + 6.0);
                double cardY = top + (i / 2) * 30.0;
                boolean hover = inside(mouseX, mouseY, cardX, cardY, cardWidth, 26.0);
                drawRect((int) cardX, (int) cardY, (int) (cardX + cardWidth), (int) (cardY + 26.0),
                        hover ? this.theme.rowHover.getRGB() : this.theme.row.getRGB());
                this.regular(11).a(config.getFile().getName().replace(".json", ""), cardX + 6.0, cardY + 5.0,
                        this.theme.text.getRGB());
                this.regular(9).a("CLICK TO LOAD", cardX + 6.0, cardY + 15.0, this.theme.subText.getRGB());
                this.addHit("config", config, cardX, cardY, cardWidth, 26.0);
            }
            if (configs.isEmpty()) {
                this.regular(10).a("No configs in .minecraft/configs", left, top + 4.0, this.theme.subText.getRGB());
            }
        } else if (this.page == 2) {
            List<String> friends = FriendManager.getFriends();
            for (int i = 0; i < Math.min(12, friends.size()); i++) {
                double rowY = top + i * 20.0;
                boolean hover = inside(mouseX, mouseY, left, rowY, width, 18.0);
                drawRect((int) left, (int) rowY, (int) (left + width), (int) (rowY + 18.0),
                        hover ? this.theme.rowHover.getRGB() : this.theme.row.getRGB());
                this.regular(11).a(friends.get(i), left + 6.0, rowY + 4.0, this.theme.text.getRGB());
                this.regular(9).a("RIGHT CLICK TO REMOVE", left + width - 120.0, rowY + 4.0, this.theme.subText.getRGB());
                this.addHit("friend", friends.get(i), left, rowY, width, 18.0);
            }
            if (friends.isEmpty()) {
                this.regular(10).a("Friend list is empty", left, top + 4.0, this.theme.subText.getRGB());
            }
        } else {
            int shown = 0;
            for (Module module : Client.a.g().getAll()) {
                if (module.getKey() <= 0 || shown >= 12) {
                    continue;
                }
                double rowY = top + shown * 20.0;
                boolean hover = inside(mouseX, mouseY, left, rowY, width, 18.0);
                drawRect((int) left, (int) rowY, (int) (left + width), (int) (rowY + 18.0),
                        hover ? this.theme.rowHover.getRGB() : this.theme.row.getRGB());
                this.regular(11).a(module.getName(), left + 6.0, rowY + 4.0, this.theme.text.getRGB());
                this.regular(9).a(Keyboard.getKeyName(module.getKey()), left + width - 60.0, rowY + 4.0,
                        this.theme.accent.getRGB());
                this.addHit("macro", module, left, rowY, width, 18.0);
                shown++;
            }
            if (shown == 0) {
                this.regular(10).a("No module binds", left, top + 4.0, this.theme.subText.getRGB());
            }
        }
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        // 命中区域是按设计坐标登记的（基类 drawScreen 已按主题缩放），
        // 这里必须同样换算，否则主题 scale != 1 时页签/卡片点击会错位
        int designX = (int) (mouseX / this.theme.scale);
        int designY = (int) (mouseY / this.theme.scale);
        for (int i = this.hits.size() - 1; i >= 0; i--) {
            Hit hit = this.hits.get(i);
            if (!inside(designX, designY, hit.x, hit.y, hit.width, hit.height)) {
                continue;
            }
            switch (hit.type) {
                case "page": {
                    this.page = (Integer) hit.payload;
                    return;
                }
                case "config": {
                    ((ConfigFile) hit.payload).te();
                    return;
                }
                case "friend": {
                    if (mouseButton == 1) {
                        FriendManager.k((String) hit.payload);
                    }
                    return;
                }
                case "macro": {
                    if (mouseButton == 1) {
                        ((Module) hit.payload).setKey(0);
                    }
                    return;
                }
                default: {
                
                    break;
                }
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }
}
