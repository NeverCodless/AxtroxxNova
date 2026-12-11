package com.alan.clients.ui.click.styled.screens;

import com.alan.clients.ui.click.styled.ColumnClickGui;
import com.alan.clients.ui.click.styled.theme.ClickGuiThemes;

/** Expo 风格：110 宽面板、青色渐变主色、圆角 8。 */
public final class ExpoClickGui extends ColumnClickGui {
    public ExpoClickGui(Runnable onClose) {
        super(ClickGuiThemes.EXPO, onClose);
    }
}
