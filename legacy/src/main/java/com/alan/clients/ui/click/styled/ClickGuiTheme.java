package com.alan.clients.ui.click.styled;

import java.awt.Color;

/**
 * 各客户端 ClickGUI 的视觉参数。
 * columns=true 为纵向分类面板（LiquidBounce 系），false 为窗口+侧栏+卡片（Vape 系）。
 * 数值与配色尽量取自对应客户端源码，而不是随手调色。
 */
public final class ClickGuiTheme {

    public final String title;
    public final boolean columns;

    public final double windowWidth;
    public final double windowHeight;
    public final double headerHeight;
    public final double panelWidth;
    public final double spacing;
    public final double startY;
    public final double radius;

    public final Color accent;
    public final Color panel;
    public final Color header;
    public final Color row;
    public final Color rowHover;
    public final Color enabledRow;
    public final Color text;
    public final Color subText;

    public final boolean lowercase;
    public final boolean sectionTabs;
    public final boolean showSearch;
    /** 设计坐标缩放（LB NightX 为 guiScale-0.1765≈0.8235）。 */
    public final double scale;
    /** 列布局首列 x；<0 表示按屏幕宽度居中。 */
    public final double firstPanelX;
    /** 列布局是否允许拖动面板。 */
    public final boolean draggablePanels;

    public ClickGuiTheme(String title, boolean columns,
                         double windowWidth, double windowHeight, double headerHeight,
                         double panelWidth, double spacing, double startY, double radius,
                         Color accent, Color panel, Color header, Color row, Color rowHover,
                         Color enabledRow, Color text, Color subText,
                         boolean lowercase, boolean sectionTabs, boolean showSearch,
                         double scale, double firstPanelX, boolean draggablePanels) {
        this.title = title;
        this.columns = columns;
        this.windowWidth = windowWidth;
        this.windowHeight = windowHeight;
        this.headerHeight = headerHeight;
        this.panelWidth = panelWidth;
        this.spacing = spacing;
        this.startY = startY;
        this.radius = radius;
        this.accent = accent;
        this.panel = panel;
        this.header = header;
        this.row = row;
        this.rowHover = rowHover;
        this.enabledRow = enabledRow;
        this.text = text;
        this.subText = subText;
        this.lowercase = lowercase;
        this.sectionTabs = sectionTabs;
        this.showSearch = showSearch;
        this.scale = scale;
        this.firstPanelX = firstPanelX;
        this.draggablePanels = draggablePanels;
    }
}
