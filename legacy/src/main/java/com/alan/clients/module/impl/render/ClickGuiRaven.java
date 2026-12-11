package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.ui.click.styled.screens.RavenClickGui;

/** ClickGUI - Raven：打开 Raven 风格面板。 */
@ModuleInfo(aliases = {"ClickGUI - Raven"}, description = "Raven 风格 ClickGUI（105 宽面板 + 紫色主色）", category = Category.RENDER)
public final class ClickGuiRaven extends ClientClickGuiModule {
    public ClickGuiRaven() {
        super(RavenClickGui::new);
    }
}
