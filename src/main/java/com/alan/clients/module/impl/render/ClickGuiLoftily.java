package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.ui.click.styled.screens.LoftilyClickGui;

/** ClickGUI - Loftily：打开 Loftily 风格窗口。 */
@ModuleInfo(aliases = {"ClickGUI - Loftily"}, description = "Loftily 风格 ClickGUI（430x270 + 蓝色主色）", category = Category.RENDER)
public final class ClickGuiLoftily extends ClientClickGuiModule {
    public ClickGuiLoftily() {
        super(LoftilyClickGui::new);
    }
}
