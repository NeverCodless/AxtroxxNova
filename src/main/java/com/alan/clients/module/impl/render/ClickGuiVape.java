package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.ui.click.styled.screens.VapeClickGui;

/** ClickGUI - Vape：打开 Vape v4 风格界面。 */
@ModuleInfo(aliases = {"ClickGUI - Vape"}, description = "Vape v4 风格 ClickGUI（400x240 页签 + 卡片网格）", category = Category.RENDER)
public final class ClickGuiVape extends ClientClickGuiModule {
    public ClickGuiVape() {
        super(VapeClickGui::new);
    }
}
