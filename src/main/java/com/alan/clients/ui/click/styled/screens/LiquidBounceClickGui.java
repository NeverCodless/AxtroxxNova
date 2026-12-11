package com.alan.clients.ui.click.styled.screens;

import com.alan.clients.ui.click.styled.ColumnClickGui;
import com.alan.clients.ui.click.styled.theme.ClickGuiThemes;

/** LiquidBounce 风格：100 宽分类面板、17px 黑头、紫色左侧激活条、全小写。 */
public final class LiquidBounceClickGui extends ColumnClickGui {
    public LiquidBounceClickGui(Runnable onClose) {
        super(ClickGuiThemes.LIQUID_BOUNCE, onClose);
    }
}
