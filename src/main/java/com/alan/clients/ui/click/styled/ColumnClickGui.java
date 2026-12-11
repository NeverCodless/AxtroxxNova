package com.alan.clients.ui.click.styled;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.ui.click.styled.theme.ClickGuiThemes;
import com.alan.clients.util.render.RenderUtil;
import java.awt.Color;
import java.util.List;

/**
 * 纵向分类面板布局：LiquidBounce / Zen / Raven / Myau / Expo 使用。
 * 每个分类一列，模块行可开关，右键展开该模块的设置浮层。
 */
public class ColumnClickGui extends StyledClickGui {

    public ColumnClickGui(ClickGuiTheme theme, Runnable onClose) {
        super(theme, onClose);
    }

    @Override
    protected void layout(int mouseX, int mouseY, double progress) {
        int count = CATEGORIES.length;
        double total = count * this.theme.spacing - (this.theme.spacing - this.theme.panelWidth);
        double startX = this.theme.firstPanelX >= 0.0
                ? this.theme.firstPanelX
                : Math.max(8.0, (this.width - total) / 2.0 - 40.0);
        double maxRows = Math.max(6.0, (this.height - this.theme.startY - 40.0) / 15.0);

        for (int i = 0; i < count; i++) {
            Category category = CATEGORIES[i];
            double[] offset = this.panelOffsets.computeIfAbsent(category, key -> new double[2]);
            double x = startX + i * this.theme.spacing + offset[0];
            double y = this.theme.startY + offset[1];
            List<Module> modules = this.modules(category);
            int visible = (int) Math.min(maxRows, modules.size());
            double bodyHeight = Math.max(1, visible) * 15.0 + 2.0;
            double scroll = Math.min(this.scroll(category), Math.max(0.0, modules.size() - maxRows));

            // 面板阴影与主体
            drawRect((int) x + 1, (int) y + 1, (int) (x + this.theme.panelWidth) + 1, (int) (y + this.theme.headerHeight + bodyHeight) + 1,
                    new Color(0, 0, 0, 120).getRGB());
            if (this.theme.radius > 0.0) {
                RenderUtil.roundedRectangle(x, y, this.theme.panelWidth, this.theme.headerHeight,
                        (float) this.theme.radius, this.theme.header);
                RenderUtil.roundedRectangle(x, y + this.theme.headerHeight, this.theme.panelWidth, bodyHeight,
                        (float) this.theme.radius, this.theme.panel);
            } else {
                drawRect((int) x, (int) y, (int) (x + this.theme.panelWidth), (int) (y + this.theme.headerHeight), this.theme.header.getRGB());
                drawRect((int) x, (int) (y + this.theme.headerHeight), (int) (x + this.theme.panelWidth),
                        (int) (y + this.theme.headerHeight + bodyHeight), this.theme.panel.getRGB());
            }

            // 头部标题 + 分类色条
            drawRect((int) x, (int) y, (int) (x + this.theme.panelWidth), (int) y + 2, this.theme.accent.getRGB());
            this.bold(12).a(this.categoryName(category), x + 3.0, y + this.theme.headerHeight / 2.0 - 3.0, this.theme.text.getRGB());
            // 右上角展开标记（LB 面板的 d / - 语义）
            this.bold(11).a("-", x + this.theme.panelWidth - 7.0, y + this.theme.headerHeight / 2.0 - 3.0,
                    this.theme.subText.getRGB());
            if (this.theme.draggablePanels) {
                this.addHit("panelDrag", category, x, y, this.theme.panelWidth, this.theme.headerHeight);
            }

            this.scissor(x, y + this.theme.headerHeight, this.theme.panelWidth, bodyHeight);
            int start = (int) scroll;
            for (int row = start; row < Math.min(modules.size(), start + visible); row++) {
                Module module = modules.get(row);
                double rowY = y + this.theme.headerHeight + 1.0 + (row - start) * 15.0;
                // LB 的左侧分类条：启用时更亮，未启用也保留一条淡色
                if (module.isEnabled() || this.theme.lowercase) {
                    int accentAlpha = module.isEnabled() ? 200 : 55;
                    drawRect((int) x + 1, (int) rowY, (int) x + 3, (int) (rowY + 15.0),
                            new Color(this.theme.accent.getRed(), this.theme.accent.getGreen(),
                                    this.theme.accent.getBlue(), accentAlpha).getRGB());
                }
                this.drawModuleRow(module, x + 1.0, rowY, this.theme.panelWidth - 2.0, 15.0, mouseX, mouseY, module == this.selected);
            }
            this.endScissor();
            this.addHit("scroll", category, x, y + this.theme.headerHeight, this.theme.panelWidth, bodyHeight);
        }

        // 设置浮层必须最后画：否则会被右侧下一列面板盖住
        if (this.selected != null && this.selected.getModuleInfo() != null) {
            Category selectedCategory = this.selected.getModuleInfo().category();
            int index = -1;
            for (int i = 0; i < CATEGORIES.length; i++) {
                if (CATEGORIES[i] == selectedCategory) {
                    index = i;
                    break;
                }
            }
            if (index >= 0) {
                double[] offset = this.panelOffsets.computeIfAbsent(selectedCategory, key -> new double[2]);
                double px = startX + index * this.theme.spacing + offset[0] + this.theme.panelWidth + 4.0;
                double py = this.theme.startY + offset[1];
                int rows = 0;
                for (com.alan.clients.value.Value<?> value : this.selected.getValues()) {
                    if (value.isVisible()) {
                        rows++;
                    }
                }
                double panelHeight = 20.0 + rows * 13.0;
                drawRect((int) px, (int) py, (int) (px + 116.0), (int) (py + panelHeight),
                        this.theme.panel.darker().getRGB());
                drawRect((int) px, (int) py, (int) (px + 116.0), (int) py + 12, this.theme.header.getRGB());
                this.bold(11).a(this.selected.getName(), px + 3.0, py + 2.0, this.theme.accent.getRGB());
                // 先铺一层阻断点击，防止抽屉空白处点穿到下一列模块
                this.addHit("block", null, px, py, 116.0, panelHeight);
                this.drawValueRows(this.selected, px + 2.0, py + 15.0, 112.0, mouseX, mouseY);
            }
        }
    }
}
