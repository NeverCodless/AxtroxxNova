package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.ui.click.styled.screens.ZenClickGui;

/** ClickGUI - Zen：打开 Zen 风格面板。 */
@ModuleInfo(aliases = {"ClickGUI - Zen"}, description = "Zen 风格 ClickGUI（118 宽面板 + 青色主色）", category = Category.RENDER)
public final class ClickGuiZen extends ClientClickGuiModule {
    public ClickGuiZen() {
        super(ZenClickGui::new);
    }
}
