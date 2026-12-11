package com.alan.clients.ui.click.styled.screens;

import com.alan.clients.ui.click.styled.WindowClickGui;
import com.alan.clients.ui.click.styled.theme.ClickGuiThemes;

/** Loftily 风格：430x270、#0A0A0A 底、#4891F8 主色、3px 圆角。 */
public final class LoftilyClickGui extends WindowClickGui {
    public LoftilyClickGui(Runnable onClose) {
        super(ClickGuiThemes.LOFTILY, onClose);
    }
}
