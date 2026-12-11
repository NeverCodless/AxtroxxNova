package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.ui.click.styled.screens.ExpoClickGui;

/** ClickGUI - Expo：打开 Expo 风格面板。 */
@ModuleInfo(aliases = {"ClickGUI - Expo"}, description = "Expo 风格 ClickGUI（青色主色 + 圆角面板）", category = Category.RENDER)
public final class ClickGuiExpo extends ClientClickGuiModule {
    public ClickGuiExpo() {
        super(ExpoClickGui::new);
    }
}
