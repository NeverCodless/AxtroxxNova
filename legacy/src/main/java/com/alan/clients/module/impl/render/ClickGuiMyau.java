package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.ui.click.styled.screens.MyauClickGui;

/** ClickGUI - Myau：打开 Myau 风格窄面板。 */
@ModuleInfo(aliases = {"ClickGUI - Myau"}, description = "Myau 风格 ClickGUI（92 宽面板 + 粉色主色）", category = Category.RENDER)
public final class ClickGuiMyau extends ClientClickGuiModule {
    public ClickGuiMyau() {
        super(MyauClickGui::new);
    }
}
