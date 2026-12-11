package com.alan.clients.ui.click.styled.screens;

import com.alan.clients.ui.click.styled.WindowClickGui;
import com.alan.clients.ui.click.styled.theme.ClickGuiThemes;

/** Onyx 风格：380x250、Material 紫 #6750A4、12px 大圆角。 */
public final class OnyxClickGui extends WindowClickGui {
    public OnyxClickGui(Runnable onClose) {
        super(ClickGuiThemes.ONYX, onClose);
    }
}
