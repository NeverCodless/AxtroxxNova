package com.alan.clients.ui.click.styled.screens;

import com.alan.clients.ui.click.styled.WindowClickGui;
import com.alan.clients.ui.click.styled.theme.ClickGuiThemes;

/** Vape v4 风格：400x240 窗口、40px 头部、顶部页签与卡片网格。 */
public final class VapeClickGui extends WindowClickGui {
    public VapeClickGui(Runnable onClose) {
        super(ClickGuiThemes.VAPE, onClose);
    }
}
